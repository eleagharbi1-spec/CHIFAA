package com.example.projet_chifaa.profile;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Langue dans laquelle l'utilisatrice préfère échanger. Différente de la langue de l'interface. */
public enum PreferredLanguage implements Choice {
    DARIJA(R.string.preferred_darija),
    FRENCH(R.string.preferred_french),
    STANDARD_ARABIC(R.string.preferred_standard_arabic),
    MIXED(R.string.preferred_mixed);

    @StringRes
    private final int labelRes;

    PreferredLanguage(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
