package com.example.projet_chifaa;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasChildCount;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isNotChecked;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import static org.hamcrest.Matchers.allOf;

import androidx.annotation.StringRes;
import androidx.test.espresso.ViewInteraction;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** M3 : parcours, bilan, historique et fertilité. */
@RunWith(AndroidJUnit4.class)
public class HealthTest extends AppTest {

    @Before
    public void openHealthSpace() {
        login();
        onView(withId(R.id.nav_health)).perform(click());
    }

    @Test
    public void preferNotToSayCancelsTheOtherTreatments() {
        tapText(R.string.journey_title);
        inTreatments(R.string.treatment_surgery).check(matches(isChecked()));
        inTreatments(R.string.prefer_not_to_say).perform(reveal(), click());
        inTreatments(R.string.treatment_surgery).check(matches(isNotChecked()));
        inTreatments(R.string.treatment_chemotherapy).perform(reveal(), click());
        inTreatments(R.string.prefer_not_to_say).check(matches(isNotChecked()));
        tap(R.id.button_save_journey);
        pressBack();
        tapText(R.string.journey_title);
        inTreatments(R.string.treatment_chemotherapy).check(matches(isChecked()));
    }

    @Test
    public void newCheckinAppearsInTheHistory() {
        tapText(R.string.history_title);
        onView(withId(R.id.list_checkins)).check(matches(hasChildCount(5)));
        pressBack();
        tapText(R.string.checkin_title);
        tapText(R.string.effect_pain);
        tap(R.id.button_save_checkin);
        tapText(R.string.history_title);
        onView(withId(R.id.list_checkins)).check(matches(hasChildCount(6)));
        onView(withId(R.id.chart)).check(matches(hasChildCount(6)));
    }

    @Test
    public void fertilitySheetsAppearOnlyOnRequest() {
        tapText(R.string.fertility_title);
        checkSheets(Visibility.GONE);
        tapText(R.string.fertility_yes);
        checkSheets(Visibility.VISIBLE);
        tapText(R.string.fertility_no);
        checkSheets(Visibility.GONE);
        onView(withId(R.id.text_fertility_respected)).check(matches(isDisplayed()));
    }

    private void checkSheets(Visibility visibility) {
        onView(withId(R.id.fertility_sheets))
                .check(matches(withEffectiveVisibility(visibility)));
    }

    private ViewInteraction inTreatments(@StringRes int label) {
        return onView(allOf(withText(label), isDescendantOfA(withId(R.id.group_treatments))));
    }

    private void tapText(@StringRes int text) {
        onView(withText(text)).perform(reveal(), click());
    }
}
