package com.example.projet_chifaa.health;

import androidx.lifecycle.ViewModel;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

/** Bilan en cours de saisie : il survit à une rotation. */
public class CheckinViewModel extends ViewModel {
    LocalDate date = LocalDate.now();
    final Set<SideEffect> effects = EnumSet.noneOf(SideEffect.class);
}
