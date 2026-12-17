package com.example.projet_chifaa.registration;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.session.DemoSession;
import com.google.android.material.textfield.TextInputLayout;

/** Code de vérification. Aucun SMS n'est envoyé : le code est affiché à l'écran. */
public class CodeFragment extends Fragment {

    private TextInputLayout codeLayout;

    public CodeFragment() {
        super(R.layout.fragment_code);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        codeLayout = view.findViewById(R.id.layout_code);
        ((TextView) view.findViewById(R.id.text_code_notice))
                .setText(getString(R.string.code_demo_notice, DemoSession.SMS_CODE));
        FormFields.onDone(codeLayout, this::submit);
        view.findViewById(R.id.button_confirm_code).setOnClickListener(v -> submit());
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        FormFields.clearErrorWhileTyping(codeLayout);
    }

    @Override
    public void onResume() {
        super.onResume();
        ((RegistrationActivity) requireActivity()).showStepFromEnd(0);
    }

    private void submit() {
        boolean valid = FormFields.showError(codeLayout,
                RegistrationValidator.validateCode(FormFields.text(codeLayout)));
        if (valid && isResumed() && !getParentFragmentManager().isStateSaved()) {
            ((RegistrationActivity) requireActivity()).onCodeConfirmed();
        }
    }
}
