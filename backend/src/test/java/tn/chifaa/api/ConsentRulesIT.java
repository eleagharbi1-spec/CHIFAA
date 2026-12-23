package tn.chifaa.api;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Règles de consentement (cahier des charges, sections 3 et 5). */
class ConsentRulesIT extends IntegrationTest {

    private static final String PROFILE = """
            {"cancerType":"Breast","carePhase":null,"diagnosisPeriodBand":"1–2 yrs","diagnosisYear":2024,
             "facilityType":"Public hospital","fertilityInfoInterest":true,
             "treatmentTypes":["Surgery","Chemotherapy"]}""";

    @Test
    void healthDataIsClosedWithoutHealthConsent() throws Exception {
        String token = registerUser(false);
        getAs(token, "/api/v1/me/health/profile").andExpect(status().isForbidden());
        getAs(token, "/api/v1/me/health/checkins").andExpect(status().isForbidden());
        putAs(token, "/api/v1/me/health/profile", PROFILE).andExpect(status().isForbidden());
        postAs(token, "/api/v1/me/health/checkins", "{\"checkinDate\":\"2026-01-10\",\"sideEffects\":[]}")
                .andExpect(status().isForbidden());
        // L'export ne contient pas de section santé.
        getAs(token, "/api/v1/me/export").andExpect(status().isOk())
                .andExpect(jsonPath("$.health").doesNotExist());
    }

    @Test
    void givingThenWithdrawingTheHealthConsent() throws Exception {
        String token = registerUser(false);
        postAs(token, "/api/v1/me/consents/health", null).andExpect(status().isNoContent());

        putAs(token, "/api/v1/me/health/profile", PROFILE).andExpect(status().isOk())
                .andExpect(jsonPath("$.treatmentTypes", contains("Chemotherapy", "Surgery")))
                .andExpect(jsonPath("$.carePhase").doesNotExist())
                .andExpect(jsonPath("$.healthConsentVersion", is("v0.1")));
        postAs(token, "/api/v1/me/health/checkins",
                "{\"checkinDate\":\"2026-01-10\",\"sideEffects\":[\"Fatigue\",\"Nausea\"]}")
                .andExpect(status().isCreated());
        getAs(token, "/api/v1/me/health/checkins").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].sideEffects", contains("Fatigue", "Nausea")));

        deleteAs(token, "/api/v1/me/consents/health").andExpect(status().isNoContent());
        getAs(token, "/api/v1/me/health/checkins").andExpect(status().isForbidden());
        getAs(token, "/api/v1/me/consents").andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.purpose == 'Health data')].status", hasItem("Withdrawn")));

        // Un nouvel accord rouvre les données conservées.
        postAs(token, "/api/v1/me/consents/health", null).andExpect(status().isNoContent());
        getAs(token, "/api/v1/me/health/checkins").andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void sideEffectsOutsideTheCatalogueAreRefused() throws Exception {
        String token = registerUser(true);
        postAs(token, "/api/v1/me/health/checkins",
                "{\"checkinDate\":\"2026-01-10\",\"sideEffects\":[\"Inventé\"]}")
                .andExpect(status().isBadRequest());
        getAs(token, "/api/v1/me/health/checkins").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void consentsAreRecordedWithVersionDateAndMethod() throws Exception {
        String token = registerUser(true);
        getAs(token, "/api/v1/me/consents").andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].version", contains("v0.1", "v0.1")))
                .andExpect(jsonPath("$[*].captureMethod", contains("In-app", "In-app")))
                .andExpect(jsonPath("$[0].givenAt").exists());
        postAs(token, "/api/v1/me/consents/unknown", null).andExpect(status().isNotFound());
    }

    @Test
    void profileCanBeChangedWithinTheCatalogue() throws Exception {
        String token = registerUser(false);
        putAs(token, "/api/v1/me/profile",
                "{\"ageBand\":\"50–59\",\"governorate\":\"TN-31\",\"preferredLanguage\":\"Darija\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.governorate", is("TN-31")))
                .andExpect(jsonPath("$.ageBand", is("50–59")));
        // Le tiret du catalogue doit arriver intact (UTF-8) jusqu'au client.
        org.junit.jupiter.api.Assertions.assertTrue(getAs(token, "/api/v1/me/profile").andReturn()
                .getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8).contains("50–59"));
        putAs(token, "/api/v1/me/profile",
                "{\"ageBand\":\"12–17\",\"governorate\":\"TN-31\",\"preferredLanguage\":\"Darija\"}")
                .andExpect(status().isBadRequest());
    }
}
