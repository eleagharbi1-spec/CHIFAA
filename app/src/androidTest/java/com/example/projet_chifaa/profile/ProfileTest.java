package com.example.projet_chifaa.profile;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.annotation.StringRes;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.projet_chifaa.AppTest;
import com.example.projet_chifaa.R;
import com.example.projet_chifaa.health.HealthRecord;
import com.example.projet_chifaa.registration.ConsentStatus;
import com.example.projet_chifaa.registration.ConsentType;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.EnumMap;

/** M2 : remplir, modifier et quitter le profil. */
@RunWith(AndroidJUnit4.class)
public class ProfileTest extends AppTest {

    @Test
    public void savedChangesAreShownAgain() {
        login();
        tap(R.id.action_profile);
        onView(withText(R.string.age_band_40_49)).check(matches(isChecked()));
        choose(R.string.age_band_50_59);
        chooseGovernorate("Ariana");
        choose(R.string.preferred_mixed);
        tap(R.id.button_save_profile);
        onView(withText(R.string.profile_saved)).check(matches(isDisplayed()));

        pressBack();
        onView(withId(R.id.text_greeting)).check(matches(isDisplayed()));
        tap(R.id.action_profile);
        onView(withText(R.string.age_band_50_59)).check(matches(isChecked()));
        onView(withId(R.id.input_governorate)).check(matches(withText("Ariana")));
        onView(withText(R.string.preferred_mixed)).check(matches(isChecked()));
    }

    @Test
    public void newProfileNeedsEveryAnswer() {
        login();
        DemoAccount account = new DemoAccount("",
                new EnumMap<ConsentType, ConsentStatus>(ConsentType.class), new HealthRecord());
        DemoSession.open(account);
        tap(R.id.action_profile);
        tap(R.id.button_save_profile);
        onView(withId(R.id.text_age_error)).check(matches(
                withEffectiveVisibility(Visibility.VISIBLE)));
        onView(withId(R.id.text_language_error)).check(matches(
                withEffectiveVisibility(Visibility.VISIBLE)));
        assertNull(account.getProfile());

        choose(R.string.age_band_60);
        onView(withId(R.id.text_age_error)).check(matches(
                withEffectiveVisibility(Visibility.GONE)));
        chooseGovernorate("Ariana");
        choose(R.string.preferred_darija);
        tap(R.id.button_save_profile);
        assertEquals(Governorate.ARIANA, account.getProfile().governorate);
    }

    @Test
    public void changingLanguageKeepsUnsavedAnswers() {
        login();
        tap(R.id.action_profile);
        choose(R.string.age_band_30_39);
        tap(R.id.button_interface_arabic);
        waitForLanguage(true);
        checkText(R.id.toolbar, "ملفي الشخصي");
        onView(withText("من 30 إلى 39 سنة")).check(matches(isChecked()));
        onView(withId(R.id.input_governorate)).check(matches(withText("سوسة")));
        tap(R.id.button_interface_french);
        waitForLanguage(false);
        onView(withText(R.string.age_band_30_39)).check(matches(isChecked()));
        onView(withId(R.id.input_governorate)).check(matches(withText("Sousse")));
    }

    @Test
    public void leavingWithUnsavedChangesAsksFirst() {
        login();
        tap(R.id.action_profile);
        choose(R.string.age_band_30_39);
        pressBack();
        onView(withText(R.string.action_keep_editing)).perform(click());
        onView(withText(R.string.age_band_30_39)).check(matches(isChecked()));
        pressBack();
        onView(withText(R.string.action_leave_without_saving)).perform(click());
        tap(R.id.action_profile);
        onView(withText(R.string.age_band_40_49)).check(matches(isChecked()));
    }

    private void choose(@StringRes int label) {
        onView(withText(label)).perform(reveal(), click());
    }

    private void chooseGovernorate(String name) {
        tap(R.id.input_governorate);
        onView(withText(name)).inRoot(isPlatformPopup()).perform(click());
    }
}
