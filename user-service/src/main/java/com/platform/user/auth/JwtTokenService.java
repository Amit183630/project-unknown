package com.platform.user.auth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.platform.user.common.id.UuidV7Generator;
import com.platform.user.config.JwtProperties;
import com.platform.user.user.Role;
import com.platform.user.user.User;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Date;
import java.util.List;

@Service
public class JwtTokenService {

    private final JwtKeyProvider keyProvider;
    private final JwtProperties props;

    public JwtTokenService(JwtKeyProvider keyProvider, JwtProperties props) {
        this.keyProvider = keyProvider;
        this.props = props;
    }

    public record AccessToken(String token, Instant expiresAt, long expiresInSeconds) {
    }

    public AccessToken issueAccessToken(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(props.accessTokenTtl());
        List<String> roles = user.getRoles().stream()
                .map(Role::getName)
                .sorted()
                .toList();

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .jwtID(UuidV7Generator.generate().toString())
                .issuer(props.issuer())
                .subject(user.getId().toString())
                .issueTime(Date.from(now))
                .notBeforeTime(Date.from(now))
                .expirationTime(Date.from(expiresAt))
                .claim("email", user.getEmail())
                .claim("name", user.getDisplayName())
                .claim("roles", roles)
                .build();

        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(JOSEObjectType.JWT)
                .keyID(keyProvider.signingKey().getKeyID())
                .build();

        try {
            SignedJWT signedJwt = new SignedJWT(header, claims);
            signedJwt.sign(new RSASSASigner(keyProvider.signingKey()));
            return new AccessToken(signedJwt.serialize(), expiresAt, props.accessTokenTtl().toSeconds());
        } catch (JOSEException ex) {
            throw new IllegalStateException("Failed to sign RS256 access token", ex);
        }
    }
}
