package tn.chifaa.api;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** La documentation OpenAPI est générée et copiée dans target/openapi.json. */
class OpenApiIT extends IntegrationTest {

    @Test
    void openApiDocumentIsServed() throws Exception {
        String spec = json(getAs(null, "/v3/api-docs").andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/v1/chat/sessions/{sessionId}/messages"))));
        Files.writeString(Path.of("target", "openapi.json"), spec, StandardCharsets.UTF_8);
    }
}
