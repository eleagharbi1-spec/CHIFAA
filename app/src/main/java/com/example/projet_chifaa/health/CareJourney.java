package com.example.projet_chifaa.health;

import androidx.annotation.Nullable;

import java.util.EnumSet;
import java.util.Set;

/** Parcours de soins déclaré. Aucune réponse n'est obligatoire : null = sans réponse. */
public class CareJourney {

    public static final int NO_YEAR = 0;
    public static final int YEAR_NOT_SAID = -1;

    @Nullable
    CancerType cancerType;
    @Nullable
    CarePhase phase;
    @Nullable
    DiagnosisPeriod diagnosisPeriod;
    /** Année, {@link #NO_YEAR} sans réponse ou {@link #YEAR_NOT_SAID}. */
    int diagnosisYear = NO_YEAR;
    final Set<Treatment> treatments = EnumSet.noneOf(Treatment.class);
    @Nullable
    FacilityType facility;

    CareJourney copy() {
        CareJourney copy = new CareJourney();
        copy.cancerType = cancerType;
        copy.phase = phase;
        copy.diagnosisPeriod = diagnosisPeriod;
        copy.diagnosisYear = diagnosisYear;
        copy.treatments.addAll(treatments);
        copy.facility = facility;
        return copy;
    }

    boolean sameAs(CareJourney other) {
        return cancerType == other.cancerType
                && phase == other.phase
                && diagnosisPeriod == other.diagnosisPeriod
                && diagnosisYear == other.diagnosisYear
                && treatments.equals(other.treatments)
                && facility == other.facility;
    }
}
