package tn.chifaa.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** M7 et B5 : export, demande de suppression et son traitement. */
class MyDataIT extends IntegrationTest {

    @Test
    void exportContainsMyDataAsAFile() throws Exception {
        String token = registerUser(true);
        getAs(token, "/api/v1/me/export").andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(jsonPath("$.identity.display_name", is("Fictive")))
                .andExpect(jsonPath("$.health").exists());
    }

    @Test
    void deletionKeepsOnlyTheProofs() throws Exception {
        String phone = randomPhone();
        String token = JsonPath.read(json(postAs(null, "/api/v1/auth/register",
                registerBody(phone, requestCode(phone), true, true, true, false))), "$.accessToken");
        postAs(token, "/api/v1/chat/sessions", null).andExpect(status().isCreated());

        String requestId = JsonPath.read(json(postAs(token, "/api/v1/me/deletion-request", null)
                .andExpect(status().isAccepted())), "$.requestId");
        // Un second appui renvoie la même demande.
        postAs(token, "/api/v1/me/deletion-request", null).andExpect(jsonPath("$.requestId", is(requestId)));

        String steward = staffToken("donnees");
        long consentsBefore = adminCount("SELECT count(*) FROM consents");
        postAs(steward, "/api/v1/staff/data-requests/" + requestId + "/execute-deletion", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.closedAt").exists())
                .andExpect(jsonPath("$.handledBy", is("DS-01")))
                .andExpect(jsonPath("$.userPid").doesNotExist());

        // Le compte n'existe plus ; les consentements restent comme preuve, sans lien vers la personne.
        postAs(null, "/api/v1/auth/login", "{\"phone\":\"" + phone + "\",\"code\":\"" + requestCode(phone) + "\"}")
                .andExpect(status().isUnauthorized());
        getAs(token, "/api/v1/me/profile").andExpect(status().isNotFound());
        org.junit.jupiter.api.Assertions.assertEquals(consentsBefore, adminCount("SELECT count(*) FROM consents"));
        org.junit.jupiter.api.Assertions.assertEquals(1, adminCount(
                "SELECT count(*) FROM access_log WHERE action = 'Delete' AND staff_id = 'DS-01'"));

        postAs(steward, "/api/v1/staff/data-requests/" + requestId + "/execute-deletion", null)
                .andExpect(status().isBadRequest());
    }
}
