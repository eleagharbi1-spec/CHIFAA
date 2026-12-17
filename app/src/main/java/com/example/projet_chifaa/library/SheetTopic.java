package com.example.projet_chifaa.library;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Sujet d'une fiche. PROVISOIRE : la liste officielle reste à fixer (Q-08). */
public enum SheetTopic implements Choice {
    APPOINTMENTS(R.string.topic_appointments),
    DAILY_LIFE(R.string.topic_daily_life),
    EMOTIONS(R.string.topic_emotions),
    LOVED_ONES(R.string.topic_loved_ones),
    RIGHTS(R.string.topic_rights),
    FERTILITY(R.string.topic_fertility);

    @StringRes
    private final int labelRes;

    SheetTopic(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
