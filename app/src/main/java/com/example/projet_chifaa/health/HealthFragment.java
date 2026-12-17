package com.example.projet_chifaa.health;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.navigation.Destination;
import com.example.projet_chifaa.navigation.DestinationCards;
import com.example.projet_chifaa.navigation.DetailActivity;

/** M3 : entrée de l'espace santé. Accessible seulement avec le consentement santé. */
public class HealthFragment extends Fragment {

    public HealthFragment() {
        super(R.layout.fragment_health);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ViewGroup cards = view.findViewById(R.id.health_cards);
        for (Destination destination : new Destination[]{Destination.CARE_JOURNEY,
                Destination.CHECKIN, Destination.CHECKIN_HISTORY, Destination.FERTILITY}) {
            DestinationCards.add(cards, destination,
                    tapped -> DetailActivity.open(requireActivity(), tapped));
        }
    }
}
