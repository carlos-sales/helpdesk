-- =====================================================================
-- V3 - Chamados, atribuições, interações, anexos e histórico
-- =====================================================================

-- ---------------------------------------------------------------------
-- Chamado
--  status:   NEW, IN_PROGRESS, WAITING_REQUESTER, WAITING_THIRD_PARTY,
--            RESOLVED, CLOSED, CANCELLED  (enum Java TicketStatus)
--  priority: LOW, MEDIUM, HIGH, CRITICAL   (enum Java TicketPriority)
--  Campos de SLA são uma "fotografia" calculada na abertura: mudar a política
--  depois não altera prazos de chamados já abertos.
-- ---------------------------------------------------------------------
CREATE TABLE ticket (
    id                       UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id          UUID         NOT NULL REFERENCES organization (id),
    number                   BIGINT       NOT NULL,
    title                    VARCHAR(200) NOT NULL,
    description              TEXT         NOT NULL,
    status                   VARCHAR(20)  NOT NULL DEFAULT 'NEW',
    priority                 VARCHAR(10)  NOT NULL DEFAULT 'MEDIUM',
    category_id              UUID         NOT NULL REFERENCES category (id),
    requester_id             UUID         NOT NULL REFERENCES app_user (id),
    created_by_id            UUID         NOT NULL REFERENCES app_user (id),
    team_id                  UUID         REFERENCES team (id),
    -- SLA
    sla_policy_id            UUID         REFERENCES sla_policy (id),
    first_response_due_at    TIMESTAMPTZ,
    resolution_due_at        TIMESTAMPTZ,
    first_responded_at       TIMESTAMPTZ,
    sla_paused_at            TIMESTAMPTZ,
    sla_paused_minutes       INTEGER      NOT NULL DEFAULT 0,
    first_response_breached  BOOLEAN      NOT NULL DEFAULT FALSE,
    resolution_breached      BOOLEAN      NOT NULL DEFAULT FALSE,
    -- ciclo de vida
    resolved_at              TIMESTAMPTZ,
    closed_at                TIMESTAMPTZ,
    reopened_count           INTEGER      NOT NULL DEFAULT 0,
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version                  INTEGER      NOT NULL DEFAULT 0,  -- @Version: dois técnicos editando ao mesmo tempo
    CONSTRAINT uk_ticket_org_number UNIQUE (organization_id, number),
    CONSTRAINT ck_ticket_status CHECK (status IN ('NEW', 'IN_PROGRESS', 'WAITING_REQUESTER',
                                                  'WAITING_THIRD_PARTY', 'RESOLVED', 'CLOSED', 'CANCELLED')),
    CONSTRAINT ck_ticket_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT ck_ticket_title CHECK (length(trim(title)) >= 5),
    CONSTRAINT ck_ticket_paused CHECK (sla_paused_minutes >= 0),
    CONSTRAINT ck_ticket_resolved CHECK (status NOT IN ('RESOLVED', 'CLOSED') OR resolved_at IS NOT NULL)
);
-- Índices pensados para os filtros do RF14 (sempre começando pela organização)
CREATE INDEX ix_ticket_org_status   ON ticket (organization_id, status, created_at DESC);
CREATE INDEX ix_ticket_org_requester ON ticket (organization_id, requester_id, created_at DESC);
CREATE INDEX ix_ticket_org_team     ON ticket (organization_id, team_id, status);
CREATE INDEX ix_ticket_category     ON ticket (category_id);
CREATE INDEX ix_ticket_org_priority ON ticket (organization_id, priority);
-- Job de SLA procura só chamados abertos com prazo
CREATE INDEX ix_ticket_sla_open ON ticket (resolution_due_at)
    WHERE status NOT IN ('RESOLVED', 'CLOSED', 'CANCELLED') AND resolution_breached = FALSE;
-- Busca textual simples em português no título e descrição
CREATE INDEX ix_ticket_fts ON ticket
    USING GIN (to_tsvector('portuguese', title || ' ' || description));

-- ---------------------------------------------------------------------
-- Técnicos atribuídos (um ou vários). Exatamente um pode ser o principal.
-- ---------------------------------------------------------------------
CREATE TABLE ticket_assignee (
    ticket_id      UUID        NOT NULL REFERENCES ticket (id) ON DELETE CASCADE,
    user_id        UUID        NOT NULL REFERENCES app_user (id),
    is_primary     BOOLEAN     NOT NULL DEFAULT FALSE,
    assigned_by_id UUID        REFERENCES app_user (id),
    assigned_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (ticket_id, user_id)
);
CREATE UNIQUE INDEX uk_ticket_primary_assignee ON ticket_assignee (ticket_id) WHERE is_primary;
CREATE INDEX ix_ticket_assignee_user ON ticket_assignee (user_id);

