package com.example.projet_chifaa.registration;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;

/** Parcours arrêté : moins de 18 ans, ou service refusé. La réponse reste modifiable. */
public class RegistrationStopFragment extends Fragment {

    private static final String ARG_SERVICE_REFUSED = "service_refused";

    public RegistrationStopFragment() {
        super(R.layout.fragment_registration_stop);
    }

    static RegistrationStopFragment newInstance(boolean serviceRefused) {
        Bundle args = new Bundle();
        args.putBoolean(ARG_SERVICE_REFUSED, serviceRefused);
        RegistrationStopFragment fragment = new RegistrationStopFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        boolean serviceRefused = requireArguments().getBoolean(ARG_SERVICE_REFUSED);
        ((TextView) view.findViewById(R.id.text_stop_title)).setText(serviceRefused
                ? R.string.stop_consent_title : R.string.stop_age_title);
        ((TextView) view.findViewById(R.id.text_stop_message)).setText(serviceRefused
                ? R.string.stop_consent_message : R.string.stop_age_message);

        view.findViewById(R.id.button_stop_review).setOnClickListener(v -> {
            if (isResumed()) {
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            }
        });
        view.findViewById(R.id.button_stop_home).setOnClickListener(v ->
                requireActivity().finish());
    }

    @Override
    public void onResume() {
        super.onResume();
        ((RegistrationActivity) requireActivity()).hideSteps();
    }
}
