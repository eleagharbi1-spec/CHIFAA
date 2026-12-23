package tn.chifaa.api.backoffice;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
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
 * B2 : validation des contenus.
 *
 * <p>L'équipe contenu écrit les brouillons ; seul un relecteur clinique les approuve ou
 * les retire. Une fiche approuvée ne se modifie plus : on en crée une nouvelle version.</p>
 */
@Tag(name = "B2 - Validation des contenus")
@RestController
@RequestMapping("/api/v1/staff/kb")
public class StaffKbController {

    private static final String SELECT = """
            SELECT content_id, title, topic, language, content_text, source_type, source_reference,
                   evidence_level, local_applicability, content_version, approval_status,
                   clinical_reviewer, review_date, expiry_date, superseded_by, is_fictional
            FROM kb_items
            """;

    private final JdbcClient db;

    public StaffKbController(JdbcClient db) {
        this.db = db;
    }

    public record KbItem(String contentId, String title, String topic, String language, String contentText,
                         String sourceType, String sourceReference, String evidenceLevel,
                         String localApplicability, String contentVersion, String approvalStatus,
                         String clinicalReviewer, LocalDate reviewDate, LocalDate expiryDate,
                         String supersededBy, boolean isFictional) {
    }

    @Operation(summary = "Toutes les fiches, filtrées par statut (Draft, Clinically approved, Retired)")
    @GetMapping
    @PreAuthorize("hasAnyRole('CONTENT_TEAM', 'CLINICAL_REVIEWER')")
    public List<KbItem> list(@RequestParam(required = false) String status) {
        return db.sql(SELECT + """
                        WHERE CAST(:status AS text) IS NULL OR approval_status = :status
                        ORDER BY content_id""")
                .param("status", status)
                .query(KbItem.class).list();
    }

    @GetMapping("/{contentId}")
    @PreAuthorize("hasAnyRole('CONTENT_TEAM', 'CLINICAL_REVIEWER')")
    public KbItem get(@PathVariable String contentId) {
        return db.sql(SELECT + " WHERE content_id = :id")
                .param("id", contentId)
                .query(KbItem.class).optional()
                .orElseThrow(() -> ApiException.notFound("Fiche"));
    }

    public record Draft(@NotBlank @Size(max = 200) String title, @NotBlank @Size(max = 50) String topic,
                        @NotBlank String language, @NotBlank String contentText,
                        @NotBlank String sourceType, @NotBlank String sourceReference,
                        String evidenceLevel, String localApplicability) {
    }

    @Operation(summary = "Crée une fiche en brouillon (version v1.0, marquée fictive)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CONTENT_TEAM')")
    public KbItem create(@Valid @RequestBody Draft d) {
        String id = db.sql("""
                        INSERT INTO kb_items (title, topic, content_text, language, source_type, source_reference,
                                              evidence_level, local_applicability, content_version, is_fictional)
                        VALUES (:title, :topic, :text, :lang, :sourceType, :sourceRef, :evidence, :local,
                                'v1.0', TRUE)
                        RETURNING content_id""")
                .param("title", d.title()).param("topic", d.topic()).param("text", d.contentText())
                .param("lang", d.language()).param("sourceType", d.sourceType())
                .param("sourceRef", d.sourceReference()).param("evidence", d.evidenceLevel())
                .param("local", d.localApplicability())
                .query(String.class).single();
        return get(id);
    }

    @Operation(summary = "Modifie un brouillon ; refusé par la base pour une fiche approuvée ou retirée")
    @PutMapping("/{contentId}")
    @PreAuthorize("hasRole('CONTENT_TEAM')")
    public KbItem update(@PathVariable String contentId, @Valid @RequestBody Draft d) {
        int rows = db.sql("""
                        UPDATE kb_items SET title = :title, topic = :topic, content_text = :text, language = :lang,
                               source_type = :sourceType, source_reference = :sourceRef,
                               evidence_level = :evidence, local_applicability = :local
                        WHERE content_id = :id""")
                .param("title", d.title()).param("topic", d.topic()).param("text", d.contentText())
                .param("lang", d.language()).param("sourceType", d.sourceType())
                .param("sourceRef", d.sourceReference()).param("evidence", d.evidenceLevel())
                .param("local", d.localApplicability()).param("id", contentId)
                .update();
        if (rows == 0) {
            throw ApiException.notFound("Fiche");
        }
        return get(contentId);
    }

    @Operation(summary = "Crée une nouvelle version en brouillon (v1.0 devient v1.1)")
    @PostMapping("/{contentId}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CONTENT_TEAM')")
    public KbItem newVersion(@PathVariable String contentId) {
        String id = db.sql("SELECT new_kb_version(:id)").param("id", contentId)
                .query(String.class).single();
        return get(id);
    }

    public enum Decision { APPROVE, RETIRE }

    /** expiryDate : date de nouvelle revue, obligatoire pour une approbation. */
    public record Review(@NotNull Decision decision, @Future LocalDate expiryDate) {
    }

    @Operation(summary = "Relecture clinique : approuve un brouillon ou retire une fiche",
            description = "La date de revue et le code du relecteur sont enregistrés. Approuver une nouvelle "
                    + "version retire celle qu'elle remplace.")
    @PostMapping("/{contentId}/review")
    @PreAuthorize("hasRole('CLINICAL_REVIEWER')")
    @Transactional
    public KbItem review(@PathVariable String contentId, @Valid @RequestBody Review review) {
        KbItem item = get(contentId);
        if (review.decision() == Decision.APPROVE) {
            if (!"Draft".equals(item.approvalStatus())) {
                throw ApiException.badRequest("Seul un brouillon peut être approuvé");
            }
            if (review.expiryDate() == null) {
                throw ApiException.badRequest("La date de nouvelle revue est obligatoire");
            }
            db.sql("""
                            UPDATE kb_items SET approval_status = 'Clinically approved', clinical_reviewer = :staff,
                                   review_date = CURRENT_DATE, expiry_date = :expiry
                            WHERE content_id = :id""")
                    .param("staff", CurrentUser.staffId()).param("expiry", review.expiryDate())
                    .param("id", contentId).update();
            // L'ancienne version ne doit plus être visible une fois la nouvelle approuvée.
            db.sql("""
                            UPDATE kb_items SET approval_status = 'Retired'
                            WHERE superseded_by = :id AND approval_status <> 'Retired'""")
                    .param("id", contentId).update();
        } else {
            if ("Retired".equals(item.approvalStatus())) {
                throw ApiException.badRequest("Cette fiche est déjà retirée");
            }
            // Les dates de revue restent celles de l'approbation : les remplacer par aujourd'hui
            // violerait expiry_date > review_date pour une fiche déjà expirée.
            db.sql("""
                            UPDATE kb_items SET approval_status = 'Retired', clinical_reviewer = :staff
                            WHERE content_id = :id""")
                    .param("staff", CurrentUser.staffId()).param("id", contentId).update();
        }
        return get(contentId);
    }
}
