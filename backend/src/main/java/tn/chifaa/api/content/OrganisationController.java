package tn.chifaa.api.content;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.chifaa.api.config.ChifaaProperties;
import tn.chifaa.api.error.ApiException;

/** M6 : annuaire de services. Sans filtre, renvoie tout l'annuaire pour la consultation hors ligne. */
@Tag(name = "M6 - Annuaire de services")
@RestController
@RequestMapping("/api/v1")
public class OrganisationController {

    static final String SELECT = """
            SELECT o.org_id, o.org_name, o.service_type, o.governorate, o.contact_phone, o.address,
                   o.cost, o.verified_date, o.verification_method,
                   ARRAY(SELECT l.language FROM organisation_languages l
                         WHERE l.org_id = o.org_id ORDER BY 1) AS languages
            FROM organisations o
            """;

    private final JdbcClient db;
    private final ChifaaProperties properties;

    public OrganisationController(JdbcClient db, ChifaaProperties properties) {
        this.db = db;
        this.properties = properties;
    }

    public record Organisation(String orgId, String orgName, String serviceType, String governorate,
                               String contactPhone, String address, String cost, LocalDate verifiedDate,
                               String verificationMethod, List<String> languages) {
    }

    @Operation(summary = "Recherche par gouvernorat (TN-xx) et par type de service")
    @GetMapping("/organisations")
    public List<Organisation> list(@RequestParam(required = false) String governorate,
                                   @RequestParam(required = false) String serviceType) {
        return db.sql(SELECT + """
                        WHERE (CAST(:gov AS text) IS NULL OR o.governorate = :gov)
                          AND (CAST(:type AS text) IS NULL OR o.service_type = :type)
                        ORDER BY o.governorate, o.service_type, o.org_name""")
                .param("gov", KbController.blankToNull(governorate))
                .param("type", KbController.blankToNull(serviceType))
                .query(OrganisationController::map).list();
    }

    @Operation(summary = "Fiche d'un service")
    @GetMapping("/organisations/{orgId}")
    public Organisation get(@PathVariable String orgId) {
        return db.sql(SELECT + " WHERE o.org_id = :id")
                .param("id", orgId)
                .query(OrganisationController::map).optional()
                .orElseThrow(() -> ApiException.notFound("Service"));
    }

    public record HelpResource(String name, String phone) {
    }

    @Operation(summary = "Ressources d'aide en cas de détresse",
            description = "Liste fournie par l'équipe CHIFAA (configuration), jamais inventée. Vide tant qu'elle n'est pas reçue.")
    @GetMapping("/help-resources")
    public List<HelpResource> helpResources() {
        return helpResourcesOf(properties);
    }

    public static List<HelpResource> helpResourcesOf(ChifaaProperties properties) {
        return properties.chat().helpResources().stream()
                .map(entry -> entry.split("\\|", 2))
                .map(parts -> new HelpResource(parts[0].trim(), parts.length > 1 ? parts[1].trim() : null))
                .toList();
    }

    public static Organisation map(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        java.sql.Array languages = rs.getArray("languages");
        return new Organisation(rs.getString("org_id"), rs.getString("org_name"),
                rs.getString("service_type"), rs.getString("governorate"), rs.getString("contact_phone"),
                rs.getString("address"), rs.getString("cost"), rs.getObject("verified_date", LocalDate.class),
                rs.getString("verification_method"),
                languages == null ? List.of() : List.of((String[]) languages.getArray()));
    }
}
