package com.example.projet_chifaa.health;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Traitements, plusieurs réponses possibles (valeurs du cahier des charges). */
public enum Treatment implements Choice {
    SURGERY(R.string.treatment_surgery),
    RECONSTRUCTION(R.string.treatment_reconstruction),
    CHEMOTHERAPY(R.string.treatment_chemotherapy),
    RADIOTHERAPY(R.string.treatment_radiotherapy),
    HORMONE_THERAPY(R.string.treatment_hormone_therapy),
    TARGETED_THERAPY(R.string.treatment_targeted_therapy),
    IMMUNOTHERAPY(R.string.treatment_immunotherapy),
    PREFER_NOT_TO_SAY(R.string.prefer_not_to_say);

    @StringRes
    private final int labelRes;

    Treatment(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
