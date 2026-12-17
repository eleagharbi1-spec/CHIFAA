package com.example.projet_chifaa.registration;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.session.DemoSession;

import java.util.regex.Pattern;

/**
 * Règles de validation de l'inscription et de la connexion.
 *
 * <p>Chaque méthode renvoie l'identifiant du message d'erreur à afficher, ou {@link #OK}.
 * La classe ne dépend d'aucun écran : elle se teste sans téléphone.</p>
 */
public final class RegistrationValidator {

    /** Valeur renvoyée quand le champ est valide. */
    public static final int OK = 0;

    // Lettres de tous les alphabets (français, arabe...), espaces, tirets et apostrophes.
    private static final Pattern NAME = Pattern.compile("\\p{L}[\\p{L}\\p{M} '’-]*");

    // Format international : un « + » facultatif puis 8 à 15 chiffres.
    private static final Pattern PHONE = Pattern.compile("\\+?[0-9]{8,15}");

    private RegistrationValidator() {
        // Classe utilitaire : pas d'instance.
    }

    /** Le surnom est facultatif : un champ vide est accepté. */
    @StringRes
    public static int validateNickname(String value) {
        String name = value.trim();
        return name.isEmpty() || NAME.matcher(name).matches() ? OK : R.string.error_name;
    }

    @StringRes
    public static int validatePhone(String value) {
        String phone = normalizeNumber(value);
        if (phone.isEmpty()) {
            return R.string.error_required;
        }
        return PHONE.matcher(phone).matches() ? OK : R.string.error_phone;
    }

    @StringRes
    public static int validateCode(String value) {
        String code = normalizeNumber(value);
        if (code.isEmpty()) {
            return R.string.error_required;
        }
        return code.equals(DemoSession.SMS_CODE) ? OK : R.string.error_code;
    }

    /**
     * Retire les séparateurs usuels (« 06 12-34 » devient « 061234 ») et convertit
     * les chiffres arabes orientaux (« ٠١٢ » devient « 012 »).
     */
    static String normalizeNumber(String value) {
        StringBuilder number = new StringBuilder();
        for (char c : value.replaceAll("[\\s.()-]", "").toCharArray()) {
            if (Character.isDigit(c)) {
                number.append(Character.digit(c, 10));
            } else {
                number.append(c);
            }
        }
        return number.toString();
    }
}
