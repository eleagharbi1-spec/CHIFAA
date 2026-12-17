package com.example.projet_chifaa.health;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Effets secondaires. PROVISOIRE : à remplacer par les 11 valeurs du catalogue (AT-073). */
public enum SideEffect implements Choice {
    FATIGUE(R.string.effect_fatigue),
    PAIN(R.string.effect_pain),
    NAUSEA(R.string.effect_nausea),
    APPETITE_LOSS(R.string.effect_appetite_loss),
    HAIR_LOSS(R.string.effect_hair_loss),
    HOT_FLASHES(R.string.effect_hot_flashes),
    SLEEP_TROUBLE(R.string.effect_sleep_trouble),
    LOW_MOOD(R.string.effect_low_mood),
    ARM_SWELLING(R.string.effect_arm_swelling),
    SKIN_CHANGES(R.string.effect_skin_changes),
    NUMBNESS(R.string.effect_numbness);

    @StringRes
    private final int labelRes;

    SideEffect(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
