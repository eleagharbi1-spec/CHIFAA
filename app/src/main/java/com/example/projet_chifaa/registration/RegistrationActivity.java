package com.example.projet_chifaa.registration;

import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.example.projet_chifaa.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/**
 * Conteneur du parcours M1 : formulaire, trois consentements, puis résultat.
 * Cette activité gère seulement la navigation ; chaque étape est un fragment.
 */
public class RegistrationActivity extends AppCompatActivity {

    /** Étape 1 : formulaire ; étapes 2 à 4 : consentements. */
    private static final int STEP_COUNT = 1 + ConsentType.values().length;

    private MaterialToolbar toolbar;
    private LinearProgressIndicator progress;
    private RegistrationViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_registration);

        // On tient aussi compte du clavier (ime) pour qu'il ne cache pas les champs.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.registration_root),
                (v, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime());
                    v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                    return insets;
                });

        toolbar = findViewById(R.id.toolbar);
        progress = findViewById(R.id.progress);
        // La flèche fait la même chose que le bouton retour du téléphone.
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        viewModel = new ViewModelProvider(this).get(RegistrationViewModel.class);
        if (savedInstanceState == null) {
            showForm();
        } else if (viewModel.getData() == null) {
            // Android a fermé l'application en arrière-plan : la mémoire est vide,
            // on reprend donc au formulaire au lieu de continuer sans données.
            restartAtForm();
        }
    }

    private void restartAtForm() {
        FragmentManager manager = getSupportFragmentManager();
        manager.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        if (!(manager.findFragmentById(R.id.fragment_container)
                instanceof RegistrationFormFragment)) {
            showForm();
        }
    }

    private void showForm() {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, new RegistrationFormFragment())
                .commit();
    }

    /** Appelé quand le formulaire est valide. */
    void onFormCompleted() {
        openStep(ConsentFragment.newInstance(ConsentType.PERSONAL_DATA),
                ConsentType.PERSONAL_DATA.name());
    }

    /** Appelé quand l'utilisatrice a répondu à un consentement. */
    void onConsentAnswered(ConsentType type) {
        ConsentType next = type.next();
        if (next != null) {
            openStep(ConsentFragment.newInstance(next), next.name());
            return;
        }

        if (viewModel.submit().isCreated()) {
            // Inscription terminée : on vide l'historique pour que « retour » mène à l'accueil.
            FragmentManager manager = getSupportFragmentManager();
            manager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            manager.beginTransaction()
                    .replace(R.id.fragment_container, new RegistrationResultFragment())
                    .commit();
        } else {
            openStep(new RegistrationResultFragment(), null);
        }
    }

    /** Revient au premier consentement ; les réponses déjà données restent modifiables. */
    void reviewConsents() {
        getSupportFragmentManager().popBackStack(ConsentType.PERSONAL_DATA.name(), 0);
    }

    private void openStep(Fragment fragment, String name) {
        getSupportFragmentManager().beginTransaction()
                .setReorderingAllowed(true)
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out,
                        android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragment_container, fragment)
                .addToBackStack(name)
                .commit();
    }

    /** Met à jour le titre et la barre de progression (étape numérotée à partir de 1). */
    void showStep(int step) {
        toolbar.setTitle(getString(R.string.registration_step, step, STEP_COUNT));
        progress.setVisibility(View.VISIBLE);
        progress.setMax(STEP_COUNT);
        progress.setProgressCompat(step, true);
    }

    /** L'écran de résultat n'est pas une étape : pas de progression. */
    void hideSteps() {
        toolbar.setTitle(R.string.registration_title);
        progress.setVisibility(View.GONE);
    }
}
