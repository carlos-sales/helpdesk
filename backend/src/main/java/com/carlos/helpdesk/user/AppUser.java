package com.carlos.helpdesk.user;

import com.carlos.helpdesk.organization.Organization;
import jakarta.persistence.*;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "app_user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppUser {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(
            fetch = FetchType.LAZY,
            optional = false) // fetch = LAZY - o Hibernate não busca a organização quando carrega o usuário
    @JoinColumn(name = "organization_id", nullable = false, updatable = false)
    private Organization organization;

    @Setter
    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 254)
    private String email; // sem @Setter. Só se muda pelo método changeEmail

    @Column(nullable = false)
    private String passwordHash; // sem @Setter. Só muda pelo changePassword

    @Setter
    @Column(length = 120)
    private String jobTitle;

    @Setter
    @Column(length = 30)
    private String phone;

    @Setter
    @Column(nullable = false)
    private boolean active;

    @Column(nullable = false)
    private boolean emailVerified;

    @Column(nullable = false)
    private int failedLoginAttempts;

    private Instant lockedUntil;
    private Instant lastLoginAt;

    @Column(nullable = false)
    private Instant passwordChangedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    @Version // lock otimista. A cada UPDATE, o Hibernate soma 1 e confere se ninguém salvou antes. Se duas pessoas
    // editarem o mesmo usuário ao mesmo tempo, a segunda recebe erro em vez de apagar a mudança da primeira
    // sem saber
    private int version;

    public AppUser(Organization organization, String name, String email, String passwordHash, Instant now) {
        this.organization = organization;
        this.name = name;
        changeEmail(email);
        this.passwordHash = passwordHash;
        this.passwordChangedAt = now;
        this.active = true;
    }

    public void changeEmail(String email) {
        this.email = email.trim().toLowerCase(Locale.ROOT);
    }

    public void changePassword(String newPasswordHash, Instant now) {
        this.passwordHash = newPasswordHash;
        this.passwordChangedAt = now;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AppUser other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return AppUser.class.hashCode();
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public void registerFailedLogin(Instant now, int maxAttempts, Duration lockDuration) {
        failedLoginAttempts++;
        if (failedLoginAttempts >= maxAttempts) {
            lockedUntil = now.plus(lockDuration);
            failedLoginAttempts = 0;
        }
    }

    public void registerSuccessfulLogin(Instant now) {
        failedLoginAttempts = 0;
        lockedUntil = null;
        lastLoginAt = now;
    }

    public void clearLoginLock() {
        failedLoginAttempts = 0;
        lockedUntil = null;
    }
}
