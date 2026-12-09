-- =====================================================================
-- Q3. Total de chamados por status
-- Pergunta: quantos chamados existem para cada status?
-- Parâmetro: :org_id
-- Esperado com o seed: NEW=1, IN_PROGRESS=1, WAITING_THIRD_PARTY=0, CANCELLED=0, RESOLVED=0,WAITING_REQUESTER=0, CLOSED=0
-- =====================================================================

SELECT st.status,
    COUNT(t.id) AS total
FROM UNNEST(ARRAY['NEW', 'IN_PROGRESS', 'WAITING_REQUESTER', 'WAITING_THIRD_PARTY', 'RESOLVED', 'CLOSED', 'CANCELLED']) WITH ORDINALITY AS st(status, ordem)
    LEFT JOIN ticket t ON st.status=t.status AND t.organization_id = :org_id
GROUP BY st.status, st.ordem
ORDER BY st.ordem;
