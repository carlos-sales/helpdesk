-- =====================================================================
-- Q5. Permissões efetivas
-- Pergunta: quais as permissões o usuário possui?
-- Parâmetro: :user_id
-- Esperado com o seed: Tiago: 10 permissões, entre elas TICKET_CANCEL
--                      Sofia: 5 permissões
-- Info adicional: Adicionando um DENY de COMMENT_CREATE para Sofia, ela deve cair para 4 permissões
--                 INSERT INTO user_permission (user_id, permission_id, effect, granted_by_id, granted_at) VALUES('30000000-0000-0000-0000-000000000005', 20, 'DENY', '30000000-0000-0000-0000-000000000001', now());
-- =====================================================================

-- Cria uma base em tempo de consulta para carregar as permissões de usuário e papel, filtradas pelo id_user
WITH base AS (
    SELECT p.code
    FROM user_role ur
        INNER JOIN role_permission rp ON rp.role_id = ur.role_id
        INNER JOIN permission p       ON p.id = rp.permission_id
    WHERE ur.user_id = :user_id
    UNION -- garante que linhas duplicadas não sejam exibidas (diferente do UNION ALL)
    SELECT p.code
    FROM user_permission up
        INNER JOIN permission p ON p.id = up.permission_id
    WHERE up.user_id = :user_id
        AND up.effect = 'GRANT'
)
SELECT code
FROM base b
WHERE NOT EXISTS ( -- condição sobre os registros carregados na tabela, validando que as permissões DENNY nã sejam carregados
    SELECT 1
    FROM user_permission up
        INNER JOIN permission p ON p.id = up.permission_id
    WHERE up.user_id = :user_id
        AND up.effect = 'DENY'
        AND p.code = b.code
);
