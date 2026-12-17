package com.example.projet_chifaa.health;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Type de cancer (valeurs du cahier des charges). */
public enum CancerType implements Choice {
    BREAST(R.string.cancer_breast),
    CERVICAL(R.string.cancer_cervical),
    OTHER(R.string.cancer_other),
    PREFER_NOT_TO_SAY(R.string.prefer_not_to_say);

    @StringRes
    private final int labelRes;

    CancerType(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
