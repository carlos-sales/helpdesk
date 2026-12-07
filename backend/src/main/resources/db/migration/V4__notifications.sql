-- =====================================================================
-- V4 - Notificações por e-mail
-- Eventos notificáveis (enum Java NotificationEvent):
--   TICKET_CREATED   -> abertura
--   TICKET_UPDATED   -> movimentação (status, prioridade, categoria, atribuição)
--   COMMENT_ADDED    -> comentário público
--   TICKET_FINISHED  -> finalização (RESOLVED, CLOSED ou CANCELLED)
-- Regra de envio: evento habilitado na organização
--                 E preferência do destinatário habilitada (ou ausente = padrão da org)
-- =====================================================================

-- Chave geral por organização (o admin liga/desliga cada evento)
CREATE TABLE organization_notification_setting (
    organization_id UUID        NOT NULL REFERENCES organization (id) ON DELETE CASCADE,
    event_type      VARCHAR(30) NOT NULL,
    channel         VARCHAR(10) NOT NULL DEFAULT 'EMAIL',
    enabled         BOOLEAN     NOT NULL DEFAULT TRUE,
    notify_requester BOOLEAN    NOT NULL DEFAULT TRUE,
    notify_assignees BOOLEAN    NOT NULL DEFAULT TRUE,
    notify_watchers  BOOLEAN    NOT NULL DEFAULT TRUE,
    notify_team      BOOLEAN    NOT NULL DEFAULT FALSE,  -- toda a equipe (útil na abertura)
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (organization_id, event_type, channel),
    CONSTRAINT ck_org_notif_event CHECK (event_type IN ('TICKET_CREATED', 'TICKET_UPDATED',
                                                        'COMMENT_ADDED', 'TICKET_FINISHED')),
    CONSTRAINT ck_org_notif_channel CHECK (channel IN ('EMAIL'))
);

-- Preferência individual (opt-out/opt-in do usuário)
CREATE TABLE notification_preference (
    user_id    UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    event_type VARCHAR(30) NOT NULL,
    channel    VARCHAR(10) NOT NULL DEFAULT 'EMAIL',
    enabled    BOOLEAN     NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, event_type, channel),
    CONSTRAINT ck_notif_pref_event CHECK (event_type IN ('TICKET_CREATED', 'TICKET_UPDATED',
                                                         'COMMENT_ADDED', 'TICKET_FINISHED')),
    CONSTRAINT ck_notif_pref_channel CHECK (channel IN ('EMAIL'))
);

-- ---------------------------------------------------------------------
-- Outbox transacional: o e-mail é gravado na MESMA transação da alteração
-- do chamado; um job (@Scheduled) envia depois. Se o SMTP cair, nada se perde.
-- dedup_key evita e-mail duplicado para o mesmo evento e destinatário.
-- ---------------------------------------------------------------------
CREATE TABLE email_outbox (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organization (id),
    ticket_id       UUID         REFERENCES ticket (id) ON DELETE SET NULL,
    recipient_id    UUID         REFERENCES app_user (id) ON DELETE SET NULL,
    recipient_email VARCHAR(254) NOT NULL,
    event_type      VARCHAR(30)  NOT NULL,
    template        VARCHAR(60)  NOT NULL,   -- nome do template Thymeleaf
    subject         VARCHAR(255) NOT NULL,
    payload         JSONB        NOT NULL,   -- variáveis do template
    dedup_key       VARCHAR(200) NOT NULL,
    status          VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    attempts        INTEGER      NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_error      VARCHAR(1000),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    sent_at         TIMESTAMPTZ,
    CONSTRAINT uk_email_outbox_dedup UNIQUE (dedup_key),
    CONSTRAINT ck_email_outbox_status CHECK (status IN ('PENDING', 'SENDING', 'SENT', 'FAILED')),
    CONSTRAINT ck_email_outbox_attempts CHECK (attempts BETWEEN 0 AND 10)
);
-- O job busca: WHERE status = 'PENDING' AND next_attempt_at <= now()
--              ORDER BY next_attempt_at LIMIT 50 FOR UPDATE SKIP LOCKED
CREATE INDEX ix_email_outbox_pending ON email_outbox (next_attempt_at) WHERE status = 'PENDING';
