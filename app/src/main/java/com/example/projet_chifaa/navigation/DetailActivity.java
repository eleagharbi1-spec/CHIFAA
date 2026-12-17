package com.example.projet_chifaa.navigation;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.home.HomeActivity;
import com.example.projet_chifaa.session.DemoSession;
import com.google.android.material.appbar.MaterialToolbar;

/** Affiche un module qui n'a pas d'onglet : profil, mes données, espace équipe. */
public class DetailActivity extends AppCompatActivity {

    /** Argument du fragment : identifiant de l'élément à afficher, s'il y en a un. */
    public static final String ARG_ITEM_ID = "item_id";

    private static final String EXTRA_DESTINATION = "destination";

    public static void open(Context context, Destination destination) {
        open(context, destination, null);
    }

    public static void open(Context context, Destination destination, @Nullable String itemId) {
        Intent intent = new Intent(context, DetailActivity.class)
                .putExtra(EXTRA_DESTINATION, destination.name())
                .putExtra(ARG_ITEM_ID, itemId);
        if (!(context instanceof DetailActivity)) {
            // Un double appui n'ouvre pas deux fois l'écran.
            intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Destination destination =
                Destination.valueOf(getIntent().getStringExtra(EXTRA_DESTINATION));
        if (!destination.isAllowed(DemoSession.getAccount())) {
            // Compte oublié (Android a fermé l'application) ou consentement absent.
            HomeActivity.openWelcome(this);
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_detail);
        ScreenInsets.applyAll(findViewById(R.id.detail_root));

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(destination.titleRes);
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        if (savedInstanceState == null) {
            Fragment fragment = destination.createFragment();
            String itemId = getIntent().getStringExtra(ARG_ITEM_ID);
            if (itemId != null) {
                Bundle args = new Bundle();
                args.putString(ARG_ITEM_ID, itemId);
                fragment.setArguments(args);
            }
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, fragment)
                    .commit();
        }
    }
}
