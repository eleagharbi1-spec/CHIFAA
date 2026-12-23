package tn.chifaa.api.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.chifaa.api.config.ChifaaProperties;

/**
 * Code de connexion par SMS SIMULÉ (cahier des charges, M1).
 *
 * <p>Aucun SMS n'est envoyé. Le code est gardé en mémoire, haché, pendant quelques minutes.
 * Il devient invalide après trop d'essais, et un numéro ne peut pas demander plus de
 * {@value #MAX_CODES_PER_WINDOW} codes par heure : sans cette limite, redemander un code
 * remettrait le compteur d'essais à zéro et permettrait de le deviner.</p>
 */
@Service
public class OtpService {

    static final int MAX_CODES_PER_WINDOW = 5;
    static final Duration ISSUE_WINDOW = Duration.ofHours(1);

    private final SecureRandom random = new SecureRandom();
    private final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private final Map<String, List<Instant>> issued = new ConcurrentHashMap<>();
    private final ChifaaProperties.Otp settings;
    private final Clock clock;

    @Autowired
    public OtpService(ChifaaProperties properties) {
        this(properties.otp(), Clock.systemUTC());
    }

    OtpService(ChifaaProperties.Otp settings, Clock clock) {
        this.settings = settings;
        this.clock = clock;
    }

    /**
     * Crée un nouveau code et remplace le précédent.
     *
     * @return le code, ou null si ce numéro a demandé trop de codes dans l'heure
     */
    public String issue(String phone) {
        Instant now = clock.instant();
        Instant windowStart = now.minus(ISSUE_WINDOW);
        issued.values().removeIf(list -> list.stream().allMatch(t -> t.isBefore(windowStart)));

        boolean[] allowed = {false};
        issued.compute(phone, (key, list) -> {
            List<Instant> kept = new ArrayList<>();
            if (list != null) {
                list.stream().filter(t -> !t.isBefore(windowStart)).forEach(kept::add);
            }
            if (kept.size() < MAX_CODES_PER_WINDOW) {
                kept.add(now);
                allowed[0] = true;
            }
            return kept;
        });
        if (!allowed[0]) {
            return null;
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        pending.put(phone, new Pending(digest(code), now.plus(settings.ttl()), 0));
        return code;
    }

    /** Vrai si le code est bon ; il ne sert alors qu'une fois. */
    public boolean verify(String phone, String code) {
        Instant now = clock.instant();
        pending.values().removeIf(p -> p.expiresAt.isBefore(now));

        boolean[] valid = {false};
        pending.computeIfPresent(phone, (key, p) -> {
            if (code != null && MessageDigest.isEqual(p.digest, digest(code))) {
                valid[0] = true;
                return null;
            }
            int attempts = p.attempts + 1;
            return attempts >= settings.maxAttempts() ? null
                    : new Pending(p.digest, p.expiresAt, attempts);
        });
        return valid[0];
    }

    private static byte[] digest(String code) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Pending(byte[] digest, Instant expiresAt, int attempts) {
    }
}
