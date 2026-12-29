package com.platform.user.auth;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import com.platform.user.config.JwtProperties;
import com.platform.user.user.Role;
import com.platform.user.user.User;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenServiceTest {

    @Test
    void issuesValidRs256TokenVerifiableViaJwksPublicKey() throws Exception {
        JwtProperties props = new JwtProperties(
                "https://auth.platform.test",
                Duration.ofMinutes(15),
                Duration.ofDays(14),
                "",
                "",
                "test-kid-1"
        );
        JwtKeyProvider keyProvider = new JwtKeyProvider(props);
        JwtTokenService tokenService = new JwtTokenService(keyProvider, props);

        User user = new User("alice@example.com", "Alice", "hash", false);
        user.setRoles(Set.of(new Role("USER", "Standard user"), new Role("ADMIN", "Admin")));

        JwtTokenService.AccessToken accessToken = tokenService.issueAccessToken(user);
        SignedJWT parsed = SignedJWT.parse(accessToken.token());

        assertThat(parsed.getHeader().getKeyID()).isEqualTo("test-kid-1");
        assertThat(parsed.verify(new RSASSAVerifier(keyProvider.publicKey()))).isTrue();
        assertThat(parsed.getJWTClaimsSet().getIssuer()).isEqualTo("https://auth.platform.test");
        assertThat(parsed.getJWTClaimsSet().getSubject()).isEqualTo(user.getId().toString());
        assertThat(parsed.getJWTClaimsSet().getStringClaim("email")).isEqualTo("alice@example.com");
        assertThat(parsed.getJWTClaimsSet().getStringListClaim("roles")).containsExactly("ADMIN", "USER");
        assertThat(keyProvider.publicJwkSet().getKeys()).hasSize(1);
        assertThat(keyProvider.publicJwkSet().getKeyByKeyId("test-kid-1").isPrivate()).isFalse();
    }
}
