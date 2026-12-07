-- =====================================================================
-- Dados de demonstração - SOMENTE perfil "dev" (spring.flyway.locations inclui
-- classpath:db/dev apenas em application-dev.yml). Nunca em produção.
-- Migração repetível (R__): roda de novo quando o arquivo muda; por isso
-- todo INSERT usa ON CONFLICT DO NOTHING (idempotente).
-- Senha de todos os usuários: Demo@12345
-- =====================================================================

-- Organização demo ------------------------------------------------------
INSERT INTO organization (id, name, slug, ticket_prefix)
VALUES ('10000000-0000-0000-0000-000000000001', 'Empresa Demo', 'empresa-demo', 'HD')
ON CONFLICT DO NOTHING;

-- Papéis padrão ---------------------------------------------------------
INSERT INTO role (id, organization_id, name, description, is_system) VALUES
    ('20000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'Administrador', 'Acesso total à organização', TRUE),
    ('20000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', 'Supervisor',    'Gestão do atendimento e relatórios', TRUE),
    ('20000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001', 'Técnico',       'Atendimento dos chamados da equipe', TRUE),
    ('20000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', 'Solicitante',   'Abre e acompanha os próprios chamados', TRUE)
ON CONFLICT DO NOTHING;

-- Administrador: todas as permissões
INSERT INTO role_permission (role_id, permission_id)
SELECT '20000000-0000-0000-0000-000000000001', id FROM permission
ON CONFLICT DO NOTHING;

-- Supervisor
INSERT INTO role_permission (role_id, permission_id)
SELECT '20000000-0000-0000-0000-000000000002', id FROM permission
WHERE code IN ('TICKET_CREATE', 'TICKET_READ_OWN', 'TICKET_READ_TEAM', 'TICKET_READ_ALL', 'TICKET_UPDATE',
               'TICKET_ASSIGN', 'TICKET_CANCEL', 'TICKET_REOPEN', 'COMMENT_CREATE', 'COMMENT_INTERNAL',
               'ATTACHMENT_UPLOAD', 'REPORT_VIEW')
ON CONFLICT DO NOTHING;

-- Técnico
INSERT INTO role_permission (role_id, permission_id)
SELECT '20000000-0000-0000-0000-000000000003', id FROM permission
WHERE code IN ('TICKET_CREATE', 'TICKET_READ_OWN', 'TICKET_READ_TEAM', 'TICKET_UPDATE', 'TICKET_ASSIGN',
               'TICKET_REOPEN', 'COMMENT_CREATE', 'COMMENT_INTERNAL', 'ATTACHMENT_UPLOAD')
ON CONFLICT DO NOTHING;

-- Solicitante
INSERT INTO role_permission (role_id, permission_id)
SELECT '20000000-0000-0000-0000-000000000004', id FROM permission
WHERE code IN ('TICKET_CREATE', 'TICKET_READ_OWN', 'TICKET_REOPEN', 'COMMENT_CREATE', 'ATTACHMENT_UPLOAD')
ON CONFLICT DO NOTHING;

-- Usuários (senha Demo@12345, BCrypt custo 10, prefixo do DelegatingPasswordEncoder)
INSERT INTO app_user (id, organization_id, name, email, password_hash, job_title, email_verified) VALUES
    ('30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'Ana Admin',       'admin@demo.local',       '{bcrypt}$2a$10$KM6fHxIBtbj3xLETzR8n/OUwjDw144IKYWkqQZhahNDrZeV07FSNW', 'Administradora de TI', TRUE),
    ('30000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', 'Sérgio Supervisor','supervisor@demo.local', '{bcrypt}$2a$10$KM6fHxIBtbj3xLETzR8n/OUwjDw144IKYWkqQZhahNDrZeV07FSNW', 'Coordenador de Suporte', TRUE),
    ('30000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001', 'Tânia Técnica',   'tecnico1@demo.local',    '{bcrypt}$2a$10$KM6fHxIBtbj3xLETzR8n/OUwjDw144IKYWkqQZhahNDrZeV07FSNW', 'Analista de Suporte', TRUE),
    ('30000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', 'Tiago Técnico',   'tecnico2@demo.local',    '{bcrypt}$2a$10$KM6fHxIBtbj3xLETzR8n/OUwjDw144IKYWkqQZhahNDrZeV07FSNW', 'Analista de Sistemas', TRUE),
    ('30000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000001', 'Sofia Solicitante','usuario@demo.local',    '{bcrypt}$2a$10$KM6fHxIBtbj3xLETzR8n/OUwjDw144IKYWkqQZhahNDrZeV07FSNW', 'Analista Financeira', TRUE)
ON CONFLICT DO NOTHING;

INSERT INTO user_role (user_id, role_id) VALUES
    ('30000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001'),
    ('30000000-0000-0000-0000-000000000002', '20000000-0000-0000-0000-000000000002'),
    ('30000000-0000-0000-0000-000000000003', '20000000-0000-0000-0000-000000000003'),
    ('30000000-0000-0000-0000-000000000004', '20000000-0000-0000-0000-000000000003'),
    ('30000000-0000-0000-0000-000000000005', '20000000-0000-0000-0000-000000000004')
ON CONFLICT DO NOTHING;

-- Exemplo de exceção individual: Tiago também pode cancelar chamados
INSERT INTO user_permission (user_id, permission_id, effect, granted_by_id)
SELECT '30000000-0000-0000-0000-000000000004', id, 'GRANT', '30000000-0000-0000-0000-000000000001'
FROM permission WHERE code = 'TICKET_CANCEL'
ON CONFLICT DO NOTHING;

-- Equipes ---------------------------------------------------------------
INSERT INTO team (id, organization_id, name, description) VALUES
    ('40000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'Infraestrutura', 'Hardware, rede e acessos'),
    ('40000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', 'Sistemas',       'ERP, e-mail e aplicações')
ON CONFLICT DO NOTHING;

INSERT INTO team_member (team_id, user_id, is_lead) VALUES
    ('40000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000003', TRUE),
    ('40000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000004', TRUE),
    ('40000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000002', FALSE),
    ('40000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000002', FALSE)
ON CONFLICT DO NOTHING;

-- Calendário comercial: seg a sex, 08:00-12:00 e 13:00-18:00 -------------
INSERT INTO business_calendar (id, organization_id, name)
VALUES ('50000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'Horário comercial')
ON CONFLICT DO NOTHING;

INSERT INTO business_hours (calendar_id, weekday, start_time, end_time)
SELECT '50000000-0000-0000-0000-000000000001', d, t.s, t.e
FROM generate_series(1, 5) AS d
CROSS JOIN (VALUES (TIME '08:00', TIME '12:00'), (TIME '13:00', TIME '18:00')) AS t(s, e)
ON CONFLICT DO NOTHING;

INSERT INTO holiday (calendar_id, holiday_date, description) VALUES
    ('50000000-0000-0000-0000-000000000001', DATE '2026-12-25', 'Natal'),
    ('50000000-0000-0000-0000-000000000001', DATE '2027-01-01', 'Confraternização Universal')
ON CONFLICT DO NOTHING;

-- Políticas de SLA ------------------------------------------------------
INSERT INTO sla_policy (id, organization_id, name, description, calendar_id, is_default) VALUES
    ('60000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'Padrão',  'Horário comercial',          '50000000-0000-0000-0000-000000000001', TRUE),
    ('60000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', 'Crítico 24x7', 'Sistemas essenciais, sem pausa', NULL, FALSE)
ON CONFLICT DO NOTHING;

INSERT INTO sla_target (sla_policy_id, priority, first_response_minutes, resolution_minutes) VALUES
    ('60000000-0000-0000-0000-000000000001', 'LOW',      480, 2880),
    ('60000000-0000-0000-0000-000000000001', 'MEDIUM',   240, 1440),
    ('60000000-0000-0000-0000-000000000001', 'HIGH',      60,  480),
    ('60000000-0000-0000-0000-000000000001', 'CRITICAL',  30,  240),
    ('60000000-0000-0000-0000-000000000002', 'LOW',      120,  720),
    ('60000000-0000-0000-0000-000000000002', 'MEDIUM',    60,  480),
    ('60000000-0000-0000-0000-000000000002', 'HIGH',      30,  240),
    ('60000000-0000-0000-0000-000000000002', 'CRITICAL',  15,  120)
ON CONFLICT DO NOTHING;

-- Categorias e subcategorias -------------------------------------------
INSERT INTO category (id, organization_id, parent_id, name, default_team_id, sla_policy_id, sort_order) VALUES
    ('70000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', NULL, 'Hardware', '40000000-0000-0000-0000-000000000001', '60000000-0000-0000-0000-000000000001', 1),
    ('70000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', NULL, 'Software', '40000000-0000-0000-0000-000000000002', '60000000-0000-0000-0000-000000000001', 2),
    ('70000000-0000-0000-0000-000000000007', '10000000-0000-0000-0000-000000000001', NULL, 'Acessos',  '40000000-0000-0000-0000-000000000001', '60000000-0000-0000-0000-000000000001', 3)
ON CONFLICT DO NOTHING;

INSERT INTO category (id, organization_id, parent_id, name, default_team_id, sla_policy_id, sort_order) VALUES
    ('70000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', '70000000-0000-0000-0000-000000000001', 'Notebook',        NULL, NULL, 1),
    ('70000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001', '70000000-0000-0000-0000-000000000001', 'Impressora',      NULL, NULL, 2),
    ('70000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000001', '70000000-0000-0000-0000-000000000004', 'ERP',             NULL, '60000000-0000-0000-0000-000000000002', 1),
    ('70000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000001', '70000000-0000-0000-0000-000000000004', 'E-mail',          NULL, NULL, 2),
    ('70000000-0000-0000-0000-000000000008', '10000000-0000-0000-0000-000000000001', '70000000-0000-0000-0000-000000000007', 'Redefinir senha', NULL, NULL, 1)
ON CONFLICT DO NOTHING;

-- Notificações: todos os eventos ligados na organização demo ------------
INSERT INTO organization_notification_setting (organization_id, event_type, notify_team)
SELECT '10000000-0000-0000-0000-000000000001', e, (e = 'TICKET_CREATED')
FROM unnest(ARRAY['TICKET_CREATED', 'TICKET_UPDATED', 'COMMENT_ADDED', 'TICKET_FINISHED']) AS e
ON CONFLICT DO NOTHING;

-- Solicitante não quer e-mail a cada movimentação
INSERT INTO notification_preference (user_id, event_type, enabled)
VALUES ('30000000-0000-0000-0000-000000000005', 'TICKET_UPDATED', FALSE)
ON CONFLICT DO NOTHING;

-- Dois chamados de exemplo ----------------------------------------------
INSERT INTO ticket (id, organization_id, number, title, description, status, priority, category_id,
                    requester_id, created_by_id, team_id, sla_policy_id,
                    first_response_due_at, resolution_due_at, first_responded_at, created_at)
VALUES
    ('80000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 1,
     'Notebook não liga após atualização', 'Depois da atualização de ontem o notebook não passa da tela inicial.',
     'IN_PROGRESS', 'HIGH', '70000000-0000-0000-0000-000000000002',
     '30000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000005',
     '40000000-0000-0000-0000-000000000001', '60000000-0000-0000-0000-000000000001',
     now() - INTERVAL '3 hours', now() + INTERVAL '4 hours', now() - INTERVAL '3 hours 30 minutes',
     now() - INTERVAL '4 hours'),
    ('80000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', 2,
     'Erro ao emitir nota fiscal no ERP', 'Mensagem "timeout" ao emitir NF-e desde as 9h.',
     'NEW', 'CRITICAL', '70000000-0000-0000-0000-000000000005',
     '30000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000005',
     '40000000-0000-0000-0000-000000000002', '60000000-0000-0000-0000-000000000002',
     now() + INTERVAL '10 minutes', now() + INTERVAL '115 minutes', NULL, now() - INTERVAL '5 minutes')
ON CONFLICT DO NOTHING;

UPDATE organization SET next_ticket_number = GREATEST(next_ticket_number, 3)
WHERE id = '10000000-0000-0000-0000-000000000001';

INSERT INTO ticket_assignee (ticket_id, user_id, is_primary, assigned_by_id) VALUES
    ('80000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000003', TRUE,  '30000000-0000-0000-0000-000000000002'),
    ('80000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000002', FALSE, '30000000-0000-0000-0000-000000000002')
ON CONFLICT DO NOTHING;

INSERT INTO ticket_comment (id, ticket_id, author_id, body, visibility) VALUES
    ('90000000-0000-0000-0000-000000000001', '80000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000003',
     'Olá, Sofia! Pode me enviar uma foto da tela de erro?', 'PUBLIC'),
    ('90000000-0000-0000-0000-000000000002', '80000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000003',
     'Provável falha no driver de vídeo; separar notebook reserva.', 'INTERNAL')
ON CONFLICT DO NOTHING;
