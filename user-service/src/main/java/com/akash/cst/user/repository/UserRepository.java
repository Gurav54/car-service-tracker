package com.akash.cst.user.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.akash.cst.user.domain.Users;

/**
 * Database access for the users table.
 *
 * Spring Data builds the SQL from the method name, so we write no implementation.
 * Example: existsByEmail("akash@test.com")
 *          -> SELECT ... FROM users WHERE email = 'akash@test.com'  (case-insensitive because of citext)
 */
public interface UserRepository extends JpaRepository<Users, UUID> {

	boolean existsByEmail(String email);

	Optional<Users> findByEmail(String email);

}
