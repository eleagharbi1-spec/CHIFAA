package com.example.projet_chifaa.session;

import androidx.annotation.Nullable;

import com.example.projet_chifaa.health.HealthRecord;
import com.example.projet_chifaa.profile.UserProfile;
import com.example.projet_chifaa.registration.ConsentStatus;
import com.example.projet_chifaa.registration.ConsentType;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Compte fictif, gardé seulement en mémoire.
 *
 * <p>Le numéro de téléphone n'y figure volontairement pas : la personne est
 * désignée par un identifiant pseudonyme.</p>
 */
public class DemoAccount {

    public final String pseudonym = UUID.randomUUID().toString();
    /** Prénom ou surnom facultatif ; vide s'il n'a pas été donné. */
    public final String nickname;
    public final LocalDate consentDate = LocalDate.now();

    /** Fiches déjà lues, donc disponibles hors ligne. */
    public final Set<String> openedSheets = new HashSet<>();

    private final Map<ConsentType, ConsentStatus> consents;
    private final HealthRecord health;
    @Nullable
    private UserProfile profile;

    public DemoAccount(String nickname, Map<ConsentType, ConsentStatus> consents,
                       HealthRecord health) {
        this.nickname = nickname;
        this.consents = new EnumMap<>(consents);
        this.health = health;
    }

    /** Profil, ou null s'il n'a pas encore été rempli. */
    @Nullable
    public UserProfile getProfile() {
        return profile;
    }

    public void setProfile(UserProfile profile) {
        this.profile = profile;
    }

    /**
     * Données de santé.
     *
     * @throws IllegalStateException sans consentement santé : aucune lecture n'est permise
     */
    public HealthRecord getHealth() {
        if (!hasConsent(ConsentType.HEALTH_DATA)) {
            throw new IllegalStateException("Consentement santé absent");
        }
        return health;
    }

    /** Seul un accord explicite compte. */
    public boolean hasConsent(ConsentType type) {
        return consents.get(type) == ConsentStatus.ACCEPTED;
    }
}
