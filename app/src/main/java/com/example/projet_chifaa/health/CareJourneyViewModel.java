package com.example.projet_chifaa.health;

import androidx.lifecycle.ViewModel;

/** Réponses en cours de modification : elles survivent à une rotation. */
public class CareJourneyViewModel extends ViewModel {

    /** null tant que le parcours n'a pas été chargé. */
    private CareJourney saved;
    private CareJourney draft;

    CareJourney load(HealthRecord record) {
        if (draft == null) {
            saved = record.getJourney();
            draft = saved.copy();
        }
        return draft;
    }

    boolean hasUnsavedChanges() {
        return !draft.sameAs(saved);
    }

    void save(HealthRecord record) {
        record.setJourney(draft);
        saved = draft.copy();
    }
}
