package com.example.projet_chifaa.library;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Niveau de preuve (valeurs du cahier des charges). */
public enum EvidenceLevel implements Choice {
    HIGH(R.string.evidence_high),
    MODERATE(R.string.evidence_moderate),
    LOW(R.string.evidence_low),
    EXPERT_OPINION(R.string.evidence_expert_opinion);

    @StringRes
    private final int labelRes;

    EvidenceLevel(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
