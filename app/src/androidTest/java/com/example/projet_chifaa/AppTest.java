package com.example.projet_chifaa;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import static org.junit.Assert.fail;

import android.app.Activity;
import android.app.Instrumentation;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;

import androidx.annotation.IdRes;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.example.projet_chifaa.navigation.AppLanguage;
import com.example.projet_chifaa.session.DemoSession;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;

/** Base des tests d'interface : ouvre l'application en français et fournit les outils communs. */
public abstract class AppTest {

    private ActivityScenario<MainActivity> welcome;

    @Before
    public void openApp() {
        DemoSession.close();
        welcome = ActivityScenario.launch(MainActivity.class);
        setLanguage(AppLanguage.FRENCH);
    }

    @After
    public void closeApp() {
        DemoSession.close();
        welcome.close();
    }

    protected void login() {
        tap(R.id.button_login);
        checkText(R.id.toolbar, "Étape 1 sur 2");
        type(R.id.input_phone, "00000000");
        tap(R.id.button_receive_code);
        type(R.id.input_code, DemoSession.SMS_CODE);
        tap(R.id.button_confirm_code);
        onView(withId(R.id.text_greeting)).check(matches(isDisplayed()));
    }

    /** Change la langue et attend que l'écran soit vraiment recréé. */
    protected void setLanguage(String tag) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> AppLanguage.set(tag));
        waitForLanguage(tag.equals(AppLanguage.ARABIC));
    }

    protected void waitForLanguage(boolean arabic) {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        long deadline = SystemClock.uptimeMillis() + 10_000;
        boolean[] ready = new boolean[1];
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync();
            instrumentation.runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    ready[0] = AppLanguage.isArabic(activity) == arabic;
                }
            });
            if (ready[0]) {
                return;
            }
            SystemClock.sleep(50);
        }
        fail("La langue n'a pas changé à temps");
    }

    protected void checkText(@IdRes int parent, String text) {
        onView(withId(parent)).check(matches(hasDescendant(withText(text))));
    }

    protected void type(@IdRes int id, String value) {
        onView(withId(id)).perform(reveal(), replaceText(value));
    }

    protected void tap(@IdRes int id) {
        onView(withId(id)).perform(reveal(), click());
    }

    /** Fait défiler jusqu'à la vue (scrollTo() d'Espresso ignore NestedScrollView). */
    protected static ViewAction reveal() {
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
