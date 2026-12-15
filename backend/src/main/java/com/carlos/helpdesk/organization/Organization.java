package com.carlos.helpdesk.organization;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "organization")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Organization {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Setter
    @Column(nullable = false, length = 120)
    private String name;

    @Column(
            nullable = false,
            length = 60,
            updatable = false) // Um slug que muda quebra URLs, então ele é fixo depois de criado
    private String slug;

    @Setter
    @Column(nullable = false, length = 10)
    private String ticketPrefix;

    @Column(nullable = false)
    private long
            nextTicketNumber; // Esse contador só é incrementado pelo UPDATE ... RETURNING direto no banco, porque é a
    // única forma de duas aberturas simultâneas não pegarem o mesmo número

    @Setter
    @Column(nullable = false, length = 60)
    private String timezone;

    @Setter
    @Column(nullable = false)
    private boolean active;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    public Organization(String name, String slug) {
        this.name = name;
        this.slug = slug;
        this.ticketPrefix = "HD";
        this.nextTicketNumber = 1;
        this.timezone = "America/Sao_Paulo";
        this.active = true;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Organization other)) return false;
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Organization.class.hashCode();
    }
}
