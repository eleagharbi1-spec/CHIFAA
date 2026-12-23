package tn.chifaa.api.backoffice;

import java.util.List;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.chifaa.api.content.OrganisationController;
import tn.chifaa.api.content.OrganisationController.Organisation;
import tn.chifaa.api.error.ApiException;

/** B4 : gestion de l'annuaire par l'équipe contenu. */
@Tag(name = "B4 - Gestion de l'annuaire")
@RestController
@RequestMapping("/api/v1/staff/organisations")
@PreAuthorize("hasRole('CONTENT_TEAM')")
public class StaffOrganisationController {

    private final JdbcClient db;
    private final OrganisationController directory;

    public StaffOrganisationController(JdbcClient db, OrganisationController directory) {
        this.db = db;
        this.directory = directory;
    }

    @Operation(summary = "Alerte : services non vérifiés depuis plus de 12 mois")
    @GetMapping("/stale")
    public List<Organisation> stale() {
        return db.sql("""
                        SELECT o.org_id, o.org_name, o.service_type, o.governorate, o.contact_phone, o.address,
                               o.cost, o.verified_date, o.verification_method,
                               ARRAY(SELECT l.language FROM organisation_languages l
                                     WHERE l.org_id = o.org_id ORDER BY 1) AS languages
                        FROM stale_organisations o ORDER BY o.verified_date""")
                .query(OrganisationController::map).list();
    }

    public record OrganisationInput(
            @NotBlank @Size(max = 200) String orgName, @NotBlank String serviceType,
            @NotBlank String governorate, @Size(max = 20) String contactPhone, String address,
            String cost, @NotBlank String verificationMethod, @NotNull List<String> languages) {
    }

    @Operation(summary = "Ajoute un service ; vérifié aujourd'hui par la méthode indiquée")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Organisation create(@Valid @RequestBody OrganisationInput in) {
        // Format ORG-### imposé par le catalogue ; le verrou évite deux numéros identiques.
        db.sql("SELECT pg_advisory_xact_lock(hashtext('organisations.org_id'))").query((rs, n) -> 0).list();
        int next = db.sql("""
                        SELECT coalesce(max(CAST(substr(org_id, 5) AS int)), 0) + 1 FROM organisations""")
                .query(Integer.class).single();
        if (next > 999) {
            throw ApiException.badRequest("Plus de numéro ORG-### disponible");
        }
        String id = String.format("ORG-%03d", next);
        db.sql("""
                        INSERT INTO organisations (org_id, org_name, service_type, governorate, contact_phone, address,
                                                   cost, verified_date, verification_method)
                        VALUES (:id, :name, :type, :gov, :phone, :address, :cost, CURRENT_DATE, :method)""")
                .param("id", id).param("name", in.orgName()).param("type", in.serviceType())
                .param("gov", in.governorate()).param("phone", in.contactPhone())
                .param("address", in.address()).param("cost", in.cost())
                .param("method", in.verificationMethod()).update();
        replaceLanguages(id, in.languages());
        return directory.get(id);
    }

    @Operation(summary = "Modifie un service et le marque vérifié aujourd'hui")
    @PutMapping("/{orgId}")
    @Transactional
    public Organisation update(@PathVariable String orgId, @Valid @RequestBody OrganisationInput in) {
        int rows = db.sql("""
                        UPDATE organisations SET org_name = :name, service_type = :type, governorate = :gov,
                               contact_phone = :phone, address = :address, cost = :cost,
                               verified_date = CURRENT_DATE, verification_method = :method
                        WHERE org_id = :id""")
                .param("id", orgId).param("name", in.orgName()).param("type", in.serviceType())
                .param("gov", in.governorate()).param("phone", in.contactPhone())
                .param("address", in.address()).param("cost", in.cost())
                .param("method", in.verificationMethod()).update();
        if (rows == 0) {
            throw ApiException.notFound("Service");
        }
        replaceLanguages(orgId, in.languages());
        return directory.get(orgId);
    }

    public record Verification(@NotBlank String verificationMethod) {
    }

    @Operation(summary = "Confirme qu'un service est toujours valable (date de vérification = aujourd'hui)")
    @PostMapping("/{orgId}/verify")
    public Organisation verify(@PathVariable String orgId, @Valid @RequestBody Verification v) {
        int rows = db.sql("""
                        UPDATE organisations SET verified_date = CURRENT_DATE, verification_method = :method
                        WHERE org_id = :id""")
                .param("method", v.verificationMethod()).param("id", orgId).update();
        if (rows == 0) {
            throw ApiException.notFound("Service");
        }
        return directory.get(orgId);
    }

    private void replaceLanguages(String orgId, List<String> languages) {
        db.sql("DELETE FROM organisation_languages WHERE org_id = :id").param("id", orgId).update();
        for (String language : languages.stream().distinct().toList()) {
            db.sql("INSERT INTO organisation_languages (org_id, language) VALUES (:id, :lang)")
                    .param("id", orgId).param("lang", language).update();
        }
    }
}
