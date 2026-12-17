package com.example.projet_chifaa.home;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.navigation.Destination;
import com.example.projet_chifaa.navigation.DestinationCards;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;

/** Accueil : salutation et une carte par module. */
public class HomeFragment extends Fragment {

    public HomeFragment() {
        super(R.layout.fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        DemoAccount account = DemoSession.getAccount();
        if (account == null) {
            return; // L'activité est en train de revenir à l'écran de bienvenue.
        }

        ((TextView) view.findViewById(R.id.text_greeting)).setText(account.nickname.isEmpty()
                ? getString(R.string.home_greeting)
                : getString(R.string.home_greeting_name, account.nickname));

        ViewGroup cards = view.findViewById(R.id.home_cards);
        for (Destination destination : Destination.values()) {
            if (destination.onHome && destination.isAllowed(account)) {
                DestinationCards.add(cards, destination,
                        ((HomeActivity) requireActivity())::openModule);
            }
        }
    }
}
