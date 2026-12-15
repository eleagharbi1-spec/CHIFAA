package com.example.projet_chifaa.registration;

import static org.junit.Assert.assertEquals;

import com.example.projet_chifaa.R;

import org.junit.Test;

import java.time.LocalDate;

/** Vérifie les règles du formulaire, avec des données fictives. */
public class RegistrationValidatorTest {

    private static final int OK = RegistrationValidator.OK;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    @Test
    public void emptyFieldsAreRequired() {
        assertEquals(R.string.error_required, RegistrationValidator.validateName("   "));
        assertEquals(R.string.error_required, RegistrationValidator.validateEmail(""));
        assertEquals(R.string.error_required, RegistrationValidator.validatePhone(" "));
        assertEquals(R.string.error_required, RegistrationValidator.validateBirthDate("", TODAY));
        assertEquals(R.string.error_required, RegistrationValidator.validatePassword(""));
        assertEquals(R.string.error_required, RegistrationValidator.validateConfirmation("x", ""));
    }

    @Test
    public void namesAcceptAccentsArabicAndCompoundNames() {
        assertEquals(OK, RegistrationValidator.validateName("Anne-Zoé"));
        assertEquals(OK, RegistrationValidator.validateName("D'Exemple"));
        assertEquals(OK, RegistrationValidator.validateName("شفاء"));
        assertEquals(R.string.error_name, RegistrationValidator.validateName("Test123"));
    }

    @Test
    public void emailFormatIsChecked() {
        assertEquals(OK, RegistrationValidator.validateEmail(" prenom.nom+test@mail.exemple.com "));
        String[] invalid = {"nom", "nom@", "@exemple.com", "nom@exemple", "nom@@exemple.com",
                "a..b@exemple.com", "nom @exemple.com", "nom@exemple..com"};
        for (String email : invalid) {
            assertEquals(email, R.string.error_email, RegistrationValidator.validateEmail(email));
        }
    }

    @Test
    public void phoneAcceptsSeparatorsAndInternationalPrefix() {
        assertEquals(OK, RegistrationValidator.validatePhone("+216 00 000 000"));
        assertEquals(OK, RegistrationValidator.validatePhone("01.00-00 00(00)"));
        assertEquals(R.string.error_phone, RegistrationValidator.validatePhone("1234567"));
        assertEquals(R.string.error_phone, RegistrationValidator.validatePhone("0100abcd00"));
    }

    @Test
    public void phoneAcceptsArabicDigits() {
        // Certains claviers arabes saisissent ٠١٢٣ au lieu de 0123.
        assertEquals(OK, RegistrationValidator.validatePhone("٠١٢٣٤٥٦٧"));
        assertEquals("01234567", RegistrationValidator.normalizePhone("٠١٢٣ ٤٥٦٧"));
    }

    @Test
    public void veryLongEmailIsRejectedWithoutCrashing() {
        StringBuilder email = new StringBuilder("a");
        for (int i = 0; i < 20000; i++) {
            email.append(".a");
        }
        assertEquals(R.string.error_email,
                RegistrationValidator.validateEmail(email + "@exemple.com"));
    }

    @Test
    public void ageLimitIsExactlyEighteen() {
        // 18 ans aujourd'hui : accepté. 18 ans demain : refusé.
        assertEquals(OK, RegistrationValidator.validateBirthDate("15/12/2008", TODAY));
        assertEquals(R.string.error_underage,
                RegistrationValidator.validateBirthDate("16/12/2008", TODAY));
    }

    @Test
    public void impossibleBirthDatesAreRejected() {
        for (String date : new String[]{"31/02/1990", "16/12/2026", "01/01/1800", "1990-01-01"}) {
            assertEquals(date, R.string.error_birth_date,
                    RegistrationValidator.validateBirthDate(date, TODAY));
        }
    }

    @Test
    public void passwordNeedsLengthAndVariety() {
        assertEquals(OK, RegistrationValidator.validatePassword("Exemple-2026"));
        String[] weak = {"Court-2026", "exemple-2026", "EXEMPLE-2026", "Exemple-abcd",
                "Exemple12026"};
        for (String password : weak) {
            assertEquals(password, R.string.error_password,
                    RegistrationValidator.validatePassword(password));
        }
    }

    @Test
    public void confirmationMustMatch() {
        assertEquals(OK, RegistrationValidator.validateConfirmation("Exemple-2026", "Exemple-2026"));
        assertEquals(R.string.error_confirmation,
                RegistrationValidator.validateConfirmation("Exemple-2026", "exemple-2026"));
    }
}
