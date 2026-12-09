-- =====================================================================
-- Q4. Linha do tempo de um chamado
-- Pergunta: Quais detalhes de um chamado específico, incluindo seu histórico de status e comentários?
-- Parâmetros: :ticket_id, :org_id, :ver_internas
-- Esperado com o seed: 4 linhas em ordem (criado, status, comentário público, nota interna); 3 linhas na versão do solicitante
-- Info adicional: O seed não cria eventos, então rode os inserts a seguir:
--                 INSERT INTO ticket_event (ticket_id, actor_id, event_type, old_value, new_value, payload, created_at)
--                  SELECT t.id, v.actor_id::uuid, v.event_type, v.old_value, v.new_value, v.payload::jsonb, t.created_at + v.depois
--                  FROM ticket t
--                  CROSS JOIN (VALUES
--                      ('30000000-0000-0000-0000-000000000005', 'CREATED',          NULL,     'NEW',         NULL,                                INTERVAL '0 minutes'),
--                      ('30000000-0000-0000-0000-000000000003', 'STATUS_CHANGED',   'NEW',    'IN_PROGRESS', NULL,                                INTERVAL '20 minutes'),
--                      ('30000000-0000-0000-0000-000000000002', 'PRIORITY_CHANGED', 'MEDIUM', 'HIGH',        '{"reason": "Afeta o faturamento"}', INTERVAL '25 minutes')
--                  ) AS v(actor_id, event_type, old_value, new_value, payload, depois)
--                 WHERE t.number = 1;
-- =====================================================================

SELECT concat_ws('-', o.ticket_prefix, t.number) AS chamado,
    tc.visibility AS tipo,
    au.name AS autor,
    tc.body AS texto,
    tc.created_at AS quando
FROM ticket t
    INNER JOIN ticket_comment tc	ON t.id = tc.ticket_id
    INNER JOIN organization o     	ON o.id = t.organization_id
    INNER JOIN app_user au       	ON au.id = tc.author_id
WHERE t.id = :ticket_id
    AND t.organization_id = :org_id
    AND tc.deleted_at IS NULL
    AND (tc.visibility = 'PUBLIC' OR :ver_internas)

UNION ALL

SELECT concat_ws('-', o.ticket_prefix, t.number) AS chamado,
    te.event_type AS tipo,
    COALESCE(au.name, 'Sistema') AS autor,
    concat_ws(' → ', te.old_value, te.new_value) AS texto,
    te.created_at AS quando
FROM ticket t
    INNER JOIN ticket_event te 	ON t.id = te.ticket_id
    INNER JOIN organization o  	ON o.id = t.organization_id
    LEFT JOIN app_user au 		ON au.id = te.actor_id
WHERE t.id = :ticket_id
    AND t.organization_id = :org_id
    AND (te.event_type <> 'INTERNAL_NOTE_ADDED' OR :ver_internas)
ORDER BY quando, tipo;
