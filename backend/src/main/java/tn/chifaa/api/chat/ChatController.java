package tn.chifaa.api.chat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.chifaa.api.config.ChifaaProperties;
import tn.chifaa.api.content.OrganisationController.HelpResource;
import tn.chifaa.api.error.ApiException;
import tn.chifaa.api.security.CurrentUser;

/** M5 : conversations, messages, avis sur les réponses. */
@Tag(name = "M5 - Compagnon conversationnel")
@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

    private final JdbcClient db;
    private final ChatService chat;
    private final ChifaaProperties properties;

    public ChatController(JdbcClient db, ChatService chat, ChifaaProperties properties) {
        this.db = db;
        this.chat = chat;
        this.properties = properties;
    }

    public record Session(UUID sessionId, String channel, OffsetDateTime startedAt, OffsetDateTime endedAt) {
    }

    @Operation(summary = "Commence une conversation")
    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public Session start() {
        return db.sql("""
                        INSERT INTO chat_sessions (session_id, user_pid, channel, started_at)
                        VALUES (:id, :pid, 'App', now())
                        RETURNING session_id, channel, started_at, ended_at""")
                .param("id", UUID.randomUUID())
                .param("pid", CurrentUser.userPid())
                .query(Session.class).single();
    }

    @Operation(summary = "Mes conversations, de la plus récente à la plus ancienne")
    @GetMapping("/sessions")
    public List<Session> sessions() {
        return db.sql("""
                        SELECT session_id, channel, started_at, ended_at FROM chat_sessions
                        WHERE user_pid = :pid ORDER BY started_at DESC""")
                .param("pid", CurrentUser.userPid())
                .query(Session.class).list();
    }

    @Operation(summary = "Termine une conversation")
    @PostMapping("/sessions/{sessionId}/end")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void end(@PathVariable UUID sessionId) {
        int rows = db.sql("""
                        UPDATE chat_sessions SET ended_at = now()
                        WHERE session_id = :s AND user_pid = :pid AND ended_at IS NULL""")
                .param("s", sessionId).param("pid", CurrentUser.userPid()).update();
        if (rows == 0) {
            throw ApiException.notFound("Conversation ouverte");
        }
    }

    public record Message(UUID messageId, String senderRole, OffsetDateTime messageTimestamp,
                          String messageText, String detectedLanguage, String topicTag,
                          String contentId, boolean distressFlag, Short userFeedback) {
    }

    @Operation(summary = "Messages d'une de mes conversations")
    @GetMapping("/sessions/{sessionId}/messages")
    public List<Message> messages(@PathVariable UUID sessionId) {
        chat.requireOwnSession(CurrentUser.userPid(), sessionId);
        return db.sql("""
                        SELECT message_id, sender_role, message_timestamp, message_text, detected_language,
                               topic_tag, content_id, distress_flag, user_feedback
                        FROM messages WHERE session_id = :s ORDER BY message_timestamp, sender_role DESC""")
                .param("s", sessionId)
                .query(Message.class).list();
    }

    public record NewMessage(@NotBlank @Size(max = 2000) String text) {
    }

    /** helpResources n'est rempli qu'en cas de détresse. medicalNotice est toujours rappelé. */
    public record Answer(ChatService.Reply reply, List<HelpResource> helpResources, String medicalNotice) {
    }

    @Operation(summary = "Envoie un message et reçoit la réponse du compagnon",
            description = "Un message de détresse affiche les ressources d'aide et crée un événement de sécurité.")
    @PostMapping("/sessions/{sessionId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public Answer send(@PathVariable UUID sessionId, @Valid @RequestBody NewMessage message) {
        ChatService.Reply reply = chat.handle(CurrentUser.userPid(), sessionId, message.text());
        List<HelpResource> help = reply.kind() == ChatService.Kind.DISTRESS
                ? tn.chifaa.api.content.OrganisationController.helpResourcesOf(properties) : null;
        return new Answer(reply, help, ChatTexts.medicalLimit(reply.detectedLanguage()));
    }

    public record Feedback(@NotNull @Min(1) @Max(5) Short rating) {
    }

    @Operation(summary = "Note de 1 à 5 sur une réponse du compagnon")
    @PutMapping("/messages/{messageId}/feedback")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void feedback(@PathVariable UUID messageId, @Valid @RequestBody Feedback feedback) {
        int rows = db.sql("""
                        UPDATE messages m SET user_feedback = :rating
                        FROM chat_sessions s
                        WHERE m.message_id = :id AND m.sender_role = 'AI'
                          AND s.session_id = m.session_id AND s.user_pid = :pid""")
                .param("rating", feedback.rating())
                .param("id", messageId)
                .param("pid", CurrentUser.userPid())
                .update();
        if (rows == 0) {
            throw ApiException.notFound("Réponse");
        }
    }
}
