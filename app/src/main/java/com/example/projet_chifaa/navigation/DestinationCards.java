package com.example.projet_chifaa.navigation;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.example.projet_chifaa.R;

import java.util.function.Consumer;

/** Cartes qui ouvrent un écran : accueil et espace santé. */
public final class DestinationCards {

    private DestinationCards() {
        // Classe utilitaire : pas d'instance.
    }

    public static void add(ViewGroup cards, Destination destination, Consumer<Destination> onTap) {
        View card = LayoutInflater.from(cards.getContext())
                .inflate(R.layout.item_destination, cards, false);
        ((ImageView) card.findViewById(R.id.image_icon)).setImageResource(destination.iconRes);
        ((TextView) card.findViewById(R.id.text_title)).setText(destination.titleRes);
        ((TextView) card.findViewById(R.id.text_description)).setText(destination.descriptionRes);
        card.setOnClickListener(v -> onTap.accept(destination));
        cards.addView(card);
    }
}
