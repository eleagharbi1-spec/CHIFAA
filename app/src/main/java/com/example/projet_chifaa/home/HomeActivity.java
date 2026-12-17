package com.example.projet_chifaa.home;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.IdRes;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.projet_chifaa.MainActivity;
import com.example.projet_chifaa.R;
import com.example.projet_chifaa.navigation.AppLanguage;
import com.example.projet_chifaa.navigation.Destination;
import com.example.projet_chifaa.navigation.DetailActivity;
import com.example.projet_chifaa.navigation.ScreenInsets;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/** Espace principal : un onglet par module, plus le menu du haut. */
public class HomeActivity extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private BottomNavigationView tabs;
    private OnBackPressedCallback backToHomeTab;

    /** Ouvre l'espace principal et oublie les écrans précédents. */
    public static void open(Context context) {
        openAlone(context, HomeActivity.class);
    }

    /** Retour à l'écran de bienvenue, sans historique. */
    public static void openWelcome(Context context) {
        openAlone(context, MainActivity.class);
    }

    private static void openAlone(Context context, Class<?> activity) {
        context.startActivity(new Intent(context, activity)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        DemoAccount account = DemoSession.getAccount();
        if (account == null) {
            // Android a fermé l'application en arrière-plan : le compte fictif est oublié.
            openWelcome(this);
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_home);
        ScreenInsets.applyExceptBottom(findViewById(R.id.home_root));

        toolbar = findViewById(R.id.toolbar);
        toolbar.setOnMenuItemClickListener(this::onMenuItem);

        tabs = findViewById(R.id.bottom_navigation);
        tabs.getMenu().findItem(R.id.nav_health)
                .setVisible(Destination.HEALTH.isAllowed(account));
        tabs.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });
        // Rappuyer sur l'onglet affiché ne recharge pas l'écran.
        tabs.setOnItemReselectedListener(item -> {
        });

        // Depuis un autre onglet, « retour » ramène d'abord à l'accueil.
        backToHomeTab = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                tabs.setSelectedItemId(R.id.nav_home);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backToHomeTab);

        if (savedInstanceState == null) {
            showTab(R.id.nav_home);
        }
    }

    @Override
    protected void onPostCreate(@Nullable Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        if (tabs != null) {
            // Après une rotation, l'onglet sélectionné vient d'être restauré.
            updateBars(tabs.getSelectedItemId());
        }
    }

    /** Ouvre un module : dans son onglet s'il en a un, sinon par-dessus l'accueil. */
    void openModule(Destination destination) {
        if (destination.tabId != 0) {
            tabs.setSelectedItemId(destination.tabId);
        } else {
            DetailActivity.open(this, destination);
        }
    }

    private void showTab(@IdRes int tabId) {
        Destination destination = Destination.fromTab(tabId);
        getSupportFragmentManager().beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.fragment_container,
                        destination == null ? new HomeFragment() : destination.createFragment())
                .commit();
        updateBars(tabId);
    }

    private void updateBars(@IdRes int tabId) {
        Destination destination = Destination.fromTab(tabId);
        toolbar.setTitle(destination == null ? R.string.app_name : destination.titleRes);
        backToHomeTab.setEnabled(destination != null);
    }

    private boolean onMenuItem(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_profile) {
            openModule(Destination.PROFILE);
        } else if (id == R.id.action_my_data) {
            openModule(Destination.MY_DATA);
        } else if (id == R.id.action_about) {
            openModule(Destination.ABOUT);
        } else if (id == R.id.action_language) {
            AppLanguage.toggle(this);
        } else if (id == R.id.action_logout) {
            DemoSession.close();
            openWelcome(this);
        } else {
            return false;
        }
        return true;
    }
}
