package com.example.projet_chifaa.ui;

import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Remplit un groupe de pastilles à partir d'une liste fermée. */
public final class ChoiceChips {

    private ChoiceChips() {
        // Classe utilitaire : pas d'instance.
    }

    /**
     * Choix unique.
     *
     * @param selected valeur cochée au départ, ou null si rien n'a été choisi
     * @param onSelected appelé quand l'utilisatrice choisit une valeur
     */
    public static <T extends Choice> void fill(ChipGroup group, T[] values, @Nullable T selected,
                                               Consumer<T> onSelected) {
        for (T value : values) {
            Chip chip = addChip(group, value, value == selected);
            chip.setOnCheckedChangeListener((button, checked) -> {
                if (checked) {
                    onSelected.accept(value);
                }
            });
        }
    }

    /**
     * Filtre : une pastille « tout » (valeur null), puis une par valeur.
     * Remplace les pastilles déjà affichées.
     */
    public static <T extends Choice> void fillFilter(ChipGroup group, @StringRes int allLabelRes,
                                                     T[] values, @Nullable T selected,
                                                     Consumer<T> onSelected) {
        group.removeAllViews();
        Chip all = addChip(group, () -> allLabelRes, selected == null);
        all.setOnCheckedChangeListener((button, checked) -> {
            if (checked) {
                onSelected.accept(null);
            }
        });
        fill(group, values, selected, onSelected);
    }

    /**
     * Choix multiple.
     *
     * @param selected réponses, mises à jour à chaque appui
     * @param exclusive réponse qui annule toutes les autres (« Je préfère ne pas répondre »)
     */
    public static <T extends Choice> void fillMultiple(ChipGroup group, T[] values,
                                                       Set<T> selected, T exclusive,
                                                       Runnable onChanged) {
        Map<T, Chip> chips = new HashMap<>();
        for (T value : values) {
            Chip chip = addChip(group, value, selected.contains(value));
            chips.put(value, chip);
            chip.setOnCheckedChangeListener((button, checked) -> {
                if (!checked) {
                    selected.remove(value);
                } else {
                    selected.add(value);
                    for (T other : values) {
                        if (other != value && (value == exclusive || other == exclusive)) {
                            chips.get(other).setChecked(false);
                        }
                    }
                }
                onChanged.run();
            });
        }
    }

    private static Chip addChip(ChipGroup group, Choice value, boolean checked) {
        Chip chip = (Chip) LayoutInflater.from(group.getContext())
                .inflate(R.layout.item_choice_chip, group, false);
        chip.setId(View.generateViewId());
        chip.setText(value.getLabelRes());
        chip.setChecked(checked);
        group.addView(chip);
        return chip;
    }
}
