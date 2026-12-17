package com.example.projet_chifaa.registration;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import androidx.annotation.StringRes;

import com.google.android.material.textfield.TextInputLayout;

import java.util.Objects;

/** Outils communs aux champs de saisie. */
final class FormFields {

    private FormFields() {
        // Classe utilitaire : pas d'instance.
    }

    static EditText input(TextInputLayout layout) {
        return Objects.requireNonNull(layout.getEditText());
    }

    static String text(TextInputLayout layout) {
        return input(layout).getText().toString();
    }

    /** Affiche ou efface l'erreur d'un champ ; renvoie true si le champ est valide. */
    static boolean showError(TextInputLayout layout, @StringRes int error) {
        boolean valid = error == RegistrationValidator.OK;
        layout.setError(valid ? null : layout.getContext().getString(error));
        return valid;
    }

    /** La touche « Terminé » du clavier valide le formulaire. */
    static void onDone(TextInputLayout layout, Runnable action) {
        input(layout).setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                action.run();
                return true;
            }
            return false;
        });
    }

    /**
     * Efface l'erreur dès que l'utilisatrice corrige le champ. À appeler après la
     * restauration : sinon, remettre le texte en place effacerait l'erreur affichée.
     */
    static void clearErrorWhileTyping(TextInputLayout layout) {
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
            }
        });
    }
}
