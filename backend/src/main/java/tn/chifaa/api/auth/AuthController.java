package tn.chifaa.api.auth;

import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.chifaa.api.config.ChifaaProperties;
import tn.chifaa.api.error.ApiException;
import tn.chifaa.api.security.Role;
import tn.chifaa.api.security.TokenService;

/**
 * M1 : inscription et connexion par téléphone, avec un code SMS simulé.
 *
 * <p>Le téléphone ne fait que passer : la base le chiffre dans identities et n'en garde
 * qu'une empreinte pour retrouver le compte.</p>
 */
@Tag(name = "M1 - Inscription et connexion")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    static final String PHONE_PATTERN = "^\\+[0-9]{8,15}$";

    private final OtpService otp;
    private final TokenService tokens;
    private final JdbcClient db;
    private final ChifaaProperties properties;

    public AuthController(OtpService otp, TokenService tokens, JdbcClient db, ChifaaProperties properties) {
        this.otp = otp;
        this.tokens = tokens;
        this.db = db;
        this.properties = properties;
    }

    public record OtpRequest(@NotBlank @Pattern(regexp = PHONE_PATTERN) String phone) {
    }

    /** demoCode n'est rempli qu'en démonstration (OTP_EXPOSE_CODE=true). */
    public record OtpResponse(long expiresIn, String demoCode) {
    }

    @Operation(summary = "Envoie un code de connexion (SMS simulé)",
            description = "Même réponse que le numéro ait un compte ou non.")
    @PostMapping("/otp")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public OtpResponse requestCode(@Valid @RequestBody OtpRequest request) {
        String code = otp.issue(request.phone());
        if (code == null) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Trop de codes demandés. Réessayez plus tard.");
        }
        return new OtpResponse(properties.otp().ttl().toSeconds(),
                properties.otp().exposeCode() ? code : null);
    }

    public record Consents(@NotNull Boolean service, @NotNull Boolean health, @NotNull Boolean survey) {
    }

    public record RegisterRequest(
            @NotBlank @Pattern(regexp = PHONE_PATTERN) String phone,
            @NotBlank @Pattern(regexp = "^[0-9]{6}$") String code,
            @Size(max = 50) String displayName,
            @NotBlank String ageBand,
            @NotBlank String governorate,
            @NotBlank String preferredLanguage,
            /** Réponse à « Avez-vous 18 ans ou plus ? ». */
            @NotNull Boolean adult,
            @NotNull @Valid Consents consents) {
    }

    @Operation(summary = "Crée le compte, l'identité chiffrée et les consentements, ou rien")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public TokenService.Token register(@Valid @RequestBody RegisterRequest r) {
        if (!r.adult()) {
            throw ApiException.badRequest("Inscription réservée aux personnes de 18 ans et plus");
        }
        if (!r.consents().service()) {
            throw ApiException.badRequest("Le consentement au service est nécessaire pour créer un compte");
        }
        requireCode(r.phone(), r.code());

        UUID userPid = db.sql("""
                        SELECT register_user(:phone, :name, :age, :gov, :lang, TRUE, TRUE,
                                             :health, :survey, :version)""")
                .param("phone", r.phone())
                .param("name", r.displayName())
                .param("age", r.ageBand())
                .param("gov", r.governorate())
                .param("lang", r.preferredLanguage())
                .param("health", r.consents().health())
                .param("survey", r.consents().survey())
                .param("version", properties.consentVersion())
                .query(UUID.class).single();
        return tokens.issue(userPid.toString(), Role.USER);
    }

    public record LoginRequest(
            @NotBlank @Pattern(regexp = PHONE_PATTERN) String phone,
            @NotBlank @Pattern(regexp = "^[0-9]{6}$") String code) {
    }

    @Operation(summary = "Connexion d'une utilisatrice avec le code reçu")
    @PostMapping("/login")
    @Transactional
    public TokenService.Token login(@Valid @RequestBody LoginRequest r) {
        requireCode(r.phone(), r.code());
        UUID userPid = db.sql("SELECT find_login(:phone)")
                .param("phone", r.phone())
                .query(UUID.class).optional()
                .orElseThrow(AuthController::invalidCredentials);

        db.sql("""
                        UPDATE users SET last_active_date = CURRENT_DATE
                        WHERE user_pid = :pid AND last_active_date IS DISTINCT FROM CURRENT_DATE""")
                .param("pid", userPid).update();
        return tokens.issue(userPid.toString(), Role.USER);
    }

    private void requireCode(String phone, String code) {
        if (!otp.verify(phone, code)) {
            throw invalidCredentials();
        }
    }

    /** Même message pour un mauvais code et un numéro inconnu. */
    static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Code invalide ou expiré");
    }
}
