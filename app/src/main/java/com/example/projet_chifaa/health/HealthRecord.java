package com.example.projet_chifaa.health;

import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Données de santé fictives d'un compte, gardées seulement en mémoire. */
public class HealthRecord {

    private CareJourney journey = new CareJourney();
    @Nullable
    private FertilityInterest fertilityInterest;
    private final List<Checkin> checkins = new ArrayList<>();

    CareJourney getJourney() {
        return journey.copy();
    }

    void setJourney(CareJourney journey) {
        this.journey = journey.copy();
    }

    @Nullable
    FertilityInterest getFertilityInterest() {
        return fertilityInterest;
    }

    void setFertilityInterest(FertilityInterest fertilityInterest) {
        this.fertilityInterest = fertilityInterest;
    }

    void addCheckin(Checkin checkin) {
        checkins.add(checkin);
        // Le tri est stable : deux bilans du même jour restent dans l'ordre de saisie.
        checkins.sort(Comparator.comparing((Checkin c) -> c.date));
    }

    /** Du plus ancien au plus récent. */
    List<Checkin> getCheckins() {
        return Collections.unmodifiableList(checkins);
    }

    /** Exemple du compte de démonstration. Toutes les valeurs sont inventées. */
    public static HealthRecord demo() {
        HealthRecord record = new HealthRecord();
        record.journey.cancerType = CancerType.BREAST;
        record.journey.phase = CarePhase.IN_TREATMENT;
        record.journey.diagnosisPeriod = DiagnosisPeriod.PREFER_NOT_TO_SAY;
        record.journey.treatments.add(Treatment.SURGERY);

        LocalDate today = LocalDate.now();
        record.addDemo(today.minusDays(58), SideEffect.FATIGUE, SideEffect.PAIN,
                SideEffect.NAUSEA, SideEffect.SLEEP_TROUBLE, SideEffect.APPETITE_LOSS);
        record.addDemo(today.minusDays(44), SideEffect.FATIGUE, SideEffect.NAUSEA,
                SideEffect.SLEEP_TROUBLE);
        record.addDemo(today.minusDays(30), SideEffect.FATIGUE, SideEffect.HOT_FLASHES,
                SideEffect.SLEEP_TROUBLE, SideEffect.LOW_MOOD);
        record.addDemo(today.minusDays(16));
        record.addDemo(today.minusDays(5), SideEffect.FATIGUE, SideEffect.HOT_FLASHES);
        return record;
    }

    private void addDemo(LocalDate date, SideEffect... effects) {
        addCheckin(new Checkin(date, Arrays.asList(effects)));
    }
}
