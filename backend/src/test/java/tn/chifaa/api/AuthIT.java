package tn.chifaa.api;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** M1 et B1 : inscription, code SMS simulé, connexion de l'équipe. */
class AuthIT extends IntegrationTest {

    @Test
    void registrationThenLoginWithANewCode() throws Exception {
        String phone = randomPhone();
        postAs(null, "/api/v1/auth/register", registerBody(phone, requestCode(phone), true, true, false, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role", is("USER")))
                .andExpect(jsonPath("$.expiresIn", is(3600)));

        postAs(null, "/api/v1/auth/login",
                "{\"phone\":\"" + phone + "\",\"code\":\"" + requestCode(phone) + "\"}")
                .andExpect(status().isOk());
        // Le téléphone n'est stocké que chiffré : son texte n'apparaît nulle part en clair.
        org.junit.jupiter.api.Assertions.assertEquals(0, adminCount(
                "SELECT count(*) FROM identities WHERE strpos(phone_number_enc::text, encode(?::bytea, 'hex')) > 0",
                phone));
    }

    @Test
    void aCodeWorksOnlyOnce() throws Exception {
        String phone = randomPhone();
        String code = requestCode(phone);
        postAs(null, "/api/v1/auth/register", registerBody(phone, code, true, true, false, false))
                .andExpect(status().isCreated());
        postAs(null, "/api/v1/auth/login", "{\"phone\":\"" + phone + "\",\"code\":\"" + code + "\"}")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongCodeAndUnknownPhoneGetTheSameAnswer() throws Exception {
        String phone = randomPhone();
        requestCode(phone);
        postAs(null, "/api/v1/auth/login", "{\"phone\":\"" + phone + "\",\"code\":\"000000\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail", is("Code invalide ou expiré")));
        // Bon code, mais aucun compte pour ce numéro.
        postAs(null, "/api/v1/auth/login",
                "{\"phone\":\"" + phone + "\",\"code\":\"" + requestCode(phone) + "\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail", is("Code invalide ou expiré")));
    }

    @Test
    void underageOrNoServiceConsentCreatesNothing() throws Exception {
        long before = adminCount("SELECT count(*) FROM users");
        String phone = randomPhone();
        postAs(null, "/api/v1/auth/register", registerBody(phone, requestCode(phone), false, true, true, true))
                .andExpect(status().isBadRequest());
        postAs(null, "/api/v1/auth/register", registerBody(phone, requestCode(phone), true, false, true, true))
                .andExpect(status().isBadRequest());
        org.junit.jupiter.api.Assertions.assertEquals(before, adminCount("SELECT count(*) FROM users"));
    }

    @Test
    void valuesOutsideTheCatalogueAreRefused() throws Exception {
        String phone = randomPhone();
        String body = registerBody(phone, requestCode(phone), true, true, false, false)
                .replace("TN-11", "TN-99");
        postAs(null, "/api/v1/auth/register", body).andExpect(status().isBadRequest());
    }

    @Test
    void tooManyCodesForOneNumberAreRefused() throws Exception {
        String phone = randomPhone();
        for (int i = 0; i < 5; i++) {
            requestCode(phone);
        }
        postAs(null, "/api/v1/auth/otp", "{\"phone\":\"" + phone + "\"}")
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void phoneMustUseTheInternationalFormat() throws Exception {
        postAs(null, "/api/v1/auth/otp", "{\"phone\":\"22123456\"}").andExpect(status().isBadRequest());
    }

    @Test
    void staffLogin() throws Exception {
        postAs(null, "/api/v1/staff/auth/login",
                "{\"login\":\"clinicienne\",\"password\":\"" + STAFF_PASSWORD + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role", is("CLINICAL_REVIEWER")));
        postAs(null, "/api/v1/staff/auth/login", "{\"login\":\"clinicienne\",\"password\":\"faux\"}")
                .andExpect(status().isUnauthorized());
        postAs(null, "/api/v1/staff/auth/login", "{\"login\":\"inconnue\",\"password\":\"faux\"}")
                .andExpect(status().isUnauthorized());
        // Compte désactivé : jamais de jeton.
        postAs(null, "/api/v1/staff/auth/login",
                "{\"login\":\"ancienne\",\"password\":\"" + STAFF_PASSWORD + "\"}")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void demoCodeIsHiddenByDefault() throws Exception {
        // Ici expose-code vaut true (tests) ; la valeur par défaut est false dans application.yml.
        mvc.perform(post("/api/v1/auth/otp").contentType("application/json")
                        .content("{\"phone\":\"" + randomPhone() + "\"}"))
                .andExpect(jsonPath("$.demoCode").exists());
        org.junit.jupiter.api.Assertions.assertTrue(
                new String(java.nio.file.Files.readAllBytes(java.nio.file.Path.of(
                        "src/main/resources/application.yml")))
                        .contains("expose-code: ${OTP_EXPOSE_CODE:false}"));
    }
}
