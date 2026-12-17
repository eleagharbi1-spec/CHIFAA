package com.example.projet_chifaa.health;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Structure de prise en charge (valeurs du cahier des charges). */
public enum FacilityType implements Choice {
    PUBLIC_HOSPITAL(R.string.facility_public_hospital),
    PRIVATE_CLINIC(R.string.facility_private_clinic),
    ABROAD(R.string.facility_abroad),
    PREFER_NOT_TO_SAY(R.string.prefer_not_to_say);

    @StringRes
    private final int labelRes;

    FacilityType(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
