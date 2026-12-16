package com.carlos.helpdesk.access;

import static org.assertj.core.api.Assertions.assertThat;

import com.carlos.helpdesk.TestcontainersConfiguration;
import com.carlos.helpdesk.organization.Organization;
import com.carlos.helpdesk.organization.OrganizationRepository;
import com.carlos.helpdesk.user.AppUser;
import com.carlos.helpdesk.user.AppUserRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class EffectivePermissionReaderIT {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    OrganizationRepository organizations;

    @Autowired
    AppUserRepository users;

    @Autowired
    EffectivePermissionReader reader;

    @Test
    void deveSomarPapelEGrantEDescontarDeny() {
        Organization org = organizations.save(new Organization("Empresa", "empresa-perm"));
        AppUser user = users.saveAndFlush(new AppUser(org, "Ana", "ana@perm.com", "{noop}x", Instant.now()));

        UUID roleId = UUID.randomUUID();
        jdbc.update("INSERT INTO role (id, organization_id, name) VALUES (?, ?, 'Técnico')", roleId, org.getId());
        jdbc.update("INSERT INTO user_role (user_id, role_id) VALUES (?, ?)", user.getId(), roleId);
        jdbc.update("""
                INSERT INTO role_permission (role_id, permission_id)
                SELECT ?, id FROM permission WHERE code IN ('TICKET_CREATE', 'COMMENT_CREATE')
                """, roleId);
        jdbc.update("""
                INSERT INTO user_permission (user_id, permission_id, effect)
                SELECT ?, id, 'GRANT' FROM permission WHERE code = 'TICKET_CANCEL'
                """, user.getId());
        jdbc.update("""
                INSERT INTO user_permission (user_id, permission_id, effect)
                SELECT ?, id, 'DENY' FROM permission WHERE code = 'COMMENT_CREATE'
                """, user.getId());

        // papel: TICKET_CREATE, COMMENT_CREATE | + GRANT TICKET_CANCEL | − DENY COMMENT_CREATE
        assertThat(reader.findCodesByUserId(user.getId())).containsExactly("TICKET_CANCEL", "TICKET_CREATE");
    }
}
