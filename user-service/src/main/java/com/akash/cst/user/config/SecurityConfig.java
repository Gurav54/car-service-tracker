package com.akash.cst.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security rules for every HTTP request.
 *
 * Flow of a request:
 *   Request -> SecurityFilterChain -> is the URL public?
 *     yes -> controller
 *     no  -> is there a valid "Authorization: Bearer <token>"?
 *              yes -> controller
 *              no  -> 401 Unauthorized
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // Step 1: Turn off CSRF.
            //         CSRF attacks use cookies that the browser sends by itself.
            //         We send the token in the Authorization header, not in a cookie, so CSRF is not a risk.
            .csrf(csrf -> csrf.disable())

            // Step 2: Stateless. The server keeps no session (no JSESSIONID).
            //         Every request must bring its own token.
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // Step 3: Turn off Spring's two built-in login ways. Only one way in: login API -> token.
            // formLogin = Spring's own HTML login page + session cookie.
            //   We build a REST API that logs in with JSON and returns a token, so we need neither.
            .formLogin(form -> form.disable())
            
            // httpBasic = send username + password with EVERY request (Base64, anyone can decode it)so ,
            //   We never send the password on every request, only the token, so it stays off thats why we disabled it 
            .httpBasic(basic -> basic.disable())

            // Step 4: Decide which URLs are public and which need a token.
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.POST, "/api/users/signup").permitAll()  // sign up
                .requestMatchers("/api/auth/**").permitAll()                         // login (Step 4.4)
                .requestMatchers("/actuator/health").permitAll()                     // health check
                .requestMatchers("/error").permitAll()   // Spring's error page. If locked, a real 500 would show as 401.
                .anyRequest().authenticated())           // everything else needs a valid token

            // Step 5: Check the token on every protected request.   [IMPORTANT]
            //
            // In simple words: this line tells Spring "check the token of every request".
            //   [IMPORTANT] This is AUTHENTICATION (who are you?), done with the token, not the password.
            //   [IMPORTANT] No database and no password are used here. Only the token and the public key ( public.pem file in keys folder).
            //
            // What Spring does for each protected request:
            //   1. Takes the token from the header.
            //        Example: Authorization: Bearer eyJhbGciOiJSUzI1NiJ9...
            //   2. Checks the stamp (signature) with the PUBLIC key -> is the token real or fake?
            //   3. Checks the expiry -> is the token still valid?
            //   4. All good -> request goes to the controller.
            //      No token / fake token / expired token -> Spring returns 401 by itself.
            //
            // Where does public.pem come in? It is not written here, it comes through 3 links:
            //   application.yml (jwt.public-key path) -> RsaKeyProperties (reads the file)
            //   -> JwtConfig.jwtDecoder() (builds the checker with that key)
            //
            // Customizer.withDefaults() = "use Spring's default settings".
            //   By default Spring finds our JwtDecoder bean from JwtConfig and uses it.
            //
            // [IMPORTANT] WHICH URLs need a token is decided in Step 4 (anyRequest().authenticated()).
            //       This line only switches on the token checker. Both work together.
            .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));

        return http.build();
    }

    /**
     * this AuthenticationManager Bean will call only when we hit Login API to check following things 
     *
     * Login flow:
     *   Login API -> AuthenticationManager -> DaoAuthenticationProvider
     *     1. asks AppUserDetailsService (loadUserByUsername method ) for the user's card (by email)
     *     2. checks the typed password against the card's BCrypt hash
     *     3. checks the user  is not is active or not  (is_active = true)
     *   All good -> authenticated. Anything wrong -> exception -> 401.
     *
     * Spring passes both arguments by itself:
     *   UserDetailsService -> our AppUserDetailsService (@Service)
     *   PasswordEncoder    -> the BCrypt bean from PasswordConfig
     *
     * Example:
     *   email = akash@test.com, password = secret123
     *   card hash = $2a$10$N9qo8...  ->  BCrypt.matches("secret123", hash) = true  ->  pass
     */
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        // Step 1: the worker that knows how to load a user from OUR database.
        //         "Dao" = Data Access Object, i.e. users come from a DB through our service.
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);

        // Step 2: tell the worker how passwords are checked (BCrypt).
        //         Strategy pattern: to switch to Argon2 later, only this line changes.
        provider.setPasswordEncoder(passwordEncoder);

        // Step 3: wrap the worker in a manager.
        //         ProviderManager can hold many providers (e.g. DB login + Google login later)
        //         and tries them one by one. For now we have only one.
        return new ProviderManager(provider);
    }
}
