package com.akash.cst.user.constants;

/**
 * User roles.
 *
 * Must match the CHECK rule in the database (V1 migration: role IN ('USER', 'ADMIN')).
 * To add a new role:
 *   Step 1: add it here
 *   Step 2: add a new Flyway migration (V2...) that updates the CHECK rule
 *
 * Saved as text ("USER") because the entity uses EnumType.STRING.
 */
public enum Role {
    USER,
    ADMIN
}
