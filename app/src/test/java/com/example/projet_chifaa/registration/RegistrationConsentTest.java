package com.example.projet_chifaa.registration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.example.projet_chifaa.session.DemoAccount;

import org.junit.Before;
import org.junit.Test;

/** Vérifie que les consentements sont indépendants et jamais accordés d'office. */
public class RegistrationConsentTest {

    private RegistrationViewModel viewModel;

    @Before
    public void setUp() {
        viewModel = new RegistrationViewModel();
        viewModel.setAdult(true);
    }

    private void answer(ConsentStatus service, ConsentStatus health, ConsentStatus survey) {
        viewModel.setConsent(ConsentType.SERVICE, service);
        viewModel.setConsent(ConsentType.HEALTH_DATA, health);
        viewModel.setConsent(ConsentType.SURVEY, survey);
    }

    @Test
    public void nothingIsAcceptedByDefault() {
        for (ConsentType type : ConsentType.values()) {
            assertEquals(ConsentStatus.PENDING, viewModel.getConsent(type));
        }
    }

    @Test
    public void acceptingOneConsentDoesNotChangeTheOthers() {
        viewModel.setConsent(ConsentType.SERVICE, ConsentStatus.ACCEPTED);
        assertEquals(ConsentStatus.PENDING, viewModel.getConsent(ConsentType.HEALTH_DATA));
        assertEquals(ConsentStatus.PENDING, viewModel.getConsent(ConsentType.SURVEY));
    }

    @Test
    public void unansweredConsentBlocksRegistration() {
        answer(ConsentStatus.ACCEPTED, ConsentStatus.ACCEPTED, ConsentStatus.PENDING);
        assertThrows(IllegalStateException.class, () -> viewModel.createAccount());
    }

    @Test
    public void refusingServiceBlocksRegistration() {
        answer(ConsentStatus.REFUSED, ConsentStatus.ACCEPTED, ConsentStatus.ACCEPTED);
        assertThrows(IllegalStateException.class, () -> viewModel.createAccount());
    }

    @Test
    public void ageMustBeConfirmed() {
        answer(ConsentStatus.ACCEPTED, ConsentStatus.ACCEPTED, ConsentStatus.ACCEPTED);
        viewModel.setAdult(false);
        assertThrows(IllegalStateException.class, () -> viewModel.createAccount());
        viewModel.setAdult(null);
        assertThrows(IllegalStateException.class, () -> viewModel.createAccount());
    }

    @Test
    public void refusingHealthAndSurveyStillCreatesTheAccount() {
        answer(ConsentStatus.ACCEPTED, ConsentStatus.REFUSED, ConsentStatus.REFUSED);
        viewModel.setNickname(" Test ");
        DemoAccount account = viewModel.createAccount();
        assertEquals("Test", account.nickname);
        assertTrue(account.hasConsent(ConsentType.SERVICE));
        assertFalse(account.hasConsent(ConsentType.HEALTH_DATA));
        assertFalse(account.hasConsent(ConsentType.SURVEY));
    }
}
