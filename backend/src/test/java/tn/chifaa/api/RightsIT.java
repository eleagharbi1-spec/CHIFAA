package tn.chifaa.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Droits selon le rôle (cahier des charges, section 2) : chaque rôle ne voit que ce dont il a besoin. */
class RightsIT extends IntegrationTest {

    @Test
    void noTokenNoPersonalData() throws Exception {
        getAs(null, "/api/v1/me/profile").andExpect(status().isUnauthorized());
        getAs(null, "/api/v1/staff/safety-events").andExpect(status().isUnauthorized());
        getAs("jeton.invalide.xyz", "/api/v1/me/profile").andExpect(status().isUnauthorized());
        // Contenus publics : fiches validées et annuaire.
        getAs(null, "/api/v1/kb").andExpect(status().isOk());
        getAs(null, "/api/v1/organisations").andExpect(status().isOk());
    }

    @Test
    void usersCannotReachTheBackOffice() throws Exception {
        String user = registerUser(true);
        getAs(user, "/api/v1/staff/kb").andExpect(status().isForbidden());
        getAs(user, "/api/v1/staff/safety-events").andExpect(status().isForbidden());
        getAs(user, "/api/v1/staff/data-requests").andExpect(status().isForbidden());
    }

    @Test
    void staffCannotUseTheUserSpace() throws Exception {
        getAs(staffToken("donnees"), "/api/v1/me/profile").andExpect(status().isForbidden());
    }

    @Test
    void eachStaffRoleSeesOnlyItsModule() throws Exception {
        String content = staffToken("contenu");
        String safety = staffToken("securite");
        String steward = staffToken("donnees");
        String admin = staffToken("admin");

        getAs(content, "/api/v1/staff/safety-events").andExpect(status().isForbidden());
        getAs(content, "/api/v1/staff/data-requests").andExpect(status().isForbidden());
        getAs(safety, "/api/v1/staff/kb").andExpect(status().isForbidden());
        getAs(safety, "/api/v1/staff/organisations/stale").andExpect(status().isForbidden());
        getAs(steward, "/api/v1/staff/safety-events").andExpect(status().isForbidden());
        getAs(admin, "/api/v1/staff/safety-events").andExpect(status().isForbidden());

        getAs(safety, "/api/v1/staff/safety-events").andExpect(status().isOk());
        getAs(steward, "/api/v1/staff/data-requests").andExpect(status().isOk());
        getAs(steward, "/api/v1/staff/dashboard").andExpect(status().isOk());
        getAs(admin, "/api/v1/staff/accounts").andExpect(status().isOk())
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void onlyAClinicalReviewerApprovesAndVersionsReplaceEachOther() throws Exception {
        String content = staffToken("contenu");
        String clinician = staffToken("clinicienne");
        String draft = """
                {"title":"Fiche fictive de test","topic":"Emotions","language":"French",
                 "contentText":"[Contenu fictif – non validé] Texte de test.","sourceType":"Guideline",
                 "sourceReference":"Référence fictive","evidenceLevel":"Low"}""";
        String id = JsonPath.read(json(postAs(content, "/api/v1/staff/kb", draft)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.approvalStatus", is("Draft")))), "$.contentId");

        // Un brouillon n'est pas visible.
        getAs(null, "/api/v1/kb/" + id).andExpect(status().isNotFound());

        String approve = "{\"decision\":\"APPROVE\",\"expiryDate\":\"2099-01-01\"}";
        postAs(content, "/api/v1/staff/kb/" + id + "/review", approve).andExpect(status().isForbidden());
        postAs(clinician, "/api/v1/staff/kb/" + id + "/review", approve).andExpect(status().isOk())
                .andExpect(jsonPath("$.clinicalReviewer", is("CR-01")))
                .andExpect(jsonPath("$.reviewDate").exists());
        getAs(null, "/api/v1/kb/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.isFictional", is(true)));

        // Une fiche approuvée ne se modifie plus : on crée une nouvelle version.
        putAs(content, "/api/v1/staff/kb/" + id, draft.replace("Texte de test", "Changé"))
                .andExpect(status().isBadRequest());
        String v2 = JsonPath.read(json(postAs(content, "/api/v1/staff/kb/" + id + "/versions", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentVersion", is("v1.1")))), "$.contentId");
        postAs(clinician, "/api/v1/staff/kb/" + v2 + "/review", approve).andExpect(status().isOk());

        getAs(null, "/api/v1/kb/" + id).andExpect(status().isNotFound());
        getAs(null, "/api/v1/kb/" + v2).andExpect(status().isOk());
    }

    @Test
    void onlyVisibleSheetsReachTheApp() throws Exception {
        getAs(null, "/api/v1/kb").andExpect(status().isOk())
                .andExpect(jsonPath("$[*].contentId", hasItem("KB-9001")))
                .andExpect(jsonPath("$[*].contentId", not(hasItem("KB-9002"))))
                .andExpect(jsonPath("$[*].contentId", not(hasItem("KB-9003"))));
        getAs(null, "/api/v1/kb?q=FATIGUE").andExpect(jsonPath("$[0].contentId", is("KB-9001")));
    }

    @Test
    void directoryManagementAndStaleAlert() throws Exception {
        String content = staffToken("contenu");
        getAs(content, "/api/v1/staff/organisations/stale").andExpect(status().isOk())
                .andExpect(jsonPath("$[*].orgId", hasItem("ORG-902")))
                .andExpect(jsonPath("$[*].orgId", not(hasItem("ORG-901"))));
        String created = JsonPath.read(json(postAs(content, "/api/v1/staff/organisations", """
                {"orgName":"Service fictif créé","serviceType":"Transport","governorate":"TN-51",
                 "contactPhone":"+21600000009","cost":"Free","verificationMethod":"Phone call",
                 "languages":["French","MSA"]}""").andExpect(status().isCreated())), "$.orgId");
        getAs(null, "/api/v1/organisations?governorate=TN-51&serviceType=Transport")
                .andExpect(jsonPath("$[*].orgId", hasItem(created)));
    }

    @Test
    void aDeactivatedAccountLosesAccessImmediately() throws Exception {
        String token = staffToken("a-desactiver");
        getAs(token, "/api/v1/staff/safety-events").andExpect(status().isOk());
        putAs(staffToken("admin"), "/api/v1/staff/accounts/SR-08/active", "{\"active\":false}")
                .andExpect(status().isNoContent());
        getAs(token, "/api/v1/staff/safety-events").andExpect(status().isUnauthorized());
    }

    @Test
    void theAccessLogIsAppendOnly() throws Exception {
        org.junit.jupiter.api.Assertions.assertThrows(java.sql.SQLException.class, () -> {
            try (var c = admin()) {
                c.createStatement().execute("SET ROLE chifaa_api");
                c.createStatement().execute("DELETE FROM access_log");
            }
        });
    }
}
