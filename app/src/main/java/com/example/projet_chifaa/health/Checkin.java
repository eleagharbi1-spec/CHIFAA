package com.example.projet_chifaa.health;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Bilan daté. Une liste vide signifie qu'aucun effet n'a été ressenti. */
public class Checkin {
    public final LocalDate date;
    public final Set<SideEffect> effects;

    public Checkin(LocalDate date, Collection<SideEffect> effects) {
        Set<SideEffect> copy = EnumSet.noneOf(SideEffect.class);
        copy.addAll(effects);
        this.date = date;
        this.effects = Collections.unmodifiableSet(copy);
    }
}
