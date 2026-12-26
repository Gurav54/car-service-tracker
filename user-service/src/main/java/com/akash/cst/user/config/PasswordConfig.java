package com.akash.cst.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Creates the password hasher.
 *
 * BCrypt is one-way: we can never get the real password back from the hash.
 * At login we hash the typed password again and compare the two hashes (matches()).
 *
 * Example:
 *   "secret123"  ->  "$2a$10$N9qo8uLOickgx2ZMRZoMye..."
 *    $2a = version, $10 = cost (2^10 rounds), next 22 chars = salt, rest = hash
 */
@Configuration
public class PasswordConfig {

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}
