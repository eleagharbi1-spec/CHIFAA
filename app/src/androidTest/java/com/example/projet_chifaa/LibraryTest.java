package com.example.projet_chifaa;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasChildCount;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

/** M4 : recherche, lecture d'une fiche et description du projet. */
@RunWith(AndroidJUnit4.class)
public class LibraryTest extends AppTest {

    @Test
    public void searchThenReadASheet() {
        login();
        onView(withId(R.id.nav_library)).perform(click());
        onView(withId(R.id.list_sheets)).check(matches(hasChildCount(7)));
        type(R.id.input_search, "introuvable");
        onView(withText(R.string.library_empty)).check(matches(isDisplayed()));
        tap(R.id.button_clear_filters);
        onView(withId(R.id.list_sheets)).check(matches(hasChildCount(12)));

        type(R.id.input_search, "emotions colere");
        onView(withId(R.id.list_sheets)).check(matches(hasChildCount(1)));
        tap(R.id.text_sheet_title);
        onView(withText(R.string.sheet_fictional_notice)).check(matches(isDisplayed()));
        onView(withId(R.id.text_title))
                .check(matches(withText("Mettre des mots sur ses émotions")));
        pressBack();
        onView(withText(R.string.sheet_offline)).check(matches(isDisplayed()));
    }

    @Test
    public void projectDescriptionOpensWithoutAnAccount() {
        tap(R.id.button_about);
        onView(withText(R.string.about_intro)).check(matches(isDisplayed()));
    }
}
