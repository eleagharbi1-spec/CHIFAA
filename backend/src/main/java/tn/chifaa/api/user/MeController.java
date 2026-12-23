package tn.chifaa.api.user;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.chifaa.api.config.ChifaaProperties;
import tn.chifaa.api.error.ApiException;
import tn.chifaa.api.security.CurrentUser;

/**
 * M2 (profil) et M7 (mes données).
 *
 * <p>Toutes ces routes agissent sur la personne du jeton : aucune ne prend un
 * user_pid en paramètre, donc personne ne peut viser le compte d'une autre.</p>
 */
@Tag(name = "M2 / M7 - Profil et mes données")
@RestController
@RequestMapping("/api/v1/me")
public class MeController {

    private final JdbcClient db;
    private final ChifaaProperties properties;

    public MeController(JdbcClient db, ChifaaProperties properties) {
        this.db = db;
        this.properties = properties;
    }

    public record Profile(String ageBand, String governorate, String preferredLanguage,
                          String accessChannel, LocalDate registrationDate, LocalDate lastActiveDate) {
    }

    @Operation(summary = "Mon profil (tranche d'âge, gouvernorat, langue)")
    @GetMapping("/profile")
    public Profile profile() {
        return db.sql("""
                        SELECT age_band, governorate, preferred_language, access_channel,
                               registration_date, last_active_date
                        FROM users WHERE user_pid = :pid""")
                .param("pid", CurrentUser.userPid())
                .query(Profile.class).optional()
                .orElseThrow(() -> ApiException.notFound("Compte"));
    }

    public record ProfileUpdate(@NotBlank String ageBand, @NotBlank String governorate,
                                @NotBlank String preferredLanguage) {
    }

    @Operation(summary = "Modifie mon profil ; les listes sont vérifiées par la base")
    @PutMapping("/profile")
    public Profile updateProfile(@Valid @RequestBody ProfileUpdate update) {
        int rows = db.sql("""
                        UPDATE users SET age_band = :age, governorate = :gov,
                                         preferred_language = :lang, last_active_date = CURRENT_DATE
                        WHERE user_pid = :pid""")
                .param("age", update.ageBand())
                .param("gov", update.governorate())
                .param("lang", update.preferredLanguage())
                .param("pid", CurrentUser.userPid())
                .update();
        if (rows == 0) {
            throw ApiException.notFound("Compte");
        }
        return profile();
    }

    public record Consent(String consentId, String purpose, String version, String status,
                          OffsetDateTime givenAt, OffsetDateTime withdrawnAt, String captureMethod) {
    }

    @Operation(summary = "Mes consentements, du plus récent au plus ancien")
    @GetMapping("/consents")
    public List<Consent> consents() {
        return db.sql("""
                        SELECT consent_id, consent_purpose AS purpose, consent_version AS version,
                               consent_status AS status, given_at, withdrawn_at, capture_method
                        FROM consents WHERE user_pid = :pid ORDER BY given_at DESC, consent_id DESC""")
                .param("pid", CurrentUser.userPid())
                .query(Consent.class).list();
    }

    @Operation(summary = "Donne un consentement (service, health ou survey)")
    @PostMapping("/consents/{purpose}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void give(@PathVariable String purpose) {
        db.sql("SELECT give_consent(:pid, :purpose, :version)")
                .param("pid", CurrentUser.userPid())
                .param("purpose", ConsentPurpose.fromPath(purpose).dbValue)
                .param("version", properties.consentVersion())
                .query((rs, n) -> 0).list();
    }

    @Operation(summary = "Retire un consentement ; l'historique est conservé")
    @DeleteMapping("/consents/{purpose}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@PathVariable String purpose) {
        db.sql("SELECT withdraw_consent(:pid, :purpose)")
                .param("pid", CurrentUser.userPid())
                .param("purpose", ConsentPurpose.fromPath(purpose).dbValue)
                .query((rs, n) -> 0).list();
    }

    @Operation(summary = "Exporte toutes mes données en JSON",
            description = "Les données de santé ne sont incluses que si le consentement santé est donné.")
    @GetMapping(value = "/export", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> export() {
        String json = db.sql("SELECT export_my_data(:pid)::text")
                .param("pid", CurrentUser.userPid())
                .query(String.class).single();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"chifaa-mes-donnees.json\"")
                .body(json);
    }

    public record DeletionRequest(String requestId, LocalDate receivedAt) {
    }

    @Operation(summary = "Demande la suppression de mon compte",
            description = "La demande est traitée dans le back-office par le responsable des données.")
    @PostMapping("/deletion-request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public DeletionRequest requestDeletion() {
        UUID pid = CurrentUser.userPid();
        // Une seule demande ouverte à la fois : un deuxième appui renvoie la même.
        return db.sql("""
                        SELECT request_id, received_at FROM data_requests
                        WHERE user_pid = :pid AND record_type = 'Deletion request' AND closed_at IS NULL""")
                .param("pid", pid)
                .query(DeletionRequest.class).optional()
                .orElseGet(() -> db.sql("""
                                INSERT INTO data_requests (user_pid, record_type)
                                VALUES (:pid, 'Deletion request')
                                RETURNING request_id, received_at""")
                        .param("pid", pid)
                        .query(DeletionRequest.class).single());
    }
}
