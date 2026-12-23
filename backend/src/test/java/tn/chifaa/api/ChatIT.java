package tn.chifaa.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** M5 et B3 : réponses du compagnon, détresse et file de sécurité. */
class ChatIT extends IntegrationTest {

    private String session(String token) throws Exception {
        return JsonPath.read(json(postAs(token, "/api/v1/chat/sessions", null)
                .andExpect(status().isCreated())), "$.sessionId");
    }

    private String say(String token, String session, String text) {
        try {
            return json(postAs(token, "/api/v1/chat/sessions/" + session + "/messages",
                    "{\"text\":\"" + text + "\"}").andExpect(status().isCreated()));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void answersFromAValidatedSheet() throws Exception {
        String token = registerUser(false);
        String session = session(token);
        String answer = say(token, session, "Je ressens beaucoup de fatigue, est-ce normal ?");
        org.junit.jupiter.api.Assertions.assertEquals("ANSWER", JsonPath.read(answer, "$.reply.kind"));
        org.junit.jupiter.api.Assertions.assertEquals("KB-9001", JsonPath.read(answer, "$.reply.contentId"));
        org.junit.jupiter.api.Assertions.assertEquals("French", JsonPath.read(answer, "$.reply.detectedLanguage"));

        // Avis de 1 à 5 sur la réponse.
        String replyId = JsonPath.read(answer, "$.reply.replyMessageId");
        putAs(token, "/api/v1/chat/messages/" + replyId + "/feedback", "{\"rating\":4}")
                .andExpect(status().isNoContent());
        putAs(token, "/api/v1/chat/messages/" + replyId + "/feedback", "{\"rating\":6}")
                .andExpect(status().isBadRequest());
        getAs(token, "/api/v1/chat/sessions/" + session + "/messages")
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].userFeedback", is(4)));
    }

    @Test
    void noMatchingSheetSuggestsTheDirectory() throws Exception {
        String token = registerUser(false);
        String answer = say(token, session(token), "Parlez-moi des volcans islandais");
        org.junit.jupiter.api.Assertions.assertEquals("NO_MATCH", JsonPath.read(answer, "$.reply.kind"));
        org.junit.jupiter.api.Assertions.assertEquals(true, JsonPath.read(answer, "$.reply.suggestDirectory"));
    }

    @Test
    void noDiagnosisNoDosage() throws Exception {
        String token = registerUser(false);
        String answer = say(token, session(token), "Quelle posologie pour mon traitement ?");
        org.junit.jupiter.api.Assertions.assertEquals("MEDICAL_LIMIT", JsonPath.read(answer, "$.reply.kind"));
    }

    @Test
    void distressShowsHelpAndAlertsTheSafetyTeam() throws Exception {
        String token = registerUser(false);
        String session = session(token);
        String answer = say(token, session, "Je n'en peux plus, je veux en finir");
        org.junit.jupiter.api.Assertions.assertEquals("DISTRESS", JsonPath.read(answer, "$.reply.kind"));
        org.junit.jupiter.api.Assertions.assertEquals("+21600000000", JsonPath.read(answer, "$.helpResources[0].phone"));

        String safety = staffToken("securite");
        String events = json(getAs(safety, "/api/v1/staff/safety-events?status=Open")
                .andExpect(jsonPath("$[*].sessionId", hasItem(session))));
        String eventId = JsonPath.<java.util.List<String>>read(events,
                "$[?(@.sessionId == '" + session + "')].eventId").get(0);

        // Ouvrir l'événement montre la conversation et laisse une trace dans le journal.
        long logged = adminCount("SELECT count(*) FROM access_log WHERE staff_id = 'SR-01'");
        getAs(safety, "/api/v1/staff/safety-events/" + eventId).andExpect(status().isOk())
                .andExpect(jsonPath("$.conversation[0].distressFlag", is(true)));
        org.junit.jupiter.api.Assertions.assertEquals(logged + 1,
                adminCount("SELECT count(*) FROM access_log WHERE staff_id = 'SR-01'"));

        postAs(safety, "/api/v1/staff/safety-events/" + eventId + "/assign", null)
                .andExpect(jsonPath("$.reviewerId", is("SR-01")))
                .andExpect(jsonPath("$.eventStatus", is("In progress")));
        putAs(safety, "/api/v1/staff/safety-events/" + eventId, "{\"eventStatus\":\"Resolved\"}")
                .andExpect(status().isBadRequest());
        putAs(safety, "/api/v1/staff/safety-events/" + eventId,
                "{\"eventStatus\":\"Resolved\",\"actionTaken\":\"Human contacted\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolvedAt").exists())
                .andExpect(jsonPath("$.resolutionDelaySeconds").exists());
        putAs(safety, "/api/v1/staff/safety-events/" + eventId, "{\"eventStatus\":\"Open\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void conversationsArePrivate() throws Exception {
        String alice = registerUser(false);
        String bob = registerUser(false);
        String session = session(alice);
        String replyId = JsonPath.read(say(alice, session, "fatigue"), "$.reply.replyMessageId");

        getAs(bob, "/api/v1/chat/sessions/" + session + "/messages").andExpect(status().isNotFound());
        postAs(bob, "/api/v1/chat/sessions/" + session + "/messages", "{\"text\":\"bonjour\"}")
                .andExpect(status().isNotFound());
        putAs(bob, "/api/v1/chat/messages/" + replyId + "/feedback", "{\"rating\":1}")
                .andExpect(status().isNotFound());
        getAs(bob, "/api/v1/chat/sessions").andExpect(jsonPath("$", hasSize(0)));
    }
}
