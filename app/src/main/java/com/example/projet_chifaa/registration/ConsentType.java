package com.example.projet_chifaa.registration;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;

/**
 * Les trois consentements demandés, dans leur ordre d'affichage.
 * Chacun possède ses propres textes et reçoit sa propre réponse.
 */
public enum ConsentType {
    PERSONAL_DATA(
            R.string.consent_personal_title,
            R.string.consent_personal_description,
            R.string.consent_personal_refusal),
    HEALTH_DATA(
            R.string.consent_health_title,
            R.string.consent_health_description,
            R.string.consent_health_refusal),
    NOTIFICATIONS(
            R.string.consent_notifications_title,
            R.string.consent_notifications_description,
            R.string.consent_notifications_refusal);

    @StringRes
    public final int titleRes;
    /** À quoi sert ce consentement. */
    @StringRes
    public final int descriptionRes;
    /** Ce qui se passe en cas de refus. */
    @StringRes
    public final int refusalRes;

    ConsentType(@StringRes int titleRes, @StringRes int descriptionRes, @StringRes int refusalRes) {
        this.titleRes = titleRes;
        this.descriptionRes = descriptionRes;
        this.refusalRes = refusalRes;
    }

    /** Renvoie le consentement suivant, ou null si c'était le dernier. */
    @Nullable
    public ConsentType next() {
        int nextIndex = ordinal() + 1;
        return nextIndex < values().length ? values()[nextIndex] : null;
    }
}
