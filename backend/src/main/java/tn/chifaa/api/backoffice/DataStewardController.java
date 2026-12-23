package tn.chifaa.api.backoffice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.chifaa.api.error.ApiException;
import tn.chifaa.api.security.CurrentUser;

/**
 * B5 (demandes des utilisatrices), B6 (journal d'accès), B7 (tableau de bord)
 * et gestion des comptes de l'équipe.
 */
@Tag(name = "B5 / B6 / B7 - Données, journal et tableau de bord")
@RestController
@RequestMapping("/api/v1/staff")
public class DataStewardController {

    private final JdbcClient db;
    private final AccessLog accessLog;

    public DataStewardController(JdbcClient db, AccessLog accessLog) {
        this.db = db;
        this.accessLog = accessLog;
    }

    // ------------------------------------------------------------------ B5

    public record DataRequest(String requestId, UUID userPid, String handledBy, String recordType,
                              LocalDate receivedAt, LocalDate closedAt, String outcome, boolean inpdpNotified) {
    }

    private static final String SELECT_REQUEST = """
            SELECT request_id, user_pid, handled_by, record_type, received_at, closed_at, outcome, inpdp_notified
            FROM data_requests
            """;

    @Operation(summary = "Demandes d'accès, de correction et de suppression ; ouvertes d'abord")
    @GetMapping("/data-requests")
    @PreAuthorize("hasRole('DATA_STEWARD')")
    public List<DataRequest> requests(@RequestParam(defaultValue = "false") boolean openOnly) {
        return db.sql(SELECT_REQUEST + """
                        WHERE NOT :openOnly OR closed_at IS NULL
                        ORDER BY closed_at IS NOT NULL, received_at, request_id""")
                .param("openOnly", openOnly)
                .query(DataRequest.class).list();
    }

    @Operation(summary = "Exécute une demande de suppression : le compte et ses données sont effacés",
            description = "Consentements, alertes et demandes restent comme preuves, sans lien vers la personne.")
    @PostMapping("/data-requests/{requestId}/execute-deletion")
    @PreAuthorize("hasRole('DATA_STEWARD')")
    @Transactional
    public DataRequest executeDeletion(@PathVariable String requestId) {
        DataRequest request = findRequest(requestId);
        if (!"Deletion request".equals(request.recordType()) || request.closedAt() != null) {
            throw ApiException.badRequest("Seule une demande de suppression ouverte peut être exécutée");
        }
        if (request.userPid() == null) {
            throw ApiException.badRequest("Ce compte n'existe plus");
        }
        db.sql("UPDATE data_requests SET handled_by = :staff WHERE request_id = :id")
                .param("staff", CurrentUser.staffId()).param("id", requestId).update();
        accessLog.record("users", request.userPid().toString(), "Delete", "Support");
        db.sql("SELECT delete_account(:pid)").param("pid", request.userPid()).query(String.class).single();
        return findRequest(requestId);
    }

    public record Closing(@NotBlank @Size(max = 2000) String outcome, Boolean inpdpNotified) {
    }

    @Operation(summary = "Clôt une demande avec la suite donnée")
    @PutMapping("/data-requests/{requestId}/close")
    @PreAuthorize("hasRole('DATA_STEWARD')")
    public DataRequest close(@PathVariable String requestId, @Valid @RequestBody Closing closing) {
        DataRequest request = findRequest(requestId);
        if (request.closedAt() != null) {
            throw ApiException.badRequest("Demande déjà close");
        }
        db.sql("""
                        UPDATE data_requests SET handled_by = :staff, closed_at = CURRENT_DATE, outcome = :outcome,
                               inpdp_notified = coalesce(:inpdp, inpdp_notified)
                        WHERE request_id = :id""")
                .param("staff", CurrentUser.staffId()).param("outcome", closing.outcome())
                .param("inpdp", closing.inpdpNotified()).param("id", requestId).update();
        return findRequest(requestId);
    }

    private DataRequest findRequest(String requestId) {
        return db.sql(SELECT_REQUEST + " WHERE request_id = :id")
                .param("id", requestId)
                .query(DataRequest.class).optional()
                .orElseThrow(() -> ApiException.notFound("Demande"));
    }

    // ------------------------------------------------------------------ B6

    public record AccessLogEntry(UUID logId, String staffId, String tableName, String recordRef, String action,
                                 String purpose, OffsetDateTime accessedAt) {
    }

    @Operation(summary = "Journal d'accès (lecture seule), du plus récent au plus ancien")
    @GetMapping("/access-log")
    @PreAuthorize("hasAnyRole('DATA_STEWARD', 'ADMIN')")
    public List<AccessLogEntry> accessLog(@RequestParam(defaultValue = "200") int limit) {
        return db.sql("""
                        SELECT log_id, staff_id, table_name, record_ref, action, purpose, accessed_at
                        FROM access_log ORDER BY accessed_at DESC LIMIT :limit""")
                .param("limit", Math.clamp(limit, 1, 1000))
                .query(AccessLogEntry.class).list();
    }

    // ------------------------------------------------------------------ B7

    public record Indicator(String indicator, String groupLabel, BigDecimal value) {
    }

    @Operation(summary = "Indicateurs agrégés ; aucun groupe de moins de 5 personnes")
    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('DATA_STEWARD', 'ADMIN')")
    public List<Indicator> dashboard() {
        return db.sql("SELECT indicator, group_label, value FROM dashboard_stats ORDER BY indicator, group_label")
                .query(Indicator.class).list();
    }

    // ------------------------------------------------------------------ Comptes de l'équipe

    public record StaffAccount(String staffId, String login, String role, boolean mfaEnabled, boolean active) {
    }

    @Operation(summary = "Comptes de l'équipe (sans les mots de passe)")
    @GetMapping("/accounts")
    @PreAuthorize("hasRole('ADMIN')")
    public List<StaffAccount> accounts() {
        return db.sql("SELECT staff_id, login, role, mfa_enabled, active FROM staff ORDER BY staff_id")
                .query(StaffAccount.class).list();
    }

    public record Activation(@NotNull Boolean active) {
    }

    @Operation(summary = "Active ou désactive un compte ; un compte n'est jamais supprimé")
    @PutMapping("/accounts/{staffId}/active")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setActive(@PathVariable String staffId, @Valid @RequestBody Activation activation) {
        if (staffId.equals(CurrentUser.staffId()) && !activation.active()) {
            throw ApiException.badRequest("Vous ne pouvez pas désactiver votre propre compte");
        }
        int rows = db.sql("UPDATE staff SET active = :active WHERE staff_id = :id")
                .param("active", activation.active()).param("id", staffId).update();
        if (rows == 0) {
            throw ApiException.notFound("Compte");
        }
    }
}
