package com.example.projet_chifaa.navigation;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;

/** Écran provisoire d'un module qui n'est pas encore fait. */
public class ComingSoonFragment extends Fragment {

    private static final String ARG_DESTINATION = "destination";

    public ComingSoonFragment() {
        super(R.layout.fragment_coming_soon);
    }

    static ComingSoonFragment newInstance(Destination destination) {
        Bundle args = new Bundle();
        args.putString(ARG_DESTINATION, destination.name());
        ComingSoonFragment fragment = new ComingSoonFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Destination destination =
                Destination.valueOf(requireArguments().getString(ARG_DESTINATION));
        ((ImageView) view.findViewById(R.id.image_coming_soon))
                .setImageResource(destination.iconRes);
        ((TextView) view.findViewById(R.id.text_coming_soon_title)).setText(destination.titleRes);
        ((TextView) view.findViewById(R.id.text_coming_soon_message))
                .setText(getString(R.string.coming_soon, destination.moduleCode));
    }
}
