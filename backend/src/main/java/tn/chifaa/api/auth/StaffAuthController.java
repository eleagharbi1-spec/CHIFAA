package tn.chifaa.api.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.chifaa.api.error.ApiException;
import tn.chifaa.api.security.Role;
import tn.chifaa.api.security.TokenService;

/**
 * B1 : connexion du personnel, mot de passe haché en bcrypt dans staff.password_hash.
 *
 * <p>La double authentification (staff.mfa_enabled) n'est pas encore branchée : elle
 * demandera un second facteur avant de délivrer le jeton.</p>
 */
@Tag(name = "B1 - Authentification de l'équipe")
@RestController
@RequestMapping("/api/v1/staff/auth")
public class StaffAuthController {

    private final JdbcClient db;
    private final PasswordEncoder passwords;
    private final TokenService tokens;
    /** Hachage factice : la vérification prend le même temps, que le compte existe ou non. */
    private final String dummyHash;

    public StaffAuthController(JdbcClient db, PasswordEncoder passwords, TokenService tokens) {
        this.db = db;
        this.passwords = passwords;
        this.tokens = tokens;
        this.dummyHash = passwords.encode(java.util.UUID.randomUUID().toString());
    }

    public record StaffLoginRequest(@NotBlank @Size(max = 100) String login,
                                    @NotBlank @Size(max = 200) String password) {
    }

    private record StaffAccount(String staffId, String passwordHash, String role, boolean active) {
    }

    @Operation(summary = "Connexion d'un membre de l'équipe")
    @PostMapping("/login")
    public TokenService.Token login(@Valid @RequestBody StaffLoginRequest request) {
        StaffAccount account = db.sql("""
                        SELECT staff_id, password_hash, role, active FROM staff WHERE login = :login""")
                .param("login", request.login())
                .query(StaffAccount.class).optional().orElse(null);

        String hash = account == null ? dummyHash : account.passwordHash();
        boolean matches = passwords.matches(request.password(), hash);
        if (account == null || !matches || !account.active()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Identifiant ou mot de passe incorrect");
        }
        return tokens.issue(account.staffId(), Role.fromDb(account.role()));
    }
}
