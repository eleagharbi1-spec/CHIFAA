package com.example.projet_chifaa.profile;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.navigation.AppLanguage;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;
import com.example.projet_chifaa.ui.ChoiceChips;
import com.example.projet_chifaa.ui.LeaveConfirmation;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputLayout;

import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;

/** M2 : langue de l'interface, tranche d'âge, gouvernorat et langue préférée. */
public class ProfileFragment extends Fragment {

    private ProfileViewModel viewModel;
    private View ageError;
    private TextInputLayout governorateLayout;
    private View languageError;
    private LeaveConfirmation confirmBeforeLeaving;

    public ProfileFragment() {
        super(R.layout.fragment_profile);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        DemoAccount account = DemoSession.getAccount();
        if (account == null) {
            return; // L'activité est en train de revenir à l'écran de bienvenue.
        }
        viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        viewModel.load(account.getProfile());

        ageError = view.findViewById(R.id.text_age_error);
        governorateLayout = view.findViewById(R.id.layout_governorate);
        languageError = view.findViewById(R.id.text_language_error);

        setUpInterfaceLanguage(view.findViewById(R.id.group_interface_language));
        ChoiceChips.fill(view.findViewById(R.id.group_age_band), AgeBand.values(),
                viewModel.ageBand, value -> {
                    viewModel.ageBand = value;
                    ageError.setVisibility(View.GONE);
                    updateBackConfirmation();
                });
        setUpGovernorates(view.findViewById(R.id.input_governorate));
        ChoiceChips.fill(view.findViewById(R.id.group_preferred_language),
                PreferredLanguage.values(), viewModel.preferredLanguage, value -> {
                    viewModel.preferredLanguage = value;
                    languageError.setVisibility(View.GONE);
                    updateBackConfirmation();
                });
        view.findViewById(R.id.button_save_profile).setOnClickListener(v -> save(account));

        confirmBeforeLeaving = LeaveConfirmation.attachTo(this);
        updateBackConfirmation();
    }

    /** S'applique tout de suite : Android recrée l'écran dans la nouvelle langue. */
    private void setUpInterfaceLanguage(MaterialButtonToggleGroup group) {
        group.check(AppLanguage.isArabic(requireContext())
                ? R.id.button_interface_arabic : R.id.button_interface_french);
        group.addOnButtonCheckedListener((g, buttonId, checked) -> {
            if (checked) {
                AppLanguage.set(buttonId == R.id.button_interface_arabic
                        ? AppLanguage.ARABIC : AppLanguage.FRENCH);
            }
        });
    }

    private void setUpGovernorates(MaterialAutoCompleteTextView input) {
        // Ordre alphabétique de la langue affichée.
        Collator collator = Collator.getInstance(
                getResources().getConfiguration().getLocales().get(0));
        Governorate[] sorted = Governorate.values();
        Arrays.sort(sorted, Comparator.comparing(g -> getString(g.getLabelRes()), collator));

        input.setSimpleItems(Arrays.stream(sorted)
                .map(g -> getString(g.getLabelRes())).toArray(String[]::new));
        if (viewModel.governorate != null) {
            input.setText(getString(viewModel.governorate.getLabelRes()), false);
        }
        input.setOnItemClickListener((parent, item, position, id) -> {
            viewModel.governorate = sorted[position];
            governorateLayout.setError(null);
            updateBackConfirmation();
        });
    }

    private void save(DemoAccount account) {
        if (!viewModel.isComplete()) {
            showMissingAnswers();
            return;
        }
        account.setProfile(viewModel.save());
        updateBackConfirmation();
        Snackbar.make(requireView(), R.string.profile_saved, Snackbar.LENGTH_LONG).show();
    }

    private void showMissingAnswers() {
        boolean noAge = viewModel.ageBand == null;
        boolean noGovernorate = viewModel.governorate == null;
        boolean noLanguage = viewModel.preferredLanguage == null;
        ageError.setVisibility(noAge ? View.VISIBLE : View.GONE);
        governorateLayout.setError(
                noGovernorate ? getString(R.string.error_choice_required) : null);
        languageError.setVisibility(noLanguage ? View.VISIBLE : View.GONE);

        // On remonte au titre de la première question sans réponse.
        int first = noAge ? R.id.text_age_heading
                : noGovernorate ? R.id.text_governorate_heading : R.id.text_language_heading;
        NestedScrollView scroll = (NestedScrollView) requireView();
        scroll.post(() -> scroll.smoothScrollTo(0, scroll.findViewById(first).getTop()));
    }

    private void updateBackConfirmation() {
        confirmBeforeLeaving.setEnabled(viewModel.hasUnsavedChanges());
    }
}
