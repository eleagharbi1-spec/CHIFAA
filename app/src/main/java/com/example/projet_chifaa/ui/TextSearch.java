package com.example.projet_chifaa.ui;

import java.text.Normalizer;
import java.util.Locale;

/** Recherche par mots-clés, sans tenir compte des accents ni des voyelles arabes. */
public final class TextSearch {

    private TextSearch() {
        // Classe utilitaire : pas d'instance.
    }

    /** Vrai si le texte contient tous les mots cherchés, ou si la recherche est vide. */
    public static boolean matches(String query, String text) {
        String normalizedText = normalize(text);
        for (String word : normalize(query).trim().split("\\s+")) {
            if (!normalizedText.contains(word)) {
                return false;
            }
        }
        return true;
    }

    private static String normalize(String value) {
        // NFD sépare la lettre de son accent (« é » devient « e » + accent, « أ » devient
        // « ا » + hamza) ; il suffit ensuite de retirer les signes.
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('ة', 'ه')
                .replace('ى', 'ي')
                .replace('’', '\'')
                .toLowerCase(Locale.ROOT);
    }
}
