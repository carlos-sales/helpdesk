-- =====================================================================
-- V2 - Calendários de atendimento, políticas de SLA e categorias
-- =====================================================================

-- ---------------------------------------------------------------------
-- Calendário de horário comercial. Política sem calendário = 24x7.
-- ---------------------------------------------------------------------
CREATE TABLE business_calendar (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organization (id),
    name            VARCHAR(80)  NOT NULL,
    timezone        VARCHAR(60)  NOT NULL DEFAULT 'America/Sao_Paulo',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_business_calendar_org_name UNIQUE (organization_id, name)
);

-- weekday segue java.time.DayOfWeek: 1 = segunda ... 7 = domingo
CREATE TABLE business_hours (
    id          UUID     PRIMARY KEY DEFAULT gen_random_uuid(),
    calendar_id UUID     NOT NULL REFERENCES business_calendar (id) ON DELETE CASCADE,
    weekday     SMALLINT NOT NULL,
    start_time  TIME     NOT NULL,
    end_time    TIME     NOT NULL,
    CONSTRAINT ck_business_hours_weekday CHECK (weekday BETWEEN 1 AND 7),
    CONSTRAINT ck_business_hours_range CHECK (end_time > start_time),
    CONSTRAINT uk_business_hours UNIQUE (calendar_id, weekday, start_time)
);

CREATE TABLE holiday (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    calendar_id UUID         NOT NULL REFERENCES business_calendar (id) ON DELETE CASCADE,
    holiday_date DATE        NOT NULL,
    description VARCHAR(120) NOT NULL,
    CONSTRAINT uk_holiday UNIQUE (calendar_id, holiday_date)
);

-- ---------------------------------------------------------------------
-- Política de SLA e metas por prioridade
-- ---------------------------------------------------------------------
CREATE TABLE sla_policy (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organization (id),
    name            VARCHAR(80)  NOT NULL,
    description     VARCHAR(255),
    calendar_id     UUID         REFERENCES business_calendar (id),
    is_default      BOOLEAN      NOT NULL DEFAULT FALSE,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_sla_policy_org_name UNIQUE (organization_id, name)
);
-- No máximo uma política padrão por organização
CREATE UNIQUE INDEX uk_sla_policy_default ON sla_policy (organization_id) WHERE is_default;

CREATE TABLE sla_target (
    id                     UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    sla_policy_id          UUID        NOT NULL REFERENCES sla_policy (id) ON DELETE CASCADE,
    priority               VARCHAR(10) NOT NULL,
    first_response_minutes INTEGER     NOT NULL,
    resolution_minutes     INTEGER     NOT NULL,
    CONSTRAINT ck_sla_target_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT ck_sla_target_minutes CHECK (first_response_minutes > 0
                                            AND resolution_minutes >= first_response_minutes),
    CONSTRAINT uk_sla_target UNIQUE (sla_policy_id, priority)
);

-- ---------------------------------------------------------------------
-- Categoria hierárquica (parent_id NULL = categoria raiz; demais = subcategoria).
-- Profundidade máxima (3 níveis) e ausência de ciclos são validadas no serviço.
-- sla_policy_id / default_team_id NULL => herda do pai.
-- ---------------------------------------------------------------------
CREATE TABLE category (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organization (id),
    parent_id       UUID         REFERENCES category (id),
    name            VARCHAR(80)  NOT NULL,
    description     VARCHAR(255),
    default_team_id UUID         REFERENCES team (id),
    sla_policy_id   UUID         REFERENCES sla_policy (id),
    sort_order      INTEGER      NOT NULL DEFAULT 0,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_category_not_self CHECK (parent_id IS NULL OR parent_id <> id),
    -- NULLS NOT DISTINCT (PG15+): impede duas raízes com o mesmo nome
    CONSTRAINT uk_category_name UNIQUE NULLS NOT DISTINCT (organization_id, parent_id, name)
);
CREATE INDEX ix_category_parent ON category (parent_id);
CREATE INDEX ix_category_org_active ON category (organization_id, active);
