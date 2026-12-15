package com.example.projet_chifaa;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.projet_chifaa.registration.RegistrationActivity;

/** Écran d'accueil : présente l'application et ouvre l'inscription. */
public class MainActivity extends AppCompatActivity {

    /** Vrai pendant l'ouverture de l'inscription, pour ignorer un double appui. */
    private boolean openingRegistration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.button_create_account).setOnClickListener(v -> {
            if (!openingRegistration) {
                openingRegistration = true;
                startActivity(new Intent(this, RegistrationActivity.class));
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        openingRegistration = false;
    }
}
