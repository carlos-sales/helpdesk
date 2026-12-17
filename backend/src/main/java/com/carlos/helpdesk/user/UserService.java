package com.carlos.helpdesk.user;

import com.carlos.helpdesk.auth.RefreshTokenService;
import com.carlos.helpdesk.organization.Organization;
import com.carlos.helpdesk.organization.OrganizationRepository;
import com.carlos.helpdesk.shared.exception.BusinessRuleException;
import com.carlos.helpdesk.shared.exception.ConflictException;
import com.carlos.helpdesk.shared.exception.InvalidRequestException;
import com.carlos.helpdesk.shared.exception.NotFoundException;
import com.carlos.helpdesk.shared.security.CurrentUser;
import com.carlos.helpdesk.user.dto.ChangePasswordRequest;
import com.carlos.helpdesk.user.dto.CreateUserRequest;
import com.carlos.helpdesk.user.dto.UpdateUserRequest;
import com.carlos.helpdesk.user.dto.UserResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    // Só estes campos podem ser usados no ?sort= da listagem
    private static final Set<String> SORTABLE = Set.of("name", "email", "createdAt");

    private final AppUserRepository users;
    private final OrganizationRepository organizations;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokens;
    private final UserMapper mapper;
    private final CurrentUser currentUser;
    private final Clock clock;

    // ---------- Administração (exige USER_MANAGE) ----------

    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @Transactional(readOnly = true)
    public Page<UserResponse> list(String q, Pageable pageable) {
        pageable.getSort().forEach(order -> {
            if (!SORTABLE.contains(order.getProperty())) {
                throw new InvalidRequestException("Ordenação não permitida: " + order.getProperty());
            }
        });
        String term = q == null ? "" : q.trim();
        return users.search(currentUser.organizationId(), term, pageable).map(mapper::toResponse);
    }

    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @Transactional(readOnly = true)
    public UserResponse get(UUID id) {
        return mapper.toResponse(find(id));
    }

    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            throw new ConflictException("Já existe um usuário com este e-mail.");
        }

        Organization org = organizations.getReferenceById(currentUser.organizationId());
        AppUser user = new AppUser(
                org, request.name().trim(), email, passwordEncoder.encode(request.password()), Instant.now(clock));
        user.setJobTitle(request.jobTitle());
        user.setPhone(request.phone());

        // saveAndFlush: grava agora, para o createdAt já vir preenchido na resposta
        return mapper.toResponse(users.saveAndFlush(user));
    }

    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @Transactional
    public UserResponse update(UUID id, UpdateUserRequest request) {
        AppUser user = find(id);
        applyProfile(user, request);
        return mapper.toResponse(user);
    }

    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @Transactional
    public UserResponse updateStatus(UUID id, boolean active) {
        if (!active && id.equals(currentUser.userId())) {
            throw new BusinessRuleException("Você não pode desativar o próprio usuário.");
        }
        AppUser user = find(id);
        user.setActive(active);
        if (!active) {
            // Por último: este UPDATE em lote esvazia o cache do Hibernate (lição do sub-passo 6)
            refreshTokens.revokeAllForUser(user.getId());
        }
        return mapper.toResponse(user);
    }

    // ---------- Próprio usuário (/me) ----------

    @Transactional(readOnly = true)
    public UserResponse me() {
        return mapper.toResponse(find(currentUser.userId()));
    }

    @Transactional
    public UserResponse updateMe(UpdateUserRequest request) {
        AppUser user = find(currentUser.userId());
        applyProfile(user, request);
        return mapper.toResponse(user);
    }

    @Transactional
    public void changeMyPassword(ChangePasswordRequest request) {
        AppUser user = find(currentUser.userId());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessRuleException("A senha atual está incorreta.");
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()), Instant.now(clock));
        refreshTokens.revokeAllForUser(user.getId());
    }

    // ---------- Auxiliares ----------

    private AppUser find(UUID id) {
        return users.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
    }

    private void applyProfile(AppUser user, UpdateUserRequest request) {
        user.setName(request.name().trim());
        user.setJobTitle(request.jobTitle());
        user.setPhone(request.phone());
    }
}
