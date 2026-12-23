package tn.chifaa.api.user;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.chifaa.api.config.SqlArrays;
import tn.chifaa.api.error.ApiException;
import tn.chifaa.api.security.CurrentUser;

/**
 * M3 : espace santé.
 *
 * <p>Le consentement « Health data » est vérifié par la base elle-même : sans lui, les
 * fonctions SQL échouent (SQLSTATE 42501) et l'API répond 403.</p>
 */
@Tag(name = "M3 - Espace santé")
@RestController
@RequestMapping("/api/v1/me/health")
public class HealthController {

    private final JdbcClient db;

    public HealthController(JdbcClient db) {
        this.db = db;
    }

    /** Chaque champ vaut null quand l'utilisatrice préfère ne pas répondre. */
    public record HealthProfile(
            String cancerType, String carePhase, String diagnosisPeriodBand,
            @Min(1950) @Max(2100) Integer diagnosisYear, String facilityType,
            Boolean fertilityInfoInterest, @Size(max = 10) List<String> treatmentTypes,
            String healthConsentVersion, OffsetDateTime updatedAt) {
    }

    @Operation(summary = "Mon parcours de soins (consentement santé requis)")
    @GetMapping("/profile")
    public HealthProfile profile() {
        return db.sql("SELECT * FROM get_health_profile(:pid)")
                .param("pid", CurrentUser.userPid())
                .query((rs, n) -> new HealthProfile(
                        rs.getString("cancer_type"), rs.getString("care_phase"),
                        rs.getString("diagnosis_period_band"),
                        (Integer) rs.getObject("diagnosis_year", Integer.class),
                        rs.getString("facility_type"),
                        (Boolean) rs.getObject("fertility_info_interest", Boolean.class),
                        strings(rs, "treatment_types"),
                        rs.getString("health_consent_version"),
                        rs.getObject("updated_at", OffsetDateTime.class)))
                .optional()
                .orElseThrow(() -> ApiException.notFound("Parcours de soins"));
    }

    @Operation(summary = "Crée ou remplace mon parcours de soins")
    @PutMapping("/profile")
    public HealthProfile saveProfile(@Valid @RequestBody HealthProfile p) {
        List<String> treatments = p.treatmentTypes() == null ? List.of() : p.treatmentTypes();
        db.sql("""
                        SELECT save_health_profile(:pid, :cancer, :phase, :period, :year,
                                                   :facility, :fertility, :treatments)""")
                .param("pid", CurrentUser.userPid())
                .param("cancer", p.cancerType())
                .param("phase", p.carePhase())
                .param("period", p.diagnosisPeriodBand())
                .param("year", p.diagnosisYear())
                .param("facility", p.facilityType())
                .param("fertility", p.fertilityInfoInterest())
                .param("treatments", SqlArrays.text(treatments), java.sql.Types.ARRAY)
                .query((rs, n) -> 0).list();
        return profile();
    }

    public record Checkin(UUID checkinId, LocalDate checkinDate, List<String> sideEffects) {
    }

    @Operation(summary = "Historique de mes bilans, du plus récent au plus ancien")
    @GetMapping("/checkins")
    public List<Checkin> checkins() {
        return db.sql("SELECT * FROM get_checkins(:pid)")
                .param("pid", CurrentUser.userPid())
                .query((rs, n) -> new Checkin(rs.getObject("checkin_id", UUID.class),
                        rs.getObject("checkin_date", LocalDate.class), strings(rs, "side_effects")))
                .list();
    }

    public record NewCheckin(@NotNull @PastOrPresent LocalDate checkinDate,
                             @NotNull @Size(max = 11) List<String> sideEffects) {
    }

    @Operation(summary = "Ajoute un bilan ; une liste vide signifie « aucun effet ressenti »")
    @PostMapping("/checkins")
    @ResponseStatus(HttpStatus.CREATED)
    public Checkin addCheckin(@Valid @RequestBody NewCheckin c) {
        UUID id = db.sql("SELECT add_checkin(:pid, :date, :effects)")
                .param("pid", CurrentUser.userPid())
                .param("date", c.checkinDate())
                .param("effects", SqlArrays.text(c.sideEffects()), java.sql.Types.ARRAY)
                .query(UUID.class).single();
        return new Checkin(id, c.checkinDate(), c.sideEffects().stream().distinct().sorted().toList());
    }

    static List<String> strings(ResultSet rs, String column) throws SQLException {
        Array array = rs.getArray(column);
        return array == null ? List.of() : List.of((String[]) array.getArray());
    }
}
