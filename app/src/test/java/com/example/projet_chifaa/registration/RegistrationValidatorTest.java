package com.example.projet_chifaa.registration;

import static org.junit.Assert.assertEquals;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.session.DemoSession;

import org.junit.Test;

/** Vérifie les règles de saisie, avec des données fictives. */
public class RegistrationValidatorTest {

    private static final int OK = RegistrationValidator.OK;

    @Test
    public void nicknameIsOptionalAndAcceptsAccentsAndArabic() {
        assertEquals(OK, RegistrationValidator.validateNickname("  "));
        assertEquals(OK, RegistrationValidator.validateNickname("Anne-Zoé"));
        assertEquals(OK, RegistrationValidator.validateNickname("شفاء"));
        assertEquals(R.string.error_name, RegistrationValidator.validateNickname("Test123"));
    }

    @Test
    public void phoneIsRequiredAndChecked() {
        assertEquals(R.string.error_required, RegistrationValidator.validatePhone(" "));
        assertEquals(OK, RegistrationValidator.validatePhone("+216 00 000 000"));
        assertEquals(OK, RegistrationValidator.validatePhone("01.00-00 00(00)"));
        assertEquals(R.string.error_phone, RegistrationValidator.validatePhone("1234567"));
        assertEquals(R.string.error_phone, RegistrationValidator.validatePhone("0100abcd00"));
    }

    @Test
    public void arabicDigitsAreAccepted() {
        // Certains claviers arabes saisissent ٠١٢٣ au lieu de 0123.
        assertEquals("01234567", RegistrationValidator.normalizeNumber("٠١٢٣ ٤٥٦٧"));
        assertEquals(OK, RegistrationValidator.validateCode("١٢٣٤٥٦"));
    }

    @Test
    public void onlyTheDisplayedCodeIsAccepted() {
        assertEquals(OK, RegistrationValidator.validateCode(DemoSession.SMS_CODE));
        assertEquals(R.string.error_code, RegistrationValidator.validateCode("000000"));
        assertEquals(R.string.error_required, RegistrationValidator.validateCode(""));
    }
}
