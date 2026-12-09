-- =====================================================================
-- Q2. Chamados com resolução vencendo na próxima hora
-- Pergunta: quais chamados abertos estão com resolução vencendo na próxima hora?
-- Esperado com o seed: HD-2
-- Parâmetro: :org_id
-- Info adicional: Os prazos foram calculados no momento em que o seed foi executado.
--                 A depender do momento em que a query for executada, nada aparecerá.
--                 Use o update abaixo para forçar o caso no banco de dados:
--                 UPDATE ticket SET resolution_due_at = now() + INTERVAL '30 minutes' WHERE number = 2;
-- =====================================================================

SELECT concat_ws('-', o.ticket_prefix, t.number) AS chamado,
    t.title,
    t.status,
    t.priority,
    au.name AS solicitante,
    t.resolution_due_at AS prazo_resolucao
FROM ticket t
    INNER JOIN organization o   ON o.id = t.organization_id
    INNER JOIN app_user au		ON au.id = t.requester_id
WHERE t.organization_id = :org_id
    AND t.status NOT IN ('RESOLVED', 'CLOSED', 'CANCELLED')
    AND t.resolution_due_at BETWEEN now() AND now() + interval '1 hour'
ORDER BY t.resolution_due_at;
