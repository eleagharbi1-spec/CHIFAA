package com.example.projet_chifaa.health;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Souhait de recevoir des informations sur la fertilité. */
public enum FertilityInterest implements Choice {
    YES(R.string.fertility_yes),
    NO(R.string.fertility_no),
    PREFER_NOT_TO_SAY(R.string.prefer_not_to_say);

    @StringRes
    private final int labelRes;

    FertilityInterest(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
