package tn.chifaa.api.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;
import tn.chifaa.api.config.ChifaaProperties;

/**
 * Jetons d'accès à durée limitée (HS256).
 *
 * <p>Le sujet est le user_pid pour une utilisatrice, le staff_id pour l'équipe :
 * le jeton ne contient jamais de téléphone ni de nom.</p>
 */
@Service
public class TokenService {

    static final String ISSUER = "chifaa-api";
    public static final String ROLE_CLAIM = "role";

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final ChifaaProperties.Jwt settings;

    public TokenService(ChifaaProperties properties) {
        this.settings = properties.jwt();
        SecretKey key = new SecretKeySpec(
                settings.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.encoder = NimbusJwtEncoder.withSecretKey(key).build();
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }

    public JwtDecoder decoder() {
        return decoder;
    }

    public Token issue(String subject, Role role) {
        Duration ttl = role == Role.USER ? settings.userTtl() : settings.staffTtl();
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .claim(ROLE_CLAIM, role.name())
                .build();
        String value = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new Token(value, "Bearer", ttl.toSeconds(), role.name());
    }

    public record Token(String accessToken, String tokenType, long expiresIn, String role) {
    }
}
