package com.example.projet_chifaa.profile;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;

/**
 * Réponses en cours de modification. Elles survivent à une rotation et au changement
 * de langue, mais ne remplacent le profil qu'après « Enregistrer ».
 */
public class ProfileViewModel extends ViewModel {

    private boolean loaded;
    @Nullable
    private UserProfile saved;
    @Nullable
    AgeBand ageBand;
    @Nullable
    Governorate governorate;
    @Nullable
    PreferredLanguage preferredLanguage;

    /** Part du profil enregistré, ou de champs vides s'il n'a jamais été rempli. */
    void load(@Nullable UserProfile profile) {
        if (loaded) {
            return;
        }
        loaded = true;
        saved = profile;
        if (profile != null) {
            ageBand = profile.ageBand;
            governorate = profile.governorate;
            preferredLanguage = profile.preferredLanguage;
        }
    }

    boolean isComplete() {
        return ageBand != null && governorate != null && preferredLanguage != null;
    }

    boolean hasUnsavedChanges() {
        return ageBand != (saved == null ? null : saved.ageBand)
                || governorate != (saved == null ? null : saved.governorate)
                || preferredLanguage != (saved == null ? null : saved.preferredLanguage);
    }

    /** Renvoie le nouveau profil ; à appeler seulement s'il est complet. */
    UserProfile save() {
        if (!isComplete()) {
            throw new IllegalStateException("Profil incomplet");
        }
        saved = new UserProfile(ageBand, governorate, preferredLanguage);
        return saved;
    }
}
