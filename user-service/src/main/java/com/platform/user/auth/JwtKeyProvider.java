package com.platform.user.auth;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.platform.user.config.JwtProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.UUID;

/**
 * Manages the RSA key pair used to sign RS256 access tokens and expose the public JWKS.
 * - Production: loads PKCS#8 private PEM and X.509 public PEM from configured paths.
 * - Local/Dev: generates an ephemeral RSA-2048 key pair automatically.
 */
@Component
public class JwtKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtKeyProvider.class);

    private final RSAKey rsaJwk;
    private final JWKSet publicJwkSet;

    public JwtKeyProvider(JwtProperties props) {
        String kid = (props.keyId() != null && !props.keyId().isBlank())
                ? props.keyId().trim()
                : UUID.randomUUID().toString();

        KeyPair keyPair;
        if (hasText(props.privateKeyPath()) && hasText(props.publicKeyPath())) {
            keyPair = loadKeyPair(Path.of(props.privateKeyPath()), Path.of(props.publicKeyPath()));
            log.info("Loaded RSA JWT key pair from files [kid={}]", kid);
        } else {
            keyPair = generateEphemeralKeyPair();
            log.warn("Generated ephemeral RSA-2048 JWT key pair for local/dev use [kid={}]. "
                    + "Configure app.jwt.private-key-path and public-key-path in production.", kid);
        }

        this.rsaJwk = new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                .privateKey((RSAPrivateKey) keyPair.getPrivate())
                .keyID(kid)
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();
        this.publicJwkSet = new JWKSet(this.rsaJwk.toPublicJWK());
    }

    public RSAKey signingKey() {
        return rsaJwk;
    }

    public RSAPublicKey publicKey() {
        try {
            return rsaJwk.toRSAPublicKey();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to extract RSA public key", ex);
        }
    }

    public JWKSet publicJwkSet() {
        return publicJwkSet;
    }

    private KeyPair generateEphemeralKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate RSA key pair", ex);
        }
    }

    private KeyPair loadKeyPair(Path privateKeyPath, Path publicKeyPath) {
        try {
            byte[] privateDer = decodePem(Files.readString(privateKeyPath), "PRIVATE KEY");
            byte[] publicDer = decodePem(Files.readString(publicKeyPath), "PUBLIC KEY");

            KeyFactory kf = KeyFactory.getInstance("RSA");
            RSAPrivateKey privateKey = (RSAPrivateKey) kf.generatePrivate(new PKCS8EncodedKeySpec(privateDer));
            RSAPublicKey publicKey = (RSAPublicKey) kf.generatePublic(new X509EncodedKeySpec(publicDer));
            return new KeyPair(publicKey, privateKey);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to load RSA PEM key pair", ex);
        }
    }

    private byte[] decodePem(String pem, String type) {
        String normalized = pem
                .replace("-----BEGIN " + type + "-----", "")
                .replace("-----END " + type + "-----", "")
                .replaceAll("\\s+", "");
        return Base64.getDecoder().decode(normalized);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
