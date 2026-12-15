package com.example.projet_chifaa.registration;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.projet_chifaa.R;

/** Dernier écran : résultat de l'inscription simulée et rappel des choix. */
public class RegistrationResultFragment extends Fragment {

    public RegistrationResultFragment() {
        super(R.layout.fragment_registration_result);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        RegistrationViewModel viewModel =
                new ViewModelProvider(requireActivity()).get(RegistrationViewModel.class);
        RegistrationData data = viewModel.getData();
        RegistrationResult result = viewModel.getResult();
        if (data == null || result == null) {
            return; // L'activité est en train de revenir au formulaire.
        }

        TextView title = view.findViewById(R.id.text_result_title);
        TextView message = view.findViewById(R.id.text_result_message);
        Button action = view.findViewById(R.id.button_result_action);

        if (result.isCreated()) {
            title.setText(getString(R.string.result_success_title, data.firstName));
            message.setText(getString(R.string.result_success_message, result.demoId));
            action.setText(R.string.action_finish);
            action.setOnClickListener(v -> requireActivity().finish());
        } else {
            title.setText(R.string.result_refused_title);
            message.setText(R.string.result_refused_message);
            action.setText(R.string.action_review_consents);
            action.setOnClickListener(v ->
                    ((RegistrationActivity) requireActivity()).reviewConsents());
        }

        showChoice(view, R.id.text_choice_personal, viewModel, ConsentType.PERSONAL_DATA);
        showChoice(view, R.id.text_choice_health, viewModel, ConsentType.HEALTH_DATA);
        showChoice(view, R.id.text_choice_notifications, viewModel, ConsentType.NOTIFICATIONS);
    }

    @Override
    public void onResume() {
        super.onResume();
        ((RegistrationActivity) requireActivity()).hideSteps();
    }

    private void showChoice(View root, int viewId, RegistrationViewModel viewModel,
                            ConsentType type) {
        // Tout ce qui n'est pas un accord explicite est présenté comme un refus.
        boolean accepted = viewModel.getConsent(type) == ConsentStatus.ACCEPTED;
        String answer = getString(accepted ? R.string.consent_accepted : R.string.consent_refused);
        ((TextView) root.findViewById(viewId)).setText(
                getString(R.string.result_choice, getString(type.titleRes), answer));
    }
}
