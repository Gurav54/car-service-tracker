package com.akash.cst.user.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.akash.cst.user.domain.Users;

public interface UserRepository extends JpaRepository<Users, UUID> {
	
	boolean existsByEmail(String email);
	
	Optional<Users> findByEmail(String email);

}
