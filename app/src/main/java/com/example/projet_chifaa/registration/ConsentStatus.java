package com.example.projet_chifaa.registration;

/**
 * État d'un consentement.
 *
 * <p>PENDING est l'état de départ : l'absence de réponse n'est jamais un accord.</p>
 */
public enum ConsentStatus {
    /** L'utilisatrice n'a pas encore répondu. */
    PENDING,
    ACCEPTED,
    REFUSED
}
