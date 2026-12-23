package tn.chifaa.api.content;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.chifaa.api.error.ApiException;

/**
 * M4 : bibliothèque. Ne lit que la vue visible_kb_items : fiches « Clinically approved »
 * et non expirées. Un brouillon ou une fiche retirée n'est jamais renvoyé.
 */
@Tag(name = "M4 - Bibliothèque de contenus validés")
@RestController
@RequestMapping("/api/v1/kb")
public class KbController {

    private final JdbcClient db;

    public KbController(JdbcClient db) {
        this.db = db;
    }

    public record KbSummary(String contentId, String title, String topic, String language,
                            String evidenceLevel, LocalDate reviewDate, boolean isFictional) {
    }

    public record KbItem(String contentId, String title, String topic, String language,
                         String contentText, String sourceType, String sourceReference,
                         String evidenceLevel, String localApplicability, String contentVersion,
                         LocalDate reviewDate, LocalDate expiryDate, boolean isFictional) {
    }

    @Operation(summary = "Liste des fiches visibles, filtrée par sujet, langue ou mot-clé")
    @GetMapping
    public List<KbSummary> list(@RequestParam(required = false) String topic,
                                @RequestParam(required = false) String language,
                                @RequestParam(required = false) @Size(max = 100) String q) {
        return db.sql("""
                        SELECT content_id, title, topic, language, evidence_level, review_date, is_fictional
                        FROM visible_kb_items
                        WHERE (CAST(:topic AS text) IS NULL OR topic = :topic)
                          AND (CAST(:language AS text) IS NULL OR language = :language)
                          AND (CAST(:q AS text) IS NULL
                               OR strpos(lower(title || ' ' || content_text), lower(:q)) > 0)
                        ORDER BY topic, title""")
                .param("topic", blankToNull(topic))
                .param("language", blankToNull(language))
                .param("q", blankToNull(q))
                .query(KbSummary.class).list();
    }

    @Operation(summary = "Sujets qui ont au moins une fiche visible")
    @GetMapping("/topics")
    public List<String> topics() {
        return db.sql("SELECT DISTINCT topic FROM visible_kb_items ORDER BY topic")
                .query(String.class).list();
    }

    @Operation(summary = "Fiche détaillée : texte, source, date de revue, niveau de preuve")
    @GetMapping("/{contentId}")
    public KbItem get(@PathVariable String contentId) {
        return db.sql("""
                        SELECT content_id, title, topic, language, content_text, source_type,
                               source_reference, evidence_level, local_applicability, content_version,
                               review_date, expiry_date, is_fictional
                        FROM visible_kb_items WHERE content_id = :id""")
                .param("id", contentId)
                .query(KbItem.class).optional()
                .orElseThrow(() -> ApiException.notFound("Fiche"));
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
