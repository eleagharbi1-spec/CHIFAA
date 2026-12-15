package com.example.projet_chifaa.registration;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Inscription SIMULÉE : aucun compte n'est créé, rien n'est envoyé ni enregistré.
 *
 * <p>Plus tard, cette classe sera remplacée par un véritable appel au serveur.</p>
 */
public class SimulatedRegistrationRepository {

    /**
     * Simule la création du compte.
     *
     * @throws IllegalStateException si un consentement est resté sans réponse
     */
    public RegistrationResult register(RegistrationData data,
                                       Map<ConsentType, ConsentStatus> consents) {
        if (data == null) {
            throw new IllegalStateException("Formulaire non validé");
        }
        for (ConsentType type : ConsentType.values()) {
            ConsentStatus status = consents.get(type);
            if (status == null || status == ConsentStatus.PENDING) {
                throw new IllegalStateException("Consentement sans réponse : " + type);
            }
        }

        // Un compte contient forcément des données personnelles : sans cet accord,
        // il ne peut pas être créé. Les deux autres refus ne bloquent rien.
        if (consents.get(ConsentType.PERSONAL_DATA) != ConsentStatus.ACCEPTED) {
            return RegistrationResult.notCreated();
        }

        String randomPart = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        return RegistrationResult.created("DEMO-" + randomPart);
    }
}
