package com.example.projet_chifaa.registration;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.pressImeActionButton;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.isNotChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isNotEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import android.graphics.Rect;
import android.view.View;

import androidx.annotation.IdRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.projet_chifaa.MainActivity;
import com.example.projet_chifaa.R;
import com.google.android.material.textfield.TextInputLayout;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Parcourt l'inscription comme une utilisatrice, avec des données fictives. */
@RunWith(AndroidJUnit4.class)
public class RegistrationFlowTest {

    private static final String PASSWORD = "Exemple-2026";

    private ActivityScenario<MainActivity> home;

    @Before
    public void openForm() {
        home = ActivityScenario.launch(MainActivity.class);
        onView(withId(R.id.button_create_account)).perform(click());
    }

    @After
    public void close() {
        home.close();
    }

    // ---------- Formulaire ----------

    @Test
    public void emptyFormShowsAnErrorOnEveryField() {
        tap(R.id.button_continue);
        int[] fields = {R.id.layout_first_name, R.id.layout_last_name, R.id.layout_email,
                R.id.layout_phone, R.id.layout_birth_date, R.id.layout_password,
                R.id.layout_confirmation};
        for (int field : fields) {
            checkError(field, R.string.error_required);
        }
    }

    @Test
    public void invalidValuesKeepTheUserOnTheForm() {
        fillForm("nom@exemple", "123", "01/01/2015", "faible", "autre");
        tap(R.id.button_continue);
        checkError(R.id.layout_first_name, null);
        checkError(R.id.layout_email, R.string.error_email);
        checkError(R.id.layout_phone, R.string.error_phone);
        checkError(R.id.layout_birth_date, R.string.error_underage);
        checkError(R.id.layout_password, R.string.error_password);
        checkError(R.id.layout_confirmation, R.string.error_confirmation);
        checkStep(1);
    }

    @Test
    public void errorsSurviveScreenRecreation() {
        tap(R.id.button_continue);
        recreateCurrentScreen();
        checkError(R.id.layout_first_name, R.string.error_required);
        checkError(R.id.layout_email, R.string.error_required);
        checkError(R.id.layout_password, R.string.error_required);
    }

    @Test
    public void fixingThePasswordAlsoClearsTheConfirmationError() {
        fillForm("test@exemple.com", "0000000000", "15/05/1985", "Exemple-2025", PASSWORD);
        tap(R.id.button_continue);
        checkError(R.id.layout_confirmation, R.string.error_confirmation);
        type(R.id.input_password, PASSWORD);
        checkError(R.id.layout_confirmation, null);
    }

    @Test
    public void nextKeyOnPhoneOpensTheDatePicker() {
        onView(withId(R.id.input_phone)).perform(reveal(), click(), pressImeActionButton());
        onView(withText(R.string.label_birth_date)).inRoot(isDialog())
                .check(matches(isDisplayed()));
    }

    // ---------- Navigation ----------

    @Test
    public void doubleTapOnCreateAccountOpensOnlyOneForm() {
        pressBack();
        home.onActivity(activity -> {
            View button = activity.findViewById(R.id.button_create_account);
            button.performClick();
            button.performClick();
        });
        checkStep(1);
        pressBack();
        onView(withId(R.id.button_create_account)).check(matches(isDisplayed()));
    }

    @Test
    public void backKeepsFormValuesAndAnswers() {
        completeForm();
        answer(R.id.radio_accept);
        checkStep(3);
        pressBack();
        checkStep(2);
        onView(withId(R.id.radio_accept)).check(matches(isChecked()));
        pressBack();
        checkStep(1);
        onView(withId(R.id.input_email)).check(matches(withText("test@exemple.com")));
        onView(withId(R.id.input_password)).check(matches(withText(PASSWORD)));
        // Le formulaire conservé reste valide.
        tap(R.id.button_continue);
        checkStep(2);
    }

    // ---------- Consentements ----------

    @Test
    public void eachConsentStartsUnansweredAndBlocksContinue() {
        completeForm();
        for (int step = 2; step <= 4; step++) {
            checkStep(step);
            onView(withId(R.id.radio_accept)).check(matches(isNotChecked()));
            onView(withId(R.id.radio_refuse)).check(matches(isNotChecked()));
            onView(withId(R.id.button_consent_continue)).check(matches(isNotEnabled()));
            tap(R.id.radio_accept);
            onView(withId(R.id.button_consent_continue)).check(matches(isEnabled()));
            tap(R.id.button_consent_continue);
        }
    }

