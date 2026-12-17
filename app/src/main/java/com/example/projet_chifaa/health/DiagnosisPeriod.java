package com.example.projet_chifaa.health;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Ancienneté du diagnostic (valeurs du cahier des charges). */
public enum DiagnosisPeriod implements Choice {
    UNDER_1_YEAR(R.string.period_under_1_year),
    FROM_1_TO_2_YEARS(R.string.period_from_1_to_2_years),
    FROM_3_TO_5_YEARS(R.string.period_from_3_to_5_years),
    OVER_5_YEARS(R.string.period_over_5_years),
    PREFER_NOT_TO_SAY(R.string.prefer_not_to_say);

    @StringRes
    private final int labelRes;

    DiagnosisPeriod(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
