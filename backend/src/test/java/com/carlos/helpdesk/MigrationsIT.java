package com.carlos.helpdesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.carlos.helpdesk.organization.Organization;
import com.carlos.helpdesk.organization.OrganizationRepository;
import com.carlos.helpdesk.user.AppUser;
import com.carlos.helpdesk.user.AppUserRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest // Sobe o contexto do Spring Boot para testes de integração
@Import(TestcontainersConfiguration.class) // Importa a configuração que sobe o container postgres:18
@Transactional // Cada teste roda numa transação que é desfeita no fim
class MigrationsIT {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    OrganizationRepository organizations;

    @Autowired
    AppUserRepository users;

    @Test
    void deveAplicarAsMigracoesSemFalhas() {
        Integer failed =
                jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE NOT success", Integer.class);
        Integer ticketTables = jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'ticket'", Integer.class);

        assertThat(failed).isZero();
        assertThat(ticketTables).isEqualTo(1);
    }

    @Test
    void deveSalvarUsuarioComUuidV7EEmailNormalizado() {
        Organization org = organizations.save(new Organization("Empresa Teste", "empresa-teste"));
        AppUser user = users.save(new AppUser(org, "Ana", "  Ana@Teste.COM ", "{noop}x", Instant.now()));

        assertThat(user.getId()).isNotNull();
        assertThat(user.getId().version()).isEqualTo(7);
        assertThat(user.getEmail()).isEqualTo("ana@teste.com");
        assertThat(users.findByEmail("ana@teste.com")).contains(user);
    }

    @Test
    void naoDeveEncontrarUsuarioPorOutraOrganizacao() {
        Organization orgA = organizations.save(new Organization("Empresa A", "empresa-a"));
        Organization orgB = organizations.save(new Organization("Empresa B", "empresa-b"));
        AppUser user = users.save(new AppUser(orgA, "Ana", "ana@a.com", "{noop}x", Instant.now()));

        assertThat(users.findByIdAndOrganizationId(user.getId(), orgA.getId())).isPresent();
        assertThat(users.findByIdAndOrganizationId(user.getId(), orgB.getId())).isEmpty();
    }
}
