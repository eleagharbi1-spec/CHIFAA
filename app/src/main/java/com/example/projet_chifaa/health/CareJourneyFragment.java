package com.example.projet_chifaa.health;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;
import com.example.projet_chifaa.ui.ChoiceChips;
import com.example.projet_chifaa.ui.LeaveConfirmation;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.time.Year;

/** « Mon parcours » : chaque question propose « Je préfère ne pas répondre ». */
public class CareJourneyFragment extends Fragment {

    /** Première année acceptée par le cahier des charges. */
    private static final int FIRST_YEAR = 1950;

    private CareJourneyViewModel viewModel;
    private LeaveConfirmation confirmBeforeLeaving;

    public CareJourneyFragment() {
        super(R.layout.fragment_care_journey);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        DemoAccount account = DemoSession.getAccount();
        if (account == null) {
            return; // L'activité est en train de revenir à l'écran de bienvenue.
        }
        HealthRecord record = account.getHealth();
        viewModel = new ViewModelProvider(this).get(CareJourneyViewModel.class);
        CareJourney draft = viewModel.load(record);
        confirmBeforeLeaving = LeaveConfirmation.attachTo(this);

        ChoiceChips.fill(view.findViewById(R.id.group_cancer_type), CancerType.values(),
                draft.cancerType, value -> {
                    draft.cancerType = value;
                    onChanged();
                });
        ChoiceChips.fill(view.findViewById(R.id.group_phase), CarePhase.values(),
                draft.phase, value -> {
                    draft.phase = value;
                    onChanged();
                });
        ChoiceChips.fill(view.findViewById(R.id.group_period), DiagnosisPeriod.values(),
                draft.diagnosisPeriod, value -> {
                    draft.diagnosisPeriod = value;
                    onChanged();
                });
        setUpYears(view.findViewById(R.id.input_year), draft);
        ChoiceChips.fillMultiple(view.findViewById(R.id.group_treatments), Treatment.values(),
                draft.treatments, Treatment.PREFER_NOT_TO_SAY, this::onChanged);
        ChoiceChips.fill(view.findViewById(R.id.group_facility), FacilityType.values(),
                draft.facility, value -> {
                    draft.facility = value;
                    onChanged();
                });

        view.findViewById(R.id.button_save_journey).setOnClickListener(v -> {
            viewModel.save(record);
            onChanged();
            Snackbar.make(requireView(), R.string.journey_saved, Snackbar.LENGTH_LONG).show();
        });
        onChanged();
    }

    /** « Je préfère ne pas répondre », puis les années de la plus récente à la plus ancienne. */
    private void setUpYears(MaterialAutoCompleteTextView input, CareJourney draft) {
        int currentYear = Year.now().getValue();
        String[] items = new String[currentYear - FIRST_YEAR + 2];
        items[0] = getString(R.string.prefer_not_to_say);
        for (int i = 1; i < items.length; i++) {
            items[i] = String.valueOf(currentYear - i + 1);
        }
        input.setSimpleItems(items);
        if (draft.diagnosisYear == CareJourney.YEAR_NOT_SAID) {
            input.setText(items[0], false);
        } else if (draft.diagnosisYear != CareJourney.NO_YEAR) {
            input.setText(String.valueOf(draft.diagnosisYear), false);
        }
        input.setOnItemClickListener((parent, item, position, id) -> {
            draft.diagnosisYear = position == 0
                    ? CareJourney.YEAR_NOT_SAID : currentYear - position + 1;
            onChanged();
        });
    }

    private void onChanged() {
        confirmBeforeLeaving.setEnabled(viewModel.hasUnsavedChanges());
    }
}
