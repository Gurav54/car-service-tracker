package com.akash.cst.user.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

import com.akash.cst.user.constants.Role;

/**
 * One row of the "users" table.
 *
 * The table itself is created by Flyway (V1__create_users_table.sql).
 * Hibernate only checks that these fields match the table (ddl-auto: validate).
 */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)   // JPA needs an empty constructor; protected so others don't use it
public class Users {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)  // Java creates the UUID before insert
    private UUID id;

    @Column(nullable = false, columnDefinition = "citext")  // citext = case-insensitive text in Postgres
    private String email;                                    // Example: "Akash@Test.com" equals "akash@test.com"

    @Column(name = "password_hash", nullable = false)        // only the BCrypt hash, never the real password
    private String passwordHash;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)                             // saved as "USER", not as 0
    @Column(nullable = false)
    private Role role = Role.USER;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;                               // Instant = exact moment in UTC

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Only the sign-up fields.
     * id     -> created by Hibernate
     * dates  -> set in onCreate()
     * role / active -> default values above
     */
    public Users(String email, String passwordHash, String fullName) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
    }

    /** Soft delete: we turn the user off instead of deleting the row. */
    public void deactivate() {
        this.active = false;
    }

    // Runs just before INSERT.
    // We set the dates here because Hibernate sends NULL for these columns,
    // so the DB default (now()) would never be used.
    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    // Runs just before UPDATE.
    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
