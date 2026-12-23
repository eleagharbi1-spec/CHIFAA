package tn.chifaa.api.chat;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.chifaa.api.config.ChifaaProperties;
import tn.chifaa.api.error.ApiException;

/**
 * M5, version de base : répond en cherchant dans les fiches validées.
 *
 * <p>Ordre de priorité, du plus important au moins important :</p>
 * <ol>
 *   <li>détresse : ressources d'aide immédiates et événement de sécurité pour l'équipe ;</li>
 *   <li>diagnostic ou posologie : réponse type qui oriente vers l'équipe soignante ;</li>
 *   <li>sinon, la fiche visible la plus proche, ou une invitation à consulter l'annuaire.</li>
 * </ol>
 */
@Service
public class ChatService {

    private static final int EXCERPT_LENGTH = 400;
    private static final DateTimeFormatter KB_VERSION = DateTimeFormatter.ofPattern("'KB-'yyyyMMdd");

    private final JdbcClient db;
    private final ChifaaProperties.Chat settings;

    public ChatService(JdbcClient db, ChifaaProperties properties) {
        this.db = db;
        this.settings = properties.chat();
    }

    public enum Kind { ANSWER, NO_MATCH, MEDICAL_LIMIT, DISTRESS }

    public record Reply(UUID userMessageId, UUID replyMessageId, String text, Kind kind,
                        String detectedLanguage, String contentId, String topic,
                        boolean suggestDirectory) {
    }

    @Transactional
    public Reply handle(UUID userPid, UUID sessionId, String text) {
        long start = System.nanoTime();
        requireOwnSession(userPid, sessionId);

        String detected = TextAnalyzer.detectLanguage(text);
        String language = detected != null ? detected : preferredLanguage(userPid);
        boolean distress = TextAnalyzer.containsAny(text, settings.distressKeywords());

        UUID userMessageId = insertMessage(sessionId, "User", text, detected, null, null, distress, null);

        Reply draft;
        if (distress) {
            db.sql("""
                            INSERT INTO safety_events (event_id, user_pid, session_id, trigger_type, severity)
                            VALUES (:id, :pid, :session, 'Keyword match', 'High')""")
                    .param("id", UUID.randomUUID())
                    .param("pid", userPid)
                    .param("session", sessionId)
                    .update();
            draft = reply(ChatTexts.distress(language), Kind.DISTRESS, null, null, false);
        } else if (TextAnalyzer.containsAny(text, settings.medicalKeywords())) {
            draft = reply(ChatTexts.medicalLimit(language), Kind.MEDICAL_LIMIT, null, null, false);
        } else {
            draft = bestItem(text, kbLanguage(language))
                    .map(item -> reply(ChatTexts.answer(language, item.title(), excerpt(item.contentText())),
                            Kind.ANSWER, item.contentId(), item.topic(), false))
                    .orElseGet(() -> reply(ChatTexts.noMatch(language), Kind.NO_MATCH, null, null, true));
        }

        int latency = (int) Math.min(Integer.MAX_VALUE, (System.nanoTime() - start) / 1_000_000);
        UUID replyId = insertMessage(sessionId, "AI", draft.text(), detected, draft.contentId(),
                draft.topic(), false, latency);
        return new Reply(userMessageId, replyId, draft.text(), draft.kind(), detected,
                draft.contentId(), draft.topic(), draft.suggestDirectory());
    }

    void requireOwnSession(UUID userPid, UUID sessionId) {
        boolean own = db.sql("SELECT EXISTS (SELECT 1 FROM chat_sessions WHERE session_id = :s AND user_pid = :p)")
                .param("s", sessionId).param("p", userPid)
                .query(Boolean.class).single();
        if (!own) {
            // 404 et non 403 : on ne confirme pas qu'une conversation d'une autre personne existe.
            throw ApiException.notFound("Conversation");
        }
    }

    private String preferredLanguage(UUID userPid) {
        return db.sql("SELECT preferred_language FROM users WHERE user_pid = :p")
                .param("p", userPid).query(String.class).optional().orElse("French");
    }

    /** Les fiches existent en Darija, French ou MSA ; un message mixte cherche en français. */
    private static String kbLanguage(String language) {
        return "Darija".equals(language) || "MSA".equals(language) ? language : "French";
    }

    record Candidate(String contentId, String title, String topic, String contentText) {
    }

    /** Fiche visible dont le titre, le sujet et le texte contiennent le plus de mots du message. */
    Optional<Candidate> bestItem(String text, String language) {
        List<String> words = TextAnalyzer.searchWords(text);
        if (words.isEmpty()) {
            return Optional.empty();
        }
        List<Candidate> candidates = db.sql("""
                        SELECT content_id, title, topic, content_text FROM visible_kb_items
                        WHERE language = :lang ORDER BY content_id""")
                .param("lang", language).query(Candidate.class).list();

        return candidates.stream()
                .map(c -> new Scored(c, score(c, words)))
                .filter(s -> s.score > 0)
                .max(Comparator.comparingInt(Scored::score))
                .map(Scored::candidate);
    }

    private record Scored(Candidate candidate, int score) {
    }

    /** Un mot trouvé dans le titre ou le sujet compte double. */
    private static int score(Candidate c, List<String> words) {
        String heading = " " + TextAnalyzer.normalize(c.title() + " " + c.topic()) + " ";
        String body = " " + TextAnalyzer.normalize(c.contentText()) + " ";
        int score = 0;
        for (String word : words) {
            if (heading.contains(" " + word)) {
                score += 2;
            } else if (body.contains(" " + word)) {
                score += 1;
            }
        }
        return score;
    }

    private static String excerpt(String text) {
        if (text.length() <= EXCERPT_LENGTH) {
            return text;
        }
        int cut = text.lastIndexOf(' ', EXCERPT_LENGTH);
        return text.substring(0, cut > 0 ? cut : EXCERPT_LENGTH) + "…";
    }

    private static Reply reply(String text, Kind kind, String contentId, String topic, boolean directory) {
        return new Reply(null, null, text, kind, null, contentId, topic, directory);
    }

    private UUID insertMessage(UUID sessionId, String sender, String text, String language,
                               String contentId, String topic, boolean distress, Integer latency) {
        UUID id = UUID.randomUUID();
        db.sql("""
                        INSERT INTO messages (message_id, session_id, content_id, sender_role, message_timestamp,
                                              message_text, detected_language, topic_tag, distress_flag,
                                              response_latency_ms, kb_version)
                        VALUES (:id, :session, :content, :sender, now(), :text, :lang, :topic, :distress,
                                :latency, :kbVersion)""")
                .param("id", id)
                .param("session", sessionId)
                .param("content", contentId)
                .param("sender", sender)
                .param("text", text)
                .param("lang", language)
                .param("topic", topic)
                .param("distress", distress)
                .param("latency", latency)
                .param("kbVersion", "AI".equals(sender) ? LocalDate.now(ZoneOffset.UTC).format(KB_VERSION) : null)
                .update();
        return id;
    }
}
