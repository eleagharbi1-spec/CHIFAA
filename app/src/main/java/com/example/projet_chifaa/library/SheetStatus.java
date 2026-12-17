package com.example.projet_chifaa.library;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Statut d'une fiche. Seul APPROVED est visible par les utilisatrices. */
public enum SheetStatus implements Choice {
    DRAFT(R.string.sheet_status_draft),
    APPROVED(R.string.sheet_status_approved),
    RETIRED(R.string.sheet_status_retired);

    @StringRes
    private final int labelRes;

    SheetStatus(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
