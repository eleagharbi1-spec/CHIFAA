package com.example.projet_chifaa.registration;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.home.HomeActivity;
import com.example.projet_chifaa.navigation.ScreenInsets;
import com.example.projet_chifaa.session.DemoSession;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/**
 * Conteneur de M1. Cette activité gère seulement la navigation ; chaque étape est un fragment.
 *
 * <p>Inscription : âge, trois consentements, téléphone, code, résultat.
 * Connexion : téléphone, code.</p>
 */
public class RegistrationActivity extends AppCompatActivity {

    private static final String EXTRA_LOGIN = "login";

    /** Âge, consentements, téléphone, code. */
    private static final int REGISTRATION_STEPS = 1 + ConsentType.values().length + 2;
    private static final int LOGIN_STEPS = 2;

    private MaterialToolbar toolbar;
    private LinearProgressIndicator progress;
    private RegistrationViewModel viewModel;

    public static void openRegistration(Context context) {
        context.startActivity(new Intent(context, RegistrationActivity.class));
    }

    public static void openLogin(Context context) {
        context.startActivity(new Intent(context, RegistrationActivity.class)
                .putExtra(EXTRA_LOGIN, true));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_registration);
        ScreenInsets.applyAll(findViewById(R.id.registration_root));

        toolbar = findViewById(R.id.toolbar);
        progress = findViewById(R.id.progress);
        // La flèche fait la même chose que le bouton retour du téléphone.
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        viewModel = new ViewModelProvider(this).get(RegistrationViewModel.class);
        if (!viewModel.isStarted()) {
            // Première ouverture, ou retour après fermeture par Android : on part du début.
            viewModel.start();
            replaceAll(isLogin() ? new PhoneFragment() : new AgeFragment());
        }
    }

    boolean isLogin() {
        return getIntent().getBooleanExtra(EXTRA_LOGIN, false);
    }

    void onAgeAnswered(boolean adult) {
        openStep(adult
                ? ConsentFragment.newInstance(ConsentType.SERVICE)
                : RegistrationStopFragment.newInstance(false));
    }

    void onConsentAnswered(ConsentType type) {
        if (type == ConsentType.SERVICE
                && viewModel.getConsent(type) != ConsentStatus.ACCEPTED) {
            // Un compte a besoin de cet accord. Les deux autres refus ne bloquent rien.
            openStep(RegistrationStopFragment.newInstance(true));
            return;
        }
        ConsentType next = type.next();
        openStep(next != null ? ConsentFragment.newInstance(next) : new PhoneFragment());
    }

    void onPhoneCompleted() {
        openStep(new CodeFragment());
    }

    void onCodeConfirmed() {
        hideKeyboard();
        if (isLogin()) {
            DemoSession.open(RegistrationViewModel.existingAccount());
            HomeActivity.open(this);
        } else {
            DemoSession.open(viewModel.createAccount());
            replaceAll(new RegistrationResultFragment());
        }
    }

    /** Affiche un écran et vide l'historique : « retour » quitte alors le parcours. */
    private void replaceAll(Fragment fragment) {
        FragmentManager manager = getSupportFragmentManager();
        manager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        manager.beginTransaction().replace(R.id.fragment_container, fragment).commit();
    }

    private void openStep(Fragment fragment) {
        hideKeyboard();
        getSupportFragmentManager().beginTransaction()
                .setReorderingAllowed(true)
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out,
                        android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragment_container, fragment)
                .addToBackStack(null)
                .commit();
    }

    private void hideKeyboard() {
        WindowCompat.getInsetsController(getWindow(), toolbar)
                .hide(WindowInsetsCompat.Type.ime());
    }

    /** Étape « téléphone » (fromEnd = 1) ou « code » (fromEnd = 0), comptée depuis la fin. */
    void showStepFromEnd(int fromEnd) {
        showStep((isLogin() ? LOGIN_STEPS : REGISTRATION_STEPS) - fromEnd);
    }

    /** Met à jour le titre et la barre de progression (étape numérotée à partir de 1). */
    void showStep(int step) {
        int count = isLogin() ? LOGIN_STEPS : REGISTRATION_STEPS;
        toolbar.setTitle(getString(R.string.registration_step, step, count));
        progress.setVisibility(View.VISIBLE);
        progress.setMax(count);
        progress.setProgressCompat(step, true);
    }

    /** Les écrans d'arrêt et de résultat ne sont pas des étapes : pas de progression. */
    void hideSteps() {
        toolbar.setTitle(isLogin() ? R.string.login_title : R.string.registration_title);
        progress.setVisibility(View.GONE);
    }
}
