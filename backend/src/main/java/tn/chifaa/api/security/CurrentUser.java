package tn.chifaa.api.security;

import java.util.UUID;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Identité de la personne connectée, lue dans le jeton. */
public final class CurrentUser {

    private CurrentUser() {
    }

    /** user_pid de l'utilisatrice connectée. Elle n'accède jamais aux données d'une autre. */
    public static UUID userPid() {
        return UUID.fromString(subject());
    }

    /** staff_id du membre de l'équipe connecté. */
    public static String staffId() {
        return subject();
    }

    private static String subject() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            throw new IllegalStateException("Aucune personne connectée");
        }
        return auth.getName();
    }
}
