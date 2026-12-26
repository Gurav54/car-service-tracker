package com.akash.cst.user.config;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Holds the two RSA keys used for JWT.
 *
 * Spring reads these values from application.yml:
 *   jwt:
 *     public-key:  file:./keys/public.pem    -> publicKey
 *     private-key: file:./keys/private.pem   -> privateKey
 *
 * Spring opens each .pem file and converts the text into a real key object for us,
 * so we do not write any file-reading code.
 *
 * Example: "public-key" (with a dash) in YAML is matched to "publicKey" here.
 * This is called relaxed binding.
 */
@ConfigurationProperties(prefix = "jwt")
public record RsaKeyProperties(RSAPublicKey publicKey, RSAPrivateKey privateKey) {
}
