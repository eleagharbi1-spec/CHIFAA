package com.example.projet_chifaa.registration;

import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.projet_chifaa.R;

/**
 * Écran d'UN consentement. Il est affiché trois fois, une fois par {@link ConsentType}.
 *
 * <p>Aucun choix n'est coché au départ, et « Continuer » reste désactivé tant que
 * l'utilisatrice n'a pas choisi « Accepter » ou « Refuser ».</p>
 */
public class ConsentFragment extends Fragment {

    private static final String ARG_TYPE = "consent_type";

    public ConsentFragment() {
        super(R.layout.fragment_consent);
    }

    public static ConsentFragment newInstance(ConsentType type) {
        Bundle args = new Bundle();
        args.putString(ARG_TYPE, type.name());
        ConsentFragment fragment = new ConsentFragment();
        fragment.setArguments(args);
        return fragment;
    }

    private ConsentType getType() {
        return ConsentType.valueOf(requireArguments().getString(ARG_TYPE));
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        RegistrationViewModel viewModel =
                new ViewModelProvider(requireActivity()).get(RegistrationViewModel.class);
        ConsentType type = getType();

        ((TextView) view.findViewById(R.id.text_consent_title)).setText(type.titleRes);
        ((TextView) view.findViewById(R.id.text_consent_description)).setText(type.descriptionRes);
        ((TextView) view.findViewById(R.id.text_consent_refusal)).setText(type.refusalRes);
        ((TextView) view.findViewById(R.id.text_consent_version)).setText(
                getString(R.string.consent_version, ConsentType.TEXT_VERSION));

        RadioGroup choices = view.findViewById(R.id.group_consent);
        View continueButton = view.findViewById(R.id.button_consent_continue);

        // Si l'utilisatrice revient en arrière, on remontre SA réponse. Sinon, rien n'est coché.
        ConsentStatus status = viewModel.getConsent(type);
        if (status == ConsentStatus.ACCEPTED) {
            choices.check(R.id.radio_accept);
        } else if (status == ConsentStatus.REFUSED) {
            choices.check(R.id.radio_refuse);
        }
        continueButton.setEnabled(status != ConsentStatus.PENDING);

        choices.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.radio_accept) {
                viewModel.setConsent(type, ConsentStatus.ACCEPTED);
            } else if (checkedId == R.id.radio_refuse) {
                viewModel.setConsent(type, ConsentStatus.REFUSED);
            } else {
                viewModel.setConsent(type, ConsentStatus.PENDING);
            }
            continueButton.setEnabled(viewModel.getConsent(type) != ConsentStatus.PENDING);
        });

        continueButton.setOnClickListener(v -> {
            // Ignore un second appui pendant le changement d'écran.
            if (isResumed() && !getParentFragmentManager().isStateSaved()) {
                ((RegistrationActivity) requireActivity()).onConsentAnswered(type);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        // La question sur l'âge est l'étape 1, le premier consentement l'étape 2.
        ((RegistrationActivity) requireActivity()).showStep(getType().ordinal() + 2);
    }
}
