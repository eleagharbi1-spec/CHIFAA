package com.example.projet_chifaa.registration;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.isNotChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isNotEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.projet_chifaa.AppTest;
import com.example.projet_chifaa.R;
import com.example.projet_chifaa.navigation.AppLanguage;
import com.example.projet_chifaa.session.DemoSession;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Parcourt M1 et la navigation comme une utilisatrice, avec des données fictives. */
@RunWith(AndroidJUnit4.class)
public class RegistrationFlowTest extends AppTest {

    @Test
    public void fullRegistrationOpensTheHomeScreen() {
        tap(R.id.button_create_account);
        answerAge(true);
        for (int step = 2; step <= 4; step++) {
            checkText(R.id.toolbar, "Étape " + step + " sur 6");
            // Rien n'est coché d'avance, et « Continuer » attend une réponse.
            onView(withId(R.id.radio_accept)).check(matches(isNotChecked()));
            onView(withId(R.id.radio_refuse)).check(matches(isNotChecked()));
            onView(withId(R.id.button_consent_continue)).check(matches(isNotEnabled()));
            tap(R.id.radio_accept);
            onView(withId(R.id.button_consent_continue)).check(matches(isEnabled()));
            tap(R.id.button_consent_continue);
        }

        tap(R.id.button_receive_code);
        onView(withText(R.string.error_required)).check(matches(isDisplayed()));
        type(R.id.input_phone, "00000000");
        type(R.id.input_nickname, "Test");
        tap(R.id.button_receive_code);

        type(R.id.input_code, "000000");
        tap(R.id.button_confirm_code);
        onView(withText(R.string.error_code)).check(matches(isDisplayed()));
        type(R.id.input_code, DemoSession.SMS_CODE);
        tap(R.id.button_confirm_code);

        onView(withId(R.id.text_result_title)).check(matches(withText("Bienvenue Test")));
        tap(R.id.button_enter_app);
        onView(withId(R.id.text_greeting)).check(matches(withText("Bonjour Test")));
        onView(withId(R.id.nav_health)).check(matches(isDisplayed()));
    }

    @Test
    public void refusingHealthHidesTheHealthSpace() {
        tap(R.id.button_create_account);
        answerAge(true);
        answerConsent(true);
        answerConsent(false);
        answerConsent(false);
        type(R.id.input_phone, "00000000");
        tap(R.id.button_receive_code);
        type(R.id.input_code, DemoSession.SMS_CODE);
        tap(R.id.button_confirm_code);
        tap(R.id.button_enter_app);
        onView(withId(R.id.nav_library)).check(matches(isDisplayed()));
        onView(withId(R.id.nav_health)).check(matches(not(isDisplayed())));
        onView(withText(R.string.nav_health_description)).check(doesNotExist());
    }

    @Test
    public void minorIsStoppedAndCanReviewTheAnswer() {
        tap(R.id.button_create_account);
        answerAge(false);
        onView(withText(R.string.stop_age_title)).check(matches(isDisplayed()));
        tap(R.id.button_stop_review);
        onView(withId(R.id.radio_age_no)).check(matches(isChecked()));
        tap(R.id.button_age_continue);
        tap(R.id.button_stop_home);
        onView(withId(R.id.button_create_account)).check(matches(isDisplayed()));
    }

    @Test
    public void refusingServiceStopsAndKeepsTheAnswer() {
        tap(R.id.button_create_account);
        answerAge(true);
        answerConsent(false);
        onView(withText(R.string.stop_consent_title)).check(matches(isDisplayed()));
        tap(R.id.button_stop_review);
        onView(withId(R.id.radio_refuse)).check(matches(isChecked()));
        answerConsent(true);
        checkText(R.id.toolbar, "Étape 3 sur 6");
        pressBack();
        onView(withId(R.id.radio_accept)).check(matches(isChecked()));
    }

    @Test
    public void loginThenTabsMenuAndBack() {
        login();
        for (int tab : new int[]{R.id.nav_companion, R.id.nav_directory}) {
            onView(withId(tab)).perform(click());
            onView(withId(R.id.text_coming_soon_title)).check(matches(isDisplayed()));
        }
        pressBack();
        onView(withId(R.id.text_greeting)).check(matches(isDisplayed()));
        onView(withId(R.id.action_profile)).perform(click());
        checkText(R.id.toolbar, "Mon profil");
        pressBack();
        onView(withId(R.id.text_greeting)).check(matches(isDisplayed()));
    }

    @Test
    public void arabicIsDisplayedFromRightToLeftAndKeepsTheTab() {
        login();
        onView(withId(R.id.nav_directory)).perform(click());
        setLanguage(AppLanguage.ARABIC);
        checkText(R.id.toolbar, "الدليل");
        onView(withId(R.id.home_root)).check((view, e) ->
                assertEquals(View.LAYOUT_DIRECTION_RTL, view.getLayoutDirection()));
        pressBack();
        onView(withId(R.id.text_greeting)).check(matches(withText("أهلًا بك")));
    }

    // ---------- Outils ----------

    private void answerAge(boolean adult) {
        tap(adult ? R.id.radio_age_yes : R.id.radio_age_no);
        tap(R.id.button_age_continue);
    }

    private void answerConsent(boolean accepted) {
        tap(accepted ? R.id.radio_accept : R.id.radio_refuse);
        tap(R.id.button_consent_continue);
    }
}
