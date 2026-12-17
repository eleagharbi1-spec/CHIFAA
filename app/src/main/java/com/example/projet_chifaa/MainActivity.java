package com.example.projet_chifaa;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.IdRes;
import androidx.appcompat.app.AppCompatActivity;

import com.example.projet_chifaa.home.HomeActivity;
import com.example.projet_chifaa.navigation.AppLanguage;
import com.example.projet_chifaa.navigation.Destination;
import com.example.projet_chifaa.navigation.DetailActivity;
import com.example.projet_chifaa.navigation.ScreenInsets;
import com.example.projet_chifaa.registration.RegistrationActivity;
import com.example.projet_chifaa.session.DemoSession;

/** Écran de bienvenue : inscription, connexion, langue et espace équipe. */
public class MainActivity extends AppCompatActivity {

    /** Vrai pendant l'ouverture d'un autre écran, pour ignorer un double appui. */
    private boolean openingScreen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ScreenInsets.applyAll(findViewById(R.id.main));

        onTap(R.id.button_create_account, () -> RegistrationActivity.openRegistration(this));
        onTap(R.id.button_login, () -> RegistrationActivity.openLogin(this));
        onTap(R.id.button_about, () -> DetailActivity.open(this, Destination.ABOUT));
        onTap(R.id.button_staff, () -> DetailActivity.open(this, Destination.STAFF));
        findViewById(R.id.button_language).setOnClickListener(v -> AppLanguage.toggle(this));
    }

    private void onTap(@IdRes int buttonId, Runnable action) {
        findViewById(buttonId).setOnClickListener(v -> {
            if (!openingScreen) {
                openingScreen = true;
                action.run();
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Déjà connectée : on va directement à l'espace principal.
        if (DemoSession.getAccount() != null) {
            HomeActivity.open(this);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        openingScreen = false;
    }
}
