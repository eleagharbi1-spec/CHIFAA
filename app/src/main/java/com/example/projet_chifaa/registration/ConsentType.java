package com.example.projet_chifaa.registration;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;

/**
 * Les trois consentements demandés, dans leur ordre d'affichage.
 * Chacun possède ses propres textes et reçoit sa propre réponse.
 */
public enum ConsentType {
    SERVICE(
            R.string.consent_service_title,
            R.string.consent_service_description,
            R.string.consent_service_refusal),
    HEALTH_DATA(
            R.string.consent_health_title,
            R.string.consent_health_description,
            R.string.consent_health_refusal),
    SURVEY(
            R.string.consent_survey_title,
            R.string.consent_survey_description,
            R.string.consent_survey_refusal);

    /** Version des textes affichés, à changer dès qu'un texte est modifié. */
    public static final String TEXT_VERSION = "v0.1";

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
