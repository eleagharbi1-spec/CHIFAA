package com.example.projet_chifaa.session;

import androidx.annotation.Nullable;

/** Compte connecté pendant la démonstration. Tout disparaît à la fermeture de l'application. */
public final class DemoSession {

    /** Code affiché à l'écran à la place d'un vrai SMS. */
    public static final String SMS_CODE = "123456";

    @Nullable
    private static DemoAccount account;

    private DemoSession() {
        // Classe utilitaire : pas d'instance.
    }

    @Nullable
    public static DemoAccount getAccount() {
        return account;
    }

    public static void open(DemoAccount newAccount) {
        account = newAccount;
    }

    public static void close() {
        account = null;
    }
}
