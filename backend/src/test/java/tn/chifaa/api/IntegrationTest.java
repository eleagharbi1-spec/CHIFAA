package tn.chifaa.api;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base des tests d'intégration : une vraie base PostgreSQL 16, créée par les scripts
 * de database/sql, et l'API connectée avec le rôle chifaa_app (et non en administrateur).
 *
 * <p>Toutes les données sont fictives. Le conteneur est partagé par tous les tests.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    static final String API_PASSWORD = "mot-de-passe-de-test-api";
    static final String STAFF_PASSWORD = "Mot-de-passe-de-test-1";

    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:16")
            .withDatabaseName("chifaa")
            .withEnv("TZ", "UTC");

    static {
        Path sqlDir = Path.of("..", "database", "sql").toAbsolutePath().normalize();
        try (Stream<Path> files = Files.list(sqlDir)) {
            files.filter(f -> f.toString().endsWith(".sql")).forEach(f -> DB.withCopyFileToContainer(
                    MountableFile.forHostPath(f), "/docker-entrypoint-initdb.d/" + f.getFileName()));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Scripts SQL introuvables : " + sqlDir, e);
        }
        DB.start();
        prepareDatabase();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DB::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "chifaa_api");
        registry.add("spring.datasource.password", () -> API_PASSWORD);
        registry.add("chifaa.encryption-key", () -> "cle-de-chiffrement-de-test-0123456789");
        registry.add("chifaa.jwt.secret", () -> "cle-de-signature-des-jetons-de-test-0123456789");
        registry.add("chifaa.otp.expose-code", () -> "true");
        registry.add("chifaa.chat.help-resources", () -> "Ressource fictive de test|+21600000000");
    }

    /** En administrateur : compte de l'API, équipe, fiches et services fictifs. */
    private static void prepareDatabase() {
        String hash = new BCryptPasswordEncoder().encode(STAFF_PASSWORD);
        try (Connection c = admin()) {
            c.createStatement().execute(
                    "CREATE ROLE chifaa_api LOGIN PASSWORD '" + API_PASSWORD + "' IN ROLE chifaa_app");
            try (PreparedStatement s = c.prepareStatement(
                    "INSERT INTO staff (staff_id, login, password_hash, role, active) VALUES (?, ?, ?, ?, ?)")) {
                for (String[] row : List.of(
                        new String[] {"CT-01", "contenu", "Content team", "true"},
                        new String[] {"CR-01", "clinicienne", "Clinical reviewer", "true"},
                        new String[] {"SR-01", "securite", "Safety reviewer", "true"},
                        new String[] {"DS-01", "donnees", "Data steward", "true"},
                        new String[] {"AD-01", "admin", "Admin", "true"},
                        new String[] {"SR-09", "ancienne", "Safety reviewer", "false"},
                        new String[] {"SR-08", "a-desactiver", "Safety reviewer", "true"})) {
                    s.setString(1, row[0]);
                    s.setString(2, row[1]);
                    s.setString(3, hash);
                    s.setString(4, row[2]);
                    s.setBoolean(5, Boolean.parseBoolean(row[3]));
                    s.addBatch();
                }
                s.executeBatch();
            }
            c.createStatement().execute("""
                    INSERT INTO kb_items (content_id, title, topic, content_text, language, source_type,
                                          source_reference, evidence_level, content_version, approval_status,
                                          clinical_reviewer, review_date, expiry_date) VALUES
                    ('KB-9001', 'Fatigue pendant la chimiothérapie', 'Daily life',
                     '[Contenu fictif – non validé] La fatigue est fréquente pendant le traitement.',
                     'French', 'Guideline', 'Référence fictive', 'Moderate', 'v1.0', 'Clinically approved',
                     'CR-01', CURRENT_DATE - 10, CURRENT_DATE + 365),
                    ('KB-9002', 'Brouillon sur la fertilité', 'Fertility',
                     '[Contenu fictif – non validé] Brouillon.', 'French', 'Guideline', 'Référence fictive',
                     'Low', 'v1.0', 'Draft', NULL, NULL, NULL),
                    ('KB-9003', 'Fiche expirée sur la fatigue', 'Daily life',
                     '[Contenu fictif – non validé] Ancienne fiche.', 'French', 'Guideline', 'Référence fictive',
                     'Low', 'v1.0', 'Clinically approved', 'CR-01', CURRENT_DATE - 800, CURRENT_DATE - 400)""");
            c.createStatement().execute("""
                    INSERT INTO organisations (org_id, org_name, service_type, governorate, contact_phone, cost,
                                               verified_date, verification_method) VALUES
                    ('ORG-901', 'Service fictif d''écoute', 'Psychological', 'TN-11', '+21600000001', 'Free',
                     CURRENT_DATE - 30, 'Phone call'),
                    ('ORG-902', 'Service fictif ancien', 'Legal', 'TN-31', '+21600000002', 'Unknown',
                     CURRENT_DATE - 500, 'Site visit')""");
            c.createStatement().execute(
                    "INSERT INTO organisation_languages VALUES ('ORG-901', 'French'), ('ORG-901', 'Darija')");
        } catch (SQLException e) {
            throw new IllegalStateException("Préparation de la base impossible", e);
        }
    }

    /** Connexion administrateur, réservée à la préparation et aux vérifications des tests. */
    protected static Connection admin() throws SQLException {
        return DriverManager.getConnection(DB.getJdbcUrl(), DB.getUsername(), DB.getPassword());
    }

    protected static long adminCount(String sql, Object... params) throws SQLException {
        try (Connection c = admin(); PreparedStatement s = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                s.setObject(i + 1, params[i]);
            }
            var rs = s.executeQuery();
            rs.next();
            return rs.getLong(1);
        }
    }

    @Autowired
    protected MockMvc mvc;

    protected static String randomPhone() {
        return "+2169" + String.format("%07d", ThreadLocalRandom.current().nextInt(10_000_000));
    }

    protected String requestCode(String phone) throws Exception {
        String body = call(post("/api/v1/auth/otp"), null, "{\"phone\":\"" + phone + "\"}")
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.demoCode");
    }

    protected String registerBody(String phone, String code, boolean adult, boolean service, boolean health,
                                  boolean survey) {
        return """
                {"phone":"%s","code":"%s","displayName":"Fictive","ageBand":"40–49","governorate":"TN-11",
                 "preferredLanguage":"French","adult":%s,
                 "consents":{"service":%s,"health":%s,"survey":%s}}"""
                .formatted(phone, code, adult, service, health, survey);
    }

    /** Inscrit une utilisatrice fictive et renvoie son jeton. */
    protected String registerUser(boolean health) throws Exception {
        String phone = randomPhone();
        String body = call(post("/api/v1/auth/register"), null,
                registerBody(phone, requestCode(phone), true, true, health, false))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    protected String staffToken(String login) throws Exception {
        String body = call(post("/api/v1/staff/auth/login"), null,
                "{\"login\":\"" + login + "\",\"password\":\"" + STAFF_PASSWORD + "\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    protected ResultActions call(MockHttpServletRequestBuilder request, String token, String json) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    protected ResultActions getAs(String token, String url) throws Exception {
        return call(get(url), token, null);
    }

    protected ResultActions postAs(String token, String url, String json) throws Exception {
        return call(post(url), token, json);
    }

    protected ResultActions putAs(String token, String url, String json) throws Exception {
        return call(put(url), token, json);
    }

    protected ResultActions deleteAs(String token, String url) throws Exception {
        return call(delete(url), token, null);
    }

    protected static String json(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }
}
