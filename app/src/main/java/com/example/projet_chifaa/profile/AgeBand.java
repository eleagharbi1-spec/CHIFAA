package com.example.projet_chifaa.profile;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Tranches d'âge du catalogue. L'âge exact n'est jamais demandé. */
public enum AgeBand implements Choice {
    FROM_18_TO_29(R.string.age_band_18_29),
    FROM_30_TO_39(R.string.age_band_30_39),
    FROM_40_TO_49(R.string.age_band_40_49),
    FROM_50_TO_59(R.string.age_band_50_59),
    FROM_60(R.string.age_band_60);

    @StringRes
    private final int labelRes;

    AgeBand(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
