package com.akash.cst.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // CSRF sirf cookie-based login ka khatra hai. Hum token Authorization header mein bhejenge.
            .csrf(csrf -> csrf.disable())

            // Stateless: server koi session (JSESSIONID) nahi rakhega, har request apna token laayegi.
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // Browser wala login form aur Basic auth popup band.
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())

            .authorizeHttpRequests(auth -> auth
                // Khule endpoints
                .requestMatchers(HttpMethod.POST, "/api/users/signup").permitAll()
                .requestMatchers("/api/auth/**").permitAll()      // login (Step 4.4)
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/error").permitAll()           // Spring ka error page bhi khula, warna asli error ki jagah 401 dikhega
                // Baaki sab ke liye login chahiye
                .anyRequest().authenticated())

            // Bina login ke request aaye to 401 do. (Koi login method set na ho, to Spring default 403 deta hai.)
            .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));

        return http.build();
    }
}