-- ---------------------------------------------------------------------
-- Observadores: recebem notificações do chamado sem serem responsáveis.
-- ---------------------------------------------------------------------
CREATE TABLE ticket_watcher (
    ticket_id  UUID        NOT NULL REFERENCES ticket (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (ticket_id, user_id)
);
CREATE INDEX ix_ticket_watcher_user ON ticket_watcher (user_id);

-- ---------------------------------------------------------------------
-- Interações. INTERNAL = nota interna, nunca retornada ao solicitante.
-- ---------------------------------------------------------------------
CREATE TABLE ticket_comment (
    id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id  UUID        NOT NULL REFERENCES ticket (id) ON DELETE CASCADE,
    author_id  UUID        NOT NULL REFERENCES app_user (id),
    body       TEXT        NOT NULL,
    visibility VARCHAR(10) NOT NULL DEFAULT 'PUBLIC',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    edited_at  TIMESTAMPTZ,
    deleted_at TIMESTAMPTZ,            -- exclusão lógica: some da tela, fica para auditoria
    CONSTRAINT ck_comment_visibility CHECK (visibility IN ('PUBLIC', 'INTERNAL')),
    CONSTRAINT ck_comment_body CHECK (length(trim(body)) > 0 AND length(body) <= 20000)
);
CREATE INDEX ix_ticket_comment_ticket ON ticket_comment (ticket_id, created_at);

-- ---------------------------------------------------------------------
-- Anexos (imagens). O arquivo fica no object storage S3 (SeaweedFS em dev; S3/R2 em produção);
-- o banco guarda só metadados. storage_key é gerada pelo backend (UUID),
-- nunca derivada do nome enviado pelo usuário (evita path traversal).
-- ---------------------------------------------------------------------
CREATE TABLE attachment (
    id                UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id   UUID         NOT NULL REFERENCES organization (id),
    ticket_id         UUID         NOT NULL REFERENCES ticket (id) ON DELETE CASCADE,
    comment_id        UUID         REFERENCES ticket_comment (id) ON DELETE SET NULL,
    uploaded_by_id    UUID         NOT NULL REFERENCES app_user (id),
    original_filename VARCHAR(255) NOT NULL,
    content_type      VARCHAR(50)  NOT NULL,
    size_bytes        BIGINT       NOT NULL,
    sha256            CHAR(64)     NOT NULL,
    storage_key       VARCHAR(300) NOT NULL,
    width_px          INTEGER,
    height_px         INTEGER,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_attachment_storage_key UNIQUE (storage_key),
    CONSTRAINT ck_attachment_type CHECK (content_type IN ('image/png', 'image/jpeg', 'image/webp', 'image/gif')),
    CONSTRAINT ck_attachment_size CHECK (size_bytes > 0 AND size_bytes <= 5242880)  -- 5 MB
);
CREATE INDEX ix_attachment_ticket ON attachment (ticket_id);
CREATE INDEX ix_attachment_comment ON attachment (comment_id);

-- ---------------------------------------------------------------------
-- Histórico do chamado (linha do tempo). Somente INSERT.
-- actor_id NULL = ação do sistema (ex.: SLA violado).
-- ---------------------------------------------------------------------
CREATE TABLE ticket_event (
    id         BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ticket_id  UUID        NOT NULL REFERENCES ticket (id) ON DELETE CASCADE,
    actor_id   UUID        REFERENCES app_user (id),
    event_type VARCHAR(30) NOT NULL,
    old_value  VARCHAR(255),
    new_value  VARCHAR(255),
    payload    JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_ticket_event_type CHECK (event_type IN (
        'CREATED', 'STATUS_CHANGED', 'PRIORITY_CHANGED', 'CATEGORY_CHANGED', 'TEAM_CHANGED',
        'ASSIGNEE_ADDED', 'ASSIGNEE_REMOVED', 'PRIMARY_ASSIGNEE_CHANGED',
        'COMMENT_ADDED', 'INTERNAL_NOTE_ADDED', 'ATTACHMENT_ADDED',
        'FIRST_RESPONSE', 'SLA_PAUSED', 'SLA_RESUMED', 'SLA_FIRST_RESPONSE_BREACHED',
        'SLA_RESOLUTION_BREACHED', 'REOPENED'))
);
CREATE INDEX ix_ticket_event_ticket ON ticket_event (ticket_id, created_at);
