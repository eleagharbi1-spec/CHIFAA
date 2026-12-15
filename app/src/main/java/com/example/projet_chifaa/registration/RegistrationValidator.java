package com.example.projet_chifaa.registration;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Règles de validation du formulaire.
 *
 * <p>Chaque méthode renvoie l'identifiant du message d'erreur à afficher, ou {@link #OK}.
 * La classe ne dépend d'aucun écran : elle se teste sans téléphone.</p>
 */
public final class RegistrationValidator {

    /** Valeur renvoyée quand le champ est valide. */
    public static final int OK = 0;

    public static final int MINIMUM_AGE = 18;
    public static final int MINIMUM_PASSWORD_LENGTH = 12;
    /** Au-delà, il s'agit très probablement d'une erreur de saisie. */
    private static final int MAXIMUM_AGE = 120;

    /** Le mode STRICT refuse les dates impossibles, comme le 31/02. */
    public static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT);

    // Lettres de tous les alphabets (français, arabe...), espaces, tirets et apostrophes.
    private static final Pattern NAME = Pattern.compile("\\p{L}[\\p{L}\\p{M} '’-]*");

    private static final Pattern EMAIL = Pattern.compile(
            "[A-Za-z0-9_%+-]+(\\.[A-Za-z0-9_%+-]+)*"
                    + "@([A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,}");

    // Format international : un « + » facultatif puis 8 à 15 chiffres.
    private static final Pattern PHONE = Pattern.compile("\\+?[0-9]{8,15}");

    /** Longueur maximale d'une adresse e-mail selon les normes d'Internet. */
    private static final int MAXIMUM_EMAIL_LENGTH = 254;

    private RegistrationValidator() {
        // Classe utilitaire : pas d'instance.
    }

    @StringRes
    public static int validateName(String value) {
        String name = value.trim();
        if (name.isEmpty()) {
            return R.string.error_required;
        }
        return NAME.matcher(name).matches() ? OK : R.string.error_name;
    }

    @StringRes
    public static int validateEmail(String value) {
        String email = value.trim();
        if (email.isEmpty()) {
            return R.string.error_required;
        }
        // La longueur est testée d'abord : un texte énorme ferait planter l'expression régulière.
        boolean valid = email.length() <= MAXIMUM_EMAIL_LENGTH && EMAIL.matcher(email).matches();
        return valid ? OK : R.string.error_email;
    }

    @StringRes
    public static int validatePhone(String value) {
        String phone = normalizePhone(value);
        if (phone.isEmpty()) {
            return R.string.error_required;
        }
        return PHONE.matcher(phone).matches() ? OK : R.string.error_phone;
    }

    /**
     * Retire les séparateurs usuels (« 06 12-34 » devient « 061234 ») et convertit
     * les chiffres arabes orientaux (« ٠١٢ » devient « 012 »).
     */
    public static String normalizePhone(String value) {
        StringBuilder phone = new StringBuilder();
        for (char c : value.replaceAll("[\\s.()-]", "").toCharArray()) {
            if (Character.isDigit(c)) {
                phone.append(Character.digit(c, 10));
            } else {
                phone.append(c);
            }
        }
        return phone.toString();
    }

    /**
     * Vérifie la date de naissance et l'âge minimum.
     *
     * @param today date du jour, passée en paramètre pour pouvoir tester les cas limites
     */
    @StringRes
    public static int validateBirthDate(String value, LocalDate today) {
        if (value.trim().isEmpty()) {
            return R.string.error_required;
        }
        LocalDate birthDate = parseDate(value);
        if (birthDate == null || birthDate.isAfter(today)) {
            return R.string.error_birth_date;
        }
        int age = Period.between(birthDate, today).getYears();
        if (age > MAXIMUM_AGE) {
            return R.string.error_birth_date;
        }
        return age >= MINIMUM_AGE ? OK : R.string.error_underage;
    }

    /** Convertit un texte JJ/MM/AAAA en date, ou renvoie null s'il est invalide. */
    @Nullable
    public static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value.trim(), DATE_FORMAT);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Exige 12 caractères avec minuscule, majuscule, chiffre et caractère spécial. */
    @StringRes
    public static int validatePassword(String password) {
        if (password.isEmpty()) {
            return R.string.error_required;
        }
        boolean hasLower = false;
        boolean hasUpper = false;
        boolean hasDigit = false;
        boolean hasSpecial = false;
        for (char c : password.toCharArray()) {
            if (Character.isLowerCase(c)) {
                hasLower = true;
            } else if (Character.isUpperCase(c)) {
                hasUpper = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            } else if (!Character.isLetter(c) && !Character.isWhitespace(c)) {
                hasSpecial = true;
            }
        }
        boolean strong = password.length() >= MINIMUM_PASSWORD_LENGTH
                && hasLower && hasUpper && hasDigit && hasSpecial;
        return strong ? OK : R.string.error_password;
    }

    @StringRes
    public static int validateConfirmation(String password, String confirmation) {
        if (confirmation.isEmpty()) {
            return R.string.error_required;
        }
        return confirmation.equals(password) ? OK : R.string.error_confirmation;
    }
}
