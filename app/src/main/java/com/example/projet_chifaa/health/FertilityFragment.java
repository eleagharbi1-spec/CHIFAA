package com.example.projet_chifaa.health;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.library.DemoLibrary;
import com.example.projet_chifaa.library.SheetCards;
import com.example.projet_chifaa.library.SheetLanguage;
import com.example.projet_chifaa.library.SheetTopic;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;
import com.example.projet_chifaa.ui.ChoiceChips;

import java.util.stream.Collectors;

/** Fertilité : les fiches ne sont proposées que si l'utilisatrice le souhaite. */
public class FertilityFragment extends Fragment {

    public FertilityFragment() {
        super(R.layout.fragment_fertility);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        DemoAccount account = DemoSession.getAccount();
        if (account == null) {
            return; // L'activité est en train de revenir à l'écran de bienvenue.
        }
        HealthRecord record = account.getHealth();

        // Une seule question : la réponse est gardée tout de suite, sans « Enregistrer ».
        ChoiceChips.fill(view.findViewById(R.id.group_fertility), FertilityInterest.values(),
                record.getFertilityInterest(), value -> {
                    record.setFertilityInterest(value);
                    showAnswer(value);
                });

        showAnswer(record.getFertilityInterest());
    }

    @Override
    public void onStart() {
        super.onStart();
        // Fiches de la bibliothèque sur ce sujet, dans la langue de l'interface.
        SheetLanguage language = SheetCards.interfaceLanguage(requireContext());
        SheetCards.show(requireView().findViewById(R.id.list_sheets),
                DemoLibrary.getVisible().stream()
                        .filter(s -> s.topic == SheetTopic.FERTILITY && s.language == language)
                        .collect(Collectors.toList()));
    }

    private void showAnswer(@Nullable FertilityInterest answer) {
        View view = requireView();
        boolean wanted = answer == FertilityInterest.YES;
        view.findViewById(R.id.fertility_sheets).setVisibility(wanted ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.text_fertility_respected).setVisibility(
                answer != null && !wanted ? View.VISIBLE : View.GONE);
    }
}
