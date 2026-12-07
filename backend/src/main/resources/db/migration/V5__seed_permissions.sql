-- =====================================================================
-- V5 - Catálogo fixo de permissões (roda em todos os ambientes)
-- Convenção: RECURSO_ACAO[_ESCOPO]. OWN = só os próprios; TEAM = das minhas equipes; ALL = todos.
-- =====================================================================
INSERT INTO permission (id, code, module, description) VALUES
    -- Chamados
    (1,  'TICKET_CREATE',          'TICKET',       'Abrir chamados'),
    (2,  'TICKET_READ_OWN',        'TICKET',       'Ver os chamados que abriu'),
    (3,  'TICKET_READ_TEAM',       'TICKET',       'Ver chamados das suas equipes'),
    (4,  'TICKET_READ_ALL',        'TICKET',       'Ver todos os chamados da organização'),
    (5,  'TICKET_UPDATE',          'TICKET',       'Alterar status, prioridade e categoria'),
    (6,  'TICKET_ASSIGN',          'TICKET',       'Atribuir e remover técnicos'),
    (7,  'TICKET_CANCEL',          'TICKET',       'Cancelar chamados'),
    (8,  'TICKET_REOPEN',          'TICKET',       'Reabrir chamados resolvidos'),
    -- Interações
    (20, 'COMMENT_CREATE',         'COMMENT',      'Comentar publicamente'),
    (21, 'COMMENT_INTERNAL',       'COMMENT',      'Criar e ver notas internas'),
    (22, 'ATTACHMENT_UPLOAD',      'ATTACHMENT',   'Enviar imagens'),
    -- Administração
    (40, 'USER_MANAGE',            'ADMIN',        'Criar, editar e desativar usuários'),
    (41, 'ROLE_MANAGE',            'ADMIN',        'Gerenciar papéis e permissões'),
    (42, 'TEAM_MANAGE',            'ADMIN',        'Gerenciar equipes'),
    (43, 'CATEGORY_MANAGE',        'ADMIN',        'Gerenciar categorias e subcategorias'),
    (44, 'SLA_MANAGE',             'ADMIN',        'Gerenciar políticas de SLA e calendários'),
    (45, 'NOTIFICATION_MANAGE',    'ADMIN',        'Configurar notificações da organização'),
    (46, 'AUDIT_READ',             'ADMIN',        'Consultar log de auditoria'),
    -- Relatórios
    (60, 'REPORT_VIEW',            'REPORT',       'Ver painel e relatórios');
