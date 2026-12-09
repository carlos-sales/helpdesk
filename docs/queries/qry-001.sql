-- =====================================================================
-- Q1. Fila do técnico
-- Pergunta: quais chamados abertos estão atribuídos a este técnico?
-- Parâmetros: :org_id, :user_id
-- Esperado com o seed: Tânia -> HD-1
-- =====================================================================

SELECT concat_ws('-', o.ticket_prefix, t.number) AS chamado,
    t.title,
    t.status,
    t.priority,
    au.name AS solicitante,
    ta.is_primary AS sou_principal,
    t.resolution_due_at AS prazo_resolucao
FROM ticket t
    INNER JOIN ticket_assignee ta  ON ta.ticket_id = t.id
    INNER JOIN organization o      ON o.id = t.organization_id
    INNER JOIN app_user au         ON au.id = t.requester_id
WHERE t.organization_id = :org_id
    AND ta.user_id = :user_id
    AND t.status NOT IN ('RESOLVED', 'CLOSED', 'CANCELLED')
ORDER BY t.resolution_due_at NULLS LAST;
