-- =====================================================================
-- V1 - Identidade, organizações (tenants), usuários, papéis e permissões
-- PostgreSQL 16+ | executado pelo Flyway
-- Convenções:
--   * PK UUID (evita IDs sequenciais adivinháveis em URLs - mitigação de IDOR)
--   * datas sempre TIMESTAMPTZ (UTC no banco, fuso só na apresentação)
--   * nomes em inglês e snake_case; Hibernate mapeia para camelCase
-- =====================================================================

-- ---------------------------------------------------------------------
-- Organização (tenant). Todo dado de negócio pertence a uma organização.
-- ---------------------------------------------------------------------
CREATE TABLE organization (
    id                  UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(120) NOT NULL,
    slug                VARCHAR(60)  NOT NULL,
    ticket_prefix       VARCHAR(10)  NOT NULL DEFAULT 'HD',
    next_ticket_number  BIGINT       NOT NULL DEFAULT 1,
    timezone            VARCHAR(60)  NOT NULL DEFAULT 'America/Sao_Paulo',
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_organization_slug UNIQUE (slug),
    CONSTRAINT ck_organization_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_organization_next_number CHECK (next_ticket_number > 0)
);

-- ---------------------------------------------------------------------
-- Usuário. E-mail é único no sistema inteiro (login não pede a organização).
-- password_hash guarda o formato do DelegatingPasswordEncoder: {bcrypt}$2a$...
-- ---------------------------------------------------------------------
CREATE TABLE app_user (
    id                    UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id       UUID         NOT NULL REFERENCES organization (id),
    name                  VARCHAR(120) NOT NULL,
    email                 VARCHAR(254) NOT NULL,
    password_hash         VARCHAR(255) NOT NULL,
    job_title             VARCHAR(120),
    phone                 VARCHAR(30),
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    email_verified        BOOLEAN      NOT NULL DEFAULT FALSE,
    failed_login_attempts INTEGER      NOT NULL DEFAULT 0,
    locked_until          TIMESTAMPTZ,
    last_login_at         TIMESTAMPTZ,
    password_changed_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version               INTEGER      NOT NULL DEFAULT 0,  -- @Version (lock otimista)
    CONSTRAINT ck_app_user_email CHECK (email = lower(email) AND position('@' IN email) > 1),
    CONSTRAINT ck_app_user_failed CHECK (failed_login_attempts >= 0)
);
-- O backend grava o e-mail sempre em minúsculas; o CHECK acima garante isso.
CREATE UNIQUE INDEX uk_app_user_email ON app_user (email);
CREATE INDEX ix_app_user_org ON app_user (organization_id, active);

-- ---------------------------------------------------------------------
-- Catálogo global de permissões (fixo, alimentado por migração V5).
-- O código usa estes códigos em @PreAuthorize("hasAuthority('TICKET_READ_ALL')").
-- ---------------------------------------------------------------------
CREATE TABLE permission (
    id          SMALLINT     PRIMARY KEY,
    code        VARCHAR(60)  NOT NULL,
    module      VARCHAR(30)  NOT NULL,
    description VARCHAR(255) NOT NULL,
    CONSTRAINT uk_permission_code UNIQUE (code),
    CONSTRAINT ck_permission_code CHECK (code ~ '^[A-Z]+(_[A-Z]+)*$')
);

-- ---------------------------------------------------------------------
-- Papel (perfil) por organização. is_system = papel padrão que não pode ser apagado.
-- ---------------------------------------------------------------------
CREATE TABLE role (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organization (id),
    name            VARCHAR(60)  NOT NULL,
    description     VARCHAR(255),
    is_system       BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_role_org_name UNIQUE (organization_id, name)
);

CREATE TABLE role_permission (
    role_id       UUID     NOT NULL REFERENCES role (id) ON DELETE CASCADE,
    permission_id SMALLINT NOT NULL REFERENCES permission (id),
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE user_role (
    user_id    UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    role_id    UUID        NOT NULL REFERENCES role (id) ON DELETE CASCADE,
    granted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, role_id)
);
CREATE INDEX ix_user_role_role ON user_role (role_id);

-- ---------------------------------------------------------------------
-- Exceções por usuário: GRANT dá uma permissão fora do papel; DENY retira
-- uma permissão que o papel daria. Regra: DENY vence GRANT e papel.
-- ---------------------------------------------------------------------
CREATE TABLE user_permission (
    user_id       UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    permission_id SMALLINT    NOT NULL REFERENCES permission (id),
    effect        VARCHAR(5)  NOT NULL,
    granted_by_id UUID        REFERENCES app_user (id),
    granted_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, permission_id),
    CONSTRAINT ck_user_permission_effect CHECK (effect IN ('GRANT', 'DENY'))
);

-- ---------------------------------------------------------------------
-- Refresh tokens: só o hash SHA-256 é salvo (o token puro vai no cookie).
-- family_id agrupa a cadeia de rotação; reuso de token revogado => revoga a família.
-- ---------------------------------------------------------------------
CREATE TABLE refresh_token (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    token_hash     CHAR(64)     NOT NULL,
    family_id      UUID         NOT NULL,
    expires_at     TIMESTAMPTZ  NOT NULL,
    revoked_at     TIMESTAMPTZ,
    replaced_by_id UUID         REFERENCES refresh_token (id),
    created_ip     VARCHAR(45),
    user_agent     VARCHAR(255),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash)
);
CREATE INDEX ix_refresh_token_user ON refresh_token (user_id) WHERE revoked_at IS NULL;
CREATE INDEX ix_refresh_token_family ON refresh_token (family_id);

CREATE TABLE password_reset_token (
    id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    token_hash CHAR(64)    NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_password_reset_hash UNIQUE (token_hash)
);
CREATE INDEX ix_password_reset_user ON password_reset_token (user_id);

-- ---------------------------------------------------------------------
-- Equipes de atendimento
-- ---------------------------------------------------------------------
CREATE TABLE team (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organization (id),
    name            VARCHAR(80)  NOT NULL,
    description     VARCHAR(255),
    email           VARCHAR(254),
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_team_org_name UNIQUE (organization_id, name)
);

CREATE TABLE team_member (
    team_id   UUID        NOT NULL REFERENCES team (id) ON DELETE CASCADE,
    user_id   UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    is_lead   BOOLEAN     NOT NULL DEFAULT FALSE,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (team_id, user_id)
);
CREATE INDEX ix_team_member_user ON team_member (user_id);

-- ---------------------------------------------------------------------
-- Auditoria de ações administrativas (RF16). Apenas INSERT; nunca UPDATE/DELETE.
-- ---------------------------------------------------------------------
CREATE TABLE audit_log (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organization_id UUID         NOT NULL REFERENCES organization (id),
    actor_id        UUID         REFERENCES app_user (id),
    action          VARCHAR(60)  NOT NULL,   -- ex.: USER_ROLE_GRANTED
    entity_type     VARCHAR(40)  NOT NULL,   -- ex.: USER
    entity_id       UUID,
    details         JSONB,
    ip_address      VARCHAR(45),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_audit_log_org_date ON audit_log (organization_id, created_at DESC);
CREATE INDEX ix_audit_log_entity ON audit_log (entity_type, entity_id);
