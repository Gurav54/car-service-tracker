package com.akash.cst.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

import lombok.RequiredArgsConstructor;

/**
 * Creates the two JWT "machines":
 *   - JwtEncoder: SIGNS a token with the PRIVATE key (used at login).
 *   - JwtDecoder: VERIFIES a token with the PUBLIC key (used on every request).
 *
 * Why two keys (RS256)?
 *   Only user-service has the private key, so only it can create tokens.
 *   Other services get only the public key, so they can check tokens but never create them.
 */
@Configuration
@RequiredArgsConstructor
public class JwtConfig {

    private final RsaKeyProperties rsaKeys;

    @Bean
    public JwtEncoder jwtEncoder() {
        // Step 1: Put both keys into one RSAKey object (the format the Nimbus library needs).
        //         keyID is the name of the key. It goes into the token header as "kid".
        //         Example header: {"alg":"RS256","kid":"cst-key-1"}
        RSAKey rsaKey = new RSAKey.Builder(rsaKeys.publicKey())
                .privateKey(rsaKeys.privateKey())
                .keyID("cst-key-1")
                .build();

        // Step 2: Put the key into a key set (like a key ring).
        //         Real systems keep more than one key here when they rotate keys.
        JWKSource<SecurityContext> keySource = new ImmutableJWKSet<>(new JWKSet(rsaKey));

        // Step 3: Give the key set to the encoder.
        return new NimbusJwtEncoder(keySource);
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        // The decoder needs only the PUBLIC key, because it only checks tokens.
        // It checks: is the signature valid? Is the token expired?
        return NimbusJwtDecoder.withPublicKey(rsaKeys.publicKey()).build();
    }
}
