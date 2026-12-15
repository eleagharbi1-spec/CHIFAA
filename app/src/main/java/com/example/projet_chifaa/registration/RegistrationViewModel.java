package com.example.projet_chifaa.registration;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;

import java.util.EnumMap;
import java.util.Map;

/**
 * État de l'inscription, partagé entre les écrans.
 *
 * <p>Il survit à une rotation du téléphone, mais reste uniquement en mémoire :
 * il disparaît à la fermeture du parcours.</p>
 */
public class RegistrationViewModel extends ViewModel {

    private final SimulatedRegistrationRepository repository =
            new SimulatedRegistrationRepository();
    private final Map<ConsentType, ConsentStatus> consents = new EnumMap<>(ConsentType.class);

    @Nullable
    private RegistrationData data;
    @Nullable
    private RegistrationResult result;

    // Gardés ici plutôt que dans l'état sauvegardé, qu'Android conserve hors de l'application.
    private String password = "";
    private String confirmation = "";

    public RegistrationViewModel() {
        // Aucun consentement n'est accordé par défaut.
        for (ConsentType type : ConsentType.values()) {
            consents.put(type, ConsentStatus.PENDING);
        }
    }

    @Nullable
    public RegistrationData getData() {
        return data;
    }

    public void setData(RegistrationData data) {
        this.data = data;
    }

    public ConsentStatus getConsent(ConsentType type) {
        return consents.get(type);
    }

    /** Enregistre une réponse sans toucher aux autres consentements. */
    public void setConsent(ConsentType type, ConsentStatus status) {
        consents.put(type, status);
    }

    public String getPassword() {
        return password;
    }

    public String getConfirmation() {
        return confirmation;
    }

    public void setPasswords(String password, String confirmation) {
        this.password = password;
        this.confirmation = confirmation;
    }

    @Nullable
    public RegistrationResult getResult() {
        return result;
    }

    /** Lance l'inscription simulée. */
    public RegistrationResult submit() {
        result = repository.register(data, consents);
        if (result.isCreated()) {
            // Le mot de passe n'a plus d'utilité : on l'oublie.
            setPasswords("", "");
        }
        return result;
    }
}
