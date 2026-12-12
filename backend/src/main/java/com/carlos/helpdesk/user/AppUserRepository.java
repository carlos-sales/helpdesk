package com.carlos.helpdesk.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmail(String email);

    Optional<AppUser> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByEmail(String email);
}
