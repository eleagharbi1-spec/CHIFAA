package com.example.projet_chifaa.registration;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.home.HomeActivity;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;
import com.example.projet_chifaa.ui.Dates;

/** Dernier écran : identifiant pseudonyme et rappel des choix. */
public class RegistrationResultFragment extends Fragment {

    public RegistrationResultFragment() {
        super(R.layout.fragment_registration_result);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        DemoAccount account = DemoSession.getAccount();
        if (account == null) {
            return; // L'activité est en train de revenir au début du parcours.
        }

        ((TextView) view.findViewById(R.id.text_result_title)).setText(account.nickname.isEmpty()
                ? getString(R.string.result_title)
                : getString(R.string.result_title_name, account.nickname));
        ((TextView) view.findViewById(R.id.text_result_id)).setText(account.pseudonym);

        showChoice(view, R.id.text_choice_service, account, ConsentType.SERVICE);
        showChoice(view, R.id.text_choice_health, account, ConsentType.HEALTH_DATA);
        showChoice(view, R.id.text_choice_survey, account, ConsentType.SURVEY);

        String date = Dates.full(requireContext(), account.consentDate);
        ((TextView) view.findViewById(R.id.text_consent_record)).setText(
                getString(R.string.result_consent_record, date, ConsentType.TEXT_VERSION));

        view.findViewById(R.id.button_enter_app).setOnClickListener(v ->
                HomeActivity.open(requireContext()));
    }

    @Override
    public void onResume() {
        super.onResume();
        ((RegistrationActivity) requireActivity()).hideSteps();
    }

    private void showChoice(View root, @IdRes int viewId, DemoAccount account, ConsentType type) {
        String answer = getString(account.hasConsent(type)
                ? R.string.consent_accepted : R.string.consent_refused);
        ((TextView) root.findViewById(viewId)).setText(
                getString(R.string.result_choice, getString(type.titleRes), answer));
    }
}
