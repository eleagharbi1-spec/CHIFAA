package com.example.projet_chifaa.library;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Langue dans laquelle une fiche est écrite. */
public enum SheetLanguage implements Choice {
    FRENCH(R.string.preferred_french),
    STANDARD_ARABIC(R.string.preferred_standard_arabic),
    DARIJA(R.string.preferred_darija);

    @StringRes
    private final int labelRes;

    SheetLanguage(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
