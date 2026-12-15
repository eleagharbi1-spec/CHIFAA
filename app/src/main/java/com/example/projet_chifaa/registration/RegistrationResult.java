package com.example.projet_chifaa.registration;

import androidx.annotation.Nullable;

/** Résultat de l'inscription simulée. */
public class RegistrationResult {
    /** Identifiant fictif, ou null si l'inscription n'a pas abouti. */
    @Nullable
    public final String demoId;

    private RegistrationResult(@Nullable String demoId) {
        this.demoId = demoId;
    }

    static RegistrationResult created(String demoId) {
        return new RegistrationResult(demoId);
    }

    static RegistrationResult notCreated() {
        return new RegistrationResult(null);
    }

    public boolean isCreated() {
        return demoId != null;
    }
}
