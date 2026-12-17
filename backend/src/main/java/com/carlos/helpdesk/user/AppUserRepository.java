package com.carlos.helpdesk.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmail(String email);

    Optional<AppUser> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByEmail(String email);

    @Query("""
        select u from AppUser u
        where u.organization.id = :orgId
          and (lower(u.name) like lower(concat('%', :q, '%'))
               or u.email like lower(concat('%', :q, '%')))
        """)
    Page<AppUser> search(@Param("orgId") UUID orgId, @Param("q") String q, Pageable pageable);
}
