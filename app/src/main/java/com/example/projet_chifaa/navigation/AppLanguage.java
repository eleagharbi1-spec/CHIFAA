package com.example.projet_chifaa.navigation;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

/** Langue de l'interface : français ou arabe. Android recrée les écrans tout seul. */
public final class AppLanguage {

    public static final String FRENCH = "fr";
    /** Arabe de Tunisie : textes en arabe, chiffres 0-9. */
    public static final String ARABIC = "ar-TN";

    private AppLanguage() {
        // Classe utilitaire : pas d'instance.
    }

    public static boolean isArabic(Context context) {
        return "ar".equals(context.getResources().getConfiguration()
                .getLocales().get(0).getLanguage());
    }

    public static void set(String languageTag) {
        AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(languageTag));
    }

    /** Passe à l'autre langue. */
    public static void toggle(Context context) {
        set(isArabic(context) ? FRENCH : ARABIC);
    }
}
