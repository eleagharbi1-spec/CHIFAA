package tn.chifaa.api.backoffice;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.chifaa.api.error.ApiException;
import tn.chifaa.api.security.CurrentUser;

/**
 * B3 : file de sécurité, réservée aux référents sécurité.
 *
 * <p>La liste ne montre ni le message ni la personne. Ouvrir un événement affiche la
 * conversation qui l'a déclenché, et cet accès est inscrit dans le journal (B6).</p>
 */
@Tag(name = "B3 - File de sécurité")
@RestController
@RequestMapping("/api/v1/staff/safety-events")
@PreAuthorize("hasRole('SAFETY_REVIEWER')")
public class SafetyController {

    /** Transitions permises : on avance dans le suivi, on ne rouvre pas un dossier clos. */
    private static final Map<String, Set<String>> NEXT_STATUS = Map.of(
            "Open", Set.of("In progress", "Resolved", "Closed"),
            "In progress", Set.of("Resolved", "Closed"),
            "Resolved", Set.of("Closed"),
            "Closed", Set.of());

    private static final String SELECT = """
            SELECT event_id, session_id, reviewer_id, org_id, trigger_type, severity, action_taken,
                   event_status, flagged_at, resolved_at, referral_outcome,
                   CAST(extract(epoch FROM resolution_delay) AS bigint) AS resolution_delay_seconds
            FROM safety_queue
            """;

    private final JdbcClient db;
    private final AccessLog accessLog;

    public SafetyController(JdbcClient db, AccessLog accessLog) {
        this.db = db;
        this.accessLog = accessLog;
    }

    public record SafetyEvent(UUID eventId, UUID sessionId, String reviewerId, String orgId,
                              String triggerType, String severity, String actionTaken, String eventStatus,
                              OffsetDateTime flaggedAt, OffsetDateTime resolvedAt, String referralOutcome,
                              Long resolutionDelaySeconds) {
    }

    @Operation(summary = "File triée par gravité puis par ancienneté ; délai de résolution calculé")
    @GetMapping
    public List<SafetyEvent> queue(@RequestParam(required = false) String status) {
        return db.sql(SELECT + " WHERE CAST(:status AS text) IS NULL OR event_status = :status")
                .param("status", status)
                .query(SafetyEvent.class).list();
    }

    public record TriggerMessage(OffsetDateTime messageTimestamp, String senderRole, String messageText,
                                 boolean distressFlag) {
    }

    public record SafetyEventDetail(SafetyEvent event, List<TriggerMessage> conversation) {
    }

    @Operation(summary = "Ouvre un événement avec sa conversation (accès journalisé)")
    @GetMapping("/{eventId}")
    @Transactional
    public SafetyEventDetail get(@PathVariable UUID eventId) {
        SafetyEvent event = find(eventId);
        List<TriggerMessage> conversation = List.of();
        if (event.sessionId() != null) {
            accessLog.record("messages", "session:" + event.sessionId(), "Read", "Safety follow-up");
            conversation = db.sql("""
                            SELECT message_timestamp, sender_role, message_text, distress_flag
                            FROM messages WHERE session_id = :s ORDER BY message_timestamp""")
                    .param("s", event.sessionId())
                    .query(TriggerMessage.class).list();
        }
        return new SafetyEventDetail(event, conversation);
    }

    @Operation(summary = "Prend en charge l'événement (attribution au référent connecté)")
    @PostMapping("/{eventId}/assign")
    public SafetyEvent assign(@PathVariable UUID eventId) {
        SafetyEvent event = find(eventId);
        if ("Closed".equals(event.eventStatus())) {
            throw ApiException.badRequest("Cet événement est clos");
        }
        db.sql("""
                        UPDATE safety_events SET reviewer_id = :staff,
                               event_status = CASE WHEN event_status = 'Open' THEN 'In progress' ELSE event_status END
                        WHERE event_id = :id""")
                .param("staff", CurrentUser.staffId()).param("id", eventId).update();
        return find(eventId);
    }

    public record Update(@NotBlank String eventStatus, String actionTaken, String referralOutcome,
                         @Size(max = 7) String orgId, String severity) {
    }

    @Operation(summary = "Suivi : statut, action menée, orientation",
            description = "Passer à Resolved ou Closed exige une action menée ; la date de résolution est posée par la base.")
    @PutMapping("/{eventId}")
    public SafetyEvent update(@PathVariable UUID eventId, @Valid @RequestBody Update u) {
        SafetyEvent event = find(eventId);
        if (!u.eventStatus().equals(event.eventStatus())
                && !NEXT_STATUS.getOrDefault(event.eventStatus(), Set.of()).contains(u.eventStatus())) {
            throw ApiException.badRequest("Passage de « " + event.eventStatus() + " » à « "
                    + u.eventStatus() + " » non permis");
        }
        String action = u.actionTaken() != null ? u.actionTaken() : event.actionTaken();
        boolean finishing = "Resolved".equals(u.eventStatus()) || "Closed".equals(u.eventStatus());
        if (finishing && action == null) {
            throw ApiException.badRequest("Indiquez l'action menée avant de résoudre l'événement");
        }
        db.sql("""
                        UPDATE safety_events SET event_status = :status, action_taken = :action,
                               referral_outcome = coalesce(:referral, referral_outcome),
                               org_id = coalesce(:org, org_id), severity = coalesce(:severity, severity),
                               reviewer_id = coalesce(reviewer_id, :staff)
                        WHERE event_id = :id""")
                .param("status", u.eventStatus()).param("action", action)
                .param("referral", u.referralOutcome()).param("org", u.orgId())
                .param("severity", u.severity()).param("staff", CurrentUser.staffId())
                .param("id", eventId).update();
        return find(eventId);
    }

    private SafetyEvent find(UUID eventId) {
        return db.sql(SELECT + " WHERE event_id = :id")
                .param("id", eventId)
                .query(SafetyEvent.class).optional()
                .orElseThrow(() -> ApiException.notFound("Événement"));
    }
}
