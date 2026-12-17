package com.carlos.helpdesk.access;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

// Permissões efetivas = papéis do usuário + GRANT individuais − DENY individuais (DENY sempre vence).
@Repository
@RequiredArgsConstructor // Gera um construtor com todos os campos final
public class EffectivePermissionReader {

    private static final String SQL = """
            WITH base AS (
                SELECT p.code
                FROM user_role ur
                    JOIN role_permission rp ON rp.role_id = ur.role_id
                    JOIN permission p       ON p.id = rp.permission_id
                WHERE ur.user_id = :userId
                UNION
                SELECT p.code
                FROM user_permission up
                    JOIN permission p ON p.id = up.permission_id
                WHERE up.user_id = :userId AND up.effect = 'GRANT'
            )
            SELECT b.code
            FROM base b
            WHERE NOT EXISTS (
                SELECT 1
                FROM user_permission up
                    JOIN permission p ON p.id = up.permission_id
                WHERE up.user_id = :userId AND up.effect = 'DENY' AND p.code = b.code
            )
            ORDER BY b.code
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public List<String> findCodesByUserId(UUID userId) {
        return jdbc.queryForList(SQL, Map.of("userId", userId), String.class);
    }
}
