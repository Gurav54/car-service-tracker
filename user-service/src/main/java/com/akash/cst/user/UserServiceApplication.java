package com.akash.cst.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the user-service.
 *
 * Flow when the app starts:
 *   Step 1: Spring Boot starts and scans this package (com.akash.cst.user) for beans.
 *   Step 2: Flyway runs new SQL migrations (db/migration) on user_db.
 *   Step 3: Hibernate checks that our entities match the tables (ddl-auto: validate).
 *   Step 4: Tomcat starts on port 8081.
 *
 * @ConfigurationPropertiesScan finds records like RsaKeyProperties and fills them
 * with values from application.yml.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class UserServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(UserServiceApplication.class, args);
	}

}