    /** Les 8 combinaisons possibles : chaque réponse est restituée telle quelle. */
    @Test
    public void everyCombinationIsReportedIndependently() {
        for (int mask = 0; mask < 8; mask++) {
            boolean personal = (mask & 1) != 0;
            boolean health = (mask & 2) != 0;
            boolean notifications = (mask & 4) != 0;

            completeForm();
            answer(personal ? R.id.radio_accept : R.id.radio_refuse);
            answer(health ? R.id.radio_accept : R.id.radio_refuse);
            answer(notifications ? R.id.radio_accept : R.id.radio_refuse);

            checkChoice(R.id.text_choice_personal, R.string.consent_personal_title, personal);
            checkChoice(R.id.text_choice_health, R.string.consent_health_title, health);
            checkChoice(R.id.text_choice_notifications, R.string.consent_notifications_title,
                    notifications);
            onView(withId(R.id.text_result_title)).check(matches(withText(personal
                    ? string(R.string.result_success_title, "Test")
                    : string(R.string.result_refused_title))));

            // Retour à l'accueil : 1 appui après une réussite, 5 après un refus.
            for (int i = 0; i < (personal ? 1 : 5); i++) {
                pressBack();
            }
            onView(withId(R.id.button_create_account)).perform(click());
            onView(withId(R.id.input_email)).check(matches(withText("")));
        }
    }

    @Test
    public void refusedPersonalDataCanBeReviewed() {
        completeForm();
        answer(R.id.radio_refuse);
        answer(R.id.radio_accept);
        answer(R.id.radio_refuse);
        recreateCurrentScreen();
        tap(R.id.button_result_action);

        checkStep(2);
        onView(withId(R.id.radio_refuse)).check(matches(isChecked()));
        answer(R.id.radio_accept);
        // Changer la première réponse ne modifie pas les deux autres.
        onView(withId(R.id.radio_accept)).check(matches(isChecked()));
        tap(R.id.button_consent_continue);
        onView(withId(R.id.radio_refuse)).check(matches(isChecked()));
        tap(R.id.button_consent_continue);
        onView(withId(R.id.text_result_title))
                .check(matches(withText(string(R.string.result_success_title, "Test"))));
        recreateCurrentScreen();
        checkChoice(R.id.text_choice_health, R.string.consent_health_title, true);
    }

    // ---------- Outils ----------

    private void completeForm() {
        fillForm("test@exemple.com", "0000000000", "15/05/1985", PASSWORD, PASSWORD);
        tap(R.id.button_continue);
        checkStep(2);
    }

    private void fillForm(String email, String phone, String birthDate, String password,
                          String confirmation) {
        type(R.id.input_first_name, "Test");
        type(R.id.input_last_name, "Fictive");
        type(R.id.input_email, email);
        type(R.id.input_phone, phone);
        type(R.id.input_birth_date, birthDate);
        type(R.id.input_password, password);
        type(R.id.input_confirmation, confirmation);
    }

    private void type(@IdRes int id, String value) {
        onView(withId(id)).perform(reveal(), replaceText(value));
    }

    private void tap(@IdRes int id) {
        onView(withId(id)).perform(reveal(), click());
    }

    private void answer(@IdRes int choice) {
        tap(choice);
        tap(R.id.button_consent_continue);
    }

    private void checkStep(int step) {
        onView(withText(string(R.string.registration_step, step, 4)))
                .check(matches(isDisplayed()));
    }

    private void checkChoice(@IdRes int id, @StringRes int title, boolean accepted) {
        String answer = string(accepted ? R.string.consent_accepted : R.string.consent_refused);
        onView(withId(id)).check(matches(
                withText(string(R.string.result_choice, string(title), answer))));
    }

    private void checkError(@IdRes int layout, @Nullable @StringRes Integer error) {
        onView(withId(layout)).check(matches(withError(error == null ? null : string(error))));
    }

    private String string(@StringRes int id, Object... args) {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getString(id, args);
    }

    /** Recrée l'écran affiché, comme lors d'une rotation. */
    private void recreateCurrentScreen() {
        onView(ViewMatchers.isRoot()).check((view, e) -> {
            View root = view.findViewById(R.id.registration_root);
            ((RegistrationActivity) root.getContext()).recreate();
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    private static Matcher<View> withError(@Nullable String expected) {
        return new BoundedMatcher<View, TextInputLayout>(TextInputLayout.class) {
            @Override
            protected boolean matchesSafely(TextInputLayout layout) {
                CharSequence error = layout.getError();
                return expected == null ? error == null
                        : error != null && expected.contentEquals(error);
            }

            @Override
            public void describeTo(Description description) {
                description.appendText("erreur affichée : " + expected);
            }
        };
    }

    /** Fait défiler jusqu'à la vue (scrollTo() d'Espresso ignore NestedScrollView). */
    private static ViewAction reveal() {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return ViewMatchers.withEffectiveVisibility(ViewMatchers.Visibility.VISIBLE);
            }

            @Override
            public String getDescription() {
                return "faire défiler jusqu'à la vue";
            }

            @Override
            public void perform(UiController controller, View view) {
                view.requestRectangleOnScreen(
                        new Rect(0, 0, view.getWidth(), view.getHeight()), true);
                controller.loopMainThreadUntilIdle();
            }
        };
    }
}
