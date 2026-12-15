package com.example.projet_chifaa.registration;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.projet_chifaa.R;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Étape 1 : formulaire d'inscription et vérification des champs. */
public class RegistrationFormFragment extends Fragment {

    private static final String DATE_PICKER_TAG = "birth_date_picker";

    private RegistrationViewModel viewModel;
    private NestedScrollView scrollView;

    // Un TextInputLayout affiche le libellé et l'erreur, le TextInputEditText contient la saisie.
    private TextInputLayout firstNameLayout;
    private TextInputLayout lastNameLayout;
    private TextInputLayout emailLayout;
    private TextInputLayout phoneLayout;
    private TextInputLayout birthDateLayout;
    private TextInputLayout passwordLayout;
    private TextInputLayout confirmationLayout;

    public RegistrationFormFragment() {
        super(R.layout.fragment_registration_form);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(RegistrationViewModel.class);

        scrollView = view.findViewById(R.id.form_scroll);
        firstNameLayout = view.findViewById(R.id.layout_first_name);
        lastNameLayout = view.findViewById(R.id.layout_last_name);
        emailLayout = view.findViewById(R.id.layout_email);
        phoneLayout = view.findViewById(R.id.layout_phone);
        birthDateLayout = view.findViewById(R.id.layout_birth_date);
        passwordLayout = view.findViewById(R.id.layout_password);
        confirmationLayout = view.findViewById(R.id.layout_confirmation);

        // Android restaure les autres champs ; les mots de passe viennent du ViewModel.
        input(passwordLayout).setText(viewModel.getPassword());
        input(confirmationLayout).setText(viewModel.getConfirmation());

        setUpBirthDate();

        // La date ne se tape pas : sans ceci, « Suivant » sauterait directement au mot de passe.
        input(phoneLayout).setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                hideKeyboard();
                openDatePicker();
                return true;
            }
            return false;
        });

        // La touche « Terminé » du clavier valide aussi le formulaire.
        input(confirmationLayout).setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitForm();
                return true;
            }
            return false;
        });
        view.findViewById(R.id.button_continue).setOnClickListener(v -> submitForm());
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        // Après la restauration seulement : sinon, remettre les textes en place
        // effacerait les erreurs affichées avant une rotation.
        clearErrorsWhileTyping();
    }

    @Override
    public void onResume() {
        super.onResume();
        ((RegistrationActivity) requireActivity()).showStep(1);
    }

    @Override
    public void onPause() {
        super.onPause();
        viewModel.setPasswords(text(passwordLayout), text(confirmationLayout));
    }

    /** Efface l'erreur d'un champ dès que l'utilisatrice commence à le corriger. */
    private void clearErrorsWhileTyping() {
        for (TextInputLayout layout : allLayouts()) {
            input(layout).addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    layout.setError(null);
                    // Corriger le mot de passe rend « mots de passe différents » obsolète.
                    if (layout == passwordLayout && !text(confirmationLayout).isEmpty()) {
                        confirmationLayout.setError(null);
                    }
                }
            });
        }
    }

    /** Tous les champs, de haut en bas. */
    private TextInputLayout[] allLayouts() {
        return new TextInputLayout[]{firstNameLayout, lastNameLayout, emailLayout, phoneLayout,
                birthDateLayout, passwordLayout, confirmationLayout};
    }

    private void setUpBirthDate() {
        input(birthDateLayout).setOnClickListener(v -> openDatePicker());
        birthDateLayout.setEndIconOnClickListener(v -> openDatePicker());

        // Après une rotation, le calendrier est recréé par Android : on le rebranche.
        Fragment existing = getChildFragmentManager().findFragmentByTag(DATE_PICKER_TAG);
        if (existing instanceof MaterialDatePicker) {
            @SuppressWarnings("unchecked")
            MaterialDatePicker<Long> picker = (MaterialDatePicker<Long>) existing;
            listenToDatePicker(picker);
        }
    }

    private void openDatePicker() {
        if (getChildFragmentManager().findFragmentByTag(DATE_PICKER_TAG) != null) {
            return; // Déjà ouvert (double appui).
        }
        // Seules les dates futures sont bloquées. L'âge est contrôlé par le validateur,
        // qui peut ainsi expliquer la règle des 18 ans.
        CalendarConstraints constraints = new CalendarConstraints.Builder()
                .setEnd(MaterialDatePicker.todayInUtcMilliseconds())
                .setValidator(DateValidatorPointBackward.now())
                .build();

        MaterialDatePicker.Builder<Long> builder = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.label_birth_date)
                // Taper une date de naissance est plus rapide que remonter le calendrier.
                .setInputMode(MaterialDatePicker.INPUT_MODE_TEXT)
                .setCalendarConstraints(constraints);

        LocalDate current = RegistrationValidator.parseDate(text(birthDateLayout));
        if (current != null) {
            builder.setSelection(
                    current.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli());
        }

        MaterialDatePicker<Long> picker = builder.build();
        listenToDatePicker(picker);
        picker.showNow(getChildFragmentManager(), DATE_PICKER_TAG);
    }

    private void listenToDatePicker(MaterialDatePicker<Long> picker) {
        picker.addOnPositiveButtonClickListener(millis -> {
            // Le calendrier travaille en UTC : il faut convertir en UTC pour garder le bon jour.
            LocalDate date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate();
            String value = date.format(RegistrationValidator.DATE_FORMAT);
            input(birthDateLayout).setText(value);
            // On signale tout de suite un âge insuffisant.
            showError(birthDateLayout,
                    RegistrationValidator.validateBirthDate(value, LocalDate.now()));
        });
    }

    /** Vérifie tous les champs, puis passe aux consentements si tout est correct. */
    private void submitForm() {
        String password = text(passwordLayout);

        // L'opérateur & (et non &&) vérifie tous les champs, pour montrer toutes les erreurs.
        boolean valid = showError(firstNameLayout,
                RegistrationValidator.validateName(text(firstNameLayout)))
                & showError(lastNameLayout,
                RegistrationValidator.validateName(text(lastNameLayout)))
                & showError(emailLayout,
                RegistrationValidator.validateEmail(text(emailLayout)))
                & showError(phoneLayout,
                RegistrationValidator.validatePhone(text(phoneLayout)))
                & showError(birthDateLayout,
                RegistrationValidator.validateBirthDate(text(birthDateLayout), LocalDate.now()))
                & showError(passwordLayout,
                RegistrationValidator.validatePassword(password))
                & showError(confirmationLayout,
                RegistrationValidator.validateConfirmation(password, text(confirmationLayout)));

        if (!valid) {
            scrollToFirstError();
            return;
        }
        // Évite d'ouvrir deux fois l'étape suivante en cas de double appui.
        if (getParentFragmentManager().isStateSaved() || !isResumed()) {
            return;
        }

        viewModel.setData(new RegistrationData(
                text(firstNameLayout).trim(),
                text(lastNameLayout).trim(),
                text(emailLayout).trim(),
                RegistrationValidator.normalizePhone(text(phoneLayout)),
                RegistrationValidator.parseDate(text(birthDateLayout))));
        hideKeyboard();
        ((RegistrationActivity) requireActivity()).onFormCompleted();
    }

    /** Affiche ou efface l'erreur d'un champ ; renvoie true si le champ est valide. */
    private boolean showError(TextInputLayout layout, @StringRes int error) {
        boolean valid = error == RegistrationValidator.OK;
        layout.setError(valid ? null : getString(error));
        return valid;
    }

    private void scrollToFirstError() {
        for (TextInputLayout layout : allLayouts()) {
            if (layout.getError() != null) {
                // post() attend que les messages d'erreur aient pris leur place à l'écran.
                scrollView.post(() -> scrollView.smoothScrollTo(0, layout.getTop()));
                layout.requestFocus();
                return;
            }
        }
    }

    private void hideKeyboard() {
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(scrollView);
        if (insets != null && insets.isVisible(WindowInsetsCompat.Type.ime())) {
            new WindowInsetsControllerCompat(
                    requireActivity().getWindow(), scrollView)
                    .hide(WindowInsetsCompat.Type.ime());
        }
    }

    private static TextInputEditText input(TextInputLayout layout) {
        return (TextInputEditText) layout.getEditText();
    }

    private static String text(TextInputLayout layout) {
        return String.valueOf(input(layout).getText());
    }
}
