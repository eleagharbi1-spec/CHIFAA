package com.example.projet_chifaa.library;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.navigation.AppLanguage;
import com.example.projet_chifaa.navigation.Destination;
import com.example.projet_chifaa.navigation.DetailActivity;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;

import java.util.List;

/** Cartes de fiches : bibliothèque et fertilité. */
public final class SheetCards {

    private SheetCards() {
        // Classe utilitaire : pas d'instance.
    }

    /** Remplace les cartes affichées. */
    public static void show(ViewGroup list, List<Sheet> sheets) {
        Context context = list.getContext();
        DemoAccount account = DemoSession.getAccount();
        list.removeAllViews();
        for (Sheet sheet : sheets) {
            View card = LayoutInflater.from(context).inflate(R.layout.item_sheet, list, false);
            ((TextView) card.findViewById(R.id.text_sheet_title)).setText(sheet.title);
            ((TextView) card.findViewById(R.id.text_sheet_info)).setText(
                    context.getString(R.string.sheet_info,
                            context.getString(sheet.topic.getLabelRes()),
                            context.getString(sheet.language.getLabelRes())));
            boolean offline = account != null && account.openedSheets.contains(sheet.id);
            card.findViewById(R.id.text_sheet_offline)
                    .setVisibility(offline ? View.VISIBLE : View.GONE);
            card.setOnClickListener(v ->
                    DetailActivity.open(context, Destination.SHEET, sheet.id));
            list.addView(card);
        }
    }

    /** Langue des fiches qui correspond à la langue de l'interface. */
    public static SheetLanguage interfaceLanguage(Context context) {
        return AppLanguage.isArabic(context)
                ? SheetLanguage.STANDARD_ARABIC : SheetLanguage.FRENCH;
    }
}
