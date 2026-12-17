package com.example.projet_chifaa.registration;

import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.projet_chifaa.R;

/** Étape 1 : l'utilisatrice confirme avoir 18 ans ou plus. */
public class AgeFragment extends Fragment {

    public AgeFragment() {
        super(R.layout.fragment_age);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        RegistrationViewModel viewModel =
                new ViewModelProvider(requireActivity()).get(RegistrationViewModel.class);
        RadioGroup choices = view.findViewById(R.id.group_age);
        View continueButton = view.findViewById(R.id.button_age_continue);

        Boolean adult = viewModel.getAdult();
        if (adult != null) {
            choices.check(adult ? R.id.radio_age_yes : R.id.radio_age_no);
        }
        continueButton.setEnabled(adult != null);

        choices.setOnCheckedChangeListener((group, checkedId) -> {
            viewModel.setAdult(checkedId == R.id.radio_age_yes);
            continueButton.setEnabled(true);
        });
        continueButton.setOnClickListener(v -> {
            // Ignore un second appui pendant le changement d'écran.
            if (isResumed() && !getParentFragmentManager().isStateSaved()) {
                ((RegistrationActivity) requireActivity())
                        .onAgeAnswered(Boolean.TRUE.equals(viewModel.getAdult()));
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        ((RegistrationActivity) requireActivity()).showStep(1);
    }
}
