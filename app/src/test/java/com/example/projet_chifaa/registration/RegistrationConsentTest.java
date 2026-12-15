package com.example.projet_chifaa.registration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;

/** Vérifie que les consentements sont indépendants et jamais accordés d'office. */
public class RegistrationConsentTest {

    private RegistrationViewModel viewModel;

    @Before
    public void setUp() {
        viewModel = new RegistrationViewModel();
        viewModel.setData(new RegistrationData("Test", "Fictive", "test@exemple.com",
                "0000000000", LocalDate.of(1990, 1, 1)));
        viewModel.setPasswords("Exemple-2026", "Exemple-2026");
    }

    private void answer(ConsentStatus personal, ConsentStatus health, ConsentStatus notifications) {
        viewModel.setConsent(ConsentType.PERSONAL_DATA, personal);
        viewModel.setConsent(ConsentType.HEALTH_DATA, health);
        viewModel.setConsent(ConsentType.NOTIFICATIONS, notifications);
    }

    @Test
    public void nothingIsAcceptedByDefault() {
        for (ConsentType type : ConsentType.values()) {
            assertEquals(ConsentStatus.PENDING, viewModel.getConsent(type));
        }
    }

    @Test
    public void acceptingOneConsentDoesNotChangeTheOthers() {
        viewModel.setConsent(ConsentType.PERSONAL_DATA, ConsentStatus.ACCEPTED);
        assertEquals(ConsentStatus.PENDING, viewModel.getConsent(ConsentType.HEALTH_DATA));
        assertEquals(ConsentStatus.PENDING, viewModel.getConsent(ConsentType.NOTIFICATIONS));
    }

    @Test
    public void unansweredConsentBlocksRegistration() {
        answer(ConsentStatus.ACCEPTED, ConsentStatus.ACCEPTED, ConsentStatus.PENDING);
        assertThrows(IllegalStateException.class, () -> viewModel.submit());
    }

    @Test
    public void refusingHealthAndNotificationsStillCreatesDemoAccount() {
        answer(ConsentStatus.ACCEPTED, ConsentStatus.REFUSED, ConsentStatus.REFUSED);
        RegistrationResult result = viewModel.submit();
        assertTrue(result.isCreated());
        assertTrue(result.demoId.startsWith("DEMO-"));
        // Le mot de passe est oublié une fois l'inscription terminée.
        assertEquals("", viewModel.getPassword());
    }

    @Test
    public void refusingPersonalDataCreatesNothing() {
        answer(ConsentStatus.REFUSED, ConsentStatus.ACCEPTED, ConsentStatus.ACCEPTED);
        assertFalse(viewModel.submit().isCreated());
    }
}
