package com.example.projet_chifaa.registration;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;

import com.example.projet_chifaa.health.HealthRecord;
import com.example.projet_chifaa.profile.AgeBand;
import com.example.projet_chifaa.profile.Governorate;
import com.example.projet_chifaa.profile.PreferredLanguage;
import com.example.projet_chifaa.profile.UserProfile;
import com.example.projet_chifaa.session.DemoAccount;

import java.util.EnumMap;
import java.util.Map;

/**
 * État de l'inscription ou de la connexion, partagé entre les étapes.
 *
 * <p>Il survit à une rotation du téléphone, mais reste uniquement en mémoire :
 * il disparaît à la fermeture du parcours.</p>
 */
public class RegistrationViewModel extends ViewModel {

    private final Map<ConsentType, ConsentStatus> consents = new EnumMap<>(ConsentType.class);

    private boolean started;
    /** null tant qu'aucune réponse n'a été donnée. */
    @Nullable
    private Boolean adult;
    private String nickname = "";

    public RegistrationViewModel() {
        // Aucun consentement n'est accordé par défaut.
        for (ConsentType type : ConsentType.values()) {
            consents.put(type, ConsentStatus.PENDING);
        }
    }

    void start() {
        started = true;
    }

    /** Faux si Android a fermé l'application en arrière-plan : les réponses sont perdues. */
    boolean isStarted() {
        return started;
    }

    @Nullable
    public Boolean getAdult() {
        return adult;
    }

    public void setAdult(@Nullable Boolean adult) {
        this.adult = adult;
    }

    public ConsentStatus getConsent(ConsentType type) {
        return consents.get(type);
    }

    /** Enregistre une réponse sans toucher aux autres consentements. */
    public void setConsent(ConsentType type, ConsentStatus status) {
        consents.put(type, status);
    }

    public void setNickname(String nickname) {
        this.nickname = nickname.trim();
    }

    /**
     * Crée le compte fictif de l'inscription.
     *
     * @throws IllegalStateException si une règle du parcours n'est pas respectée
     */
    public DemoAccount createAccount() {
        if (!Boolean.TRUE.equals(adult)) {
            throw new IllegalStateException("Âge non confirmé");
        }
        if (consents.containsValue(ConsentStatus.PENDING)) {
            throw new IllegalStateException("Consentement sans réponse");
        }
        if (consents.get(ConsentType.SERVICE) != ConsentStatus.ACCEPTED) {
            throw new IllegalStateException("Compte impossible sans accord pour le service");
        }
        return new DemoAccount(nickname, consents, new HealthRecord());
    }

    /** Compte fictif utilisé pour la connexion : consentements donnés, profil et santé remplis. */
    public static DemoAccount existingAccount() {
        Map<ConsentType, ConsentStatus> all = new EnumMap<>(ConsentType.class);
        for (ConsentType type : ConsentType.values()) {
            all.put(type, ConsentStatus.ACCEPTED);
        }
        DemoAccount account = new DemoAccount("", all, HealthRecord.demo());
        account.setProfile(new UserProfile(AgeBand.FROM_40_TO_49, Governorate.SOUSSE,
                PreferredLanguage.DARIJA));
        return account;
    }
}
