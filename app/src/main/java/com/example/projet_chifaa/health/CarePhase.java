package com.example.projet_chifaa.health;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Étape du parcours. PROVISOIRE : à remplacer par les 7 valeurs du catalogue (AT-007). */
public enum CarePhase implements Choice {
    DIAGNOSIS(R.string.phase_diagnosis),
    WAITING_TREATMENT(R.string.phase_waiting_treatment),
    IN_TREATMENT(R.string.phase_in_treatment),
    BETWEEN_TREATMENTS(R.string.phase_between_treatments),
    FOLLOW_UP(R.string.phase_follow_up),
    SURVIVORSHIP(R.string.phase_survivorship),
    RECURRENCE(R.string.phase_recurrence),
    PREFER_NOT_TO_SAY(R.string.prefer_not_to_say);

    @StringRes
    private final int labelRes;

    CarePhase(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
