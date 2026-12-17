package com.example.projet_chifaa.library;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.navigation.DetailActivity;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;
import com.example.projet_chifaa.ui.Dates;

/** Fiche détaillée : texte, source, dates de revue et niveau de preuve. */
public class SheetFragment extends Fragment {

    public SheetFragment() {
        super(R.layout.fragment_sheet);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Sheet sheet = DemoLibrary.findVisible(
                requireArguments().getString(DetailActivity.ARG_ITEM_ID, ""));
        DemoAccount account = DemoSession.getAccount();
        if (sheet == null || account == null) {
            requireActivity().finish(); // Fiche retirée ou expirée entre-temps.
            return;
        }
        // Une fiche ouverte une fois reste lisible hors ligne (simulé : tout est dans le code).
        account.openedSheets.add(sheet.id);

        // Le texte suit le sens de SA langue, même si l'interface est dans l'autre.
        view.findViewById(R.id.sheet_content).setLayoutDirection(
                sheet.language == SheetLanguage.FRENCH
                        ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        setText(view, R.id.text_title, sheet.title);
        setText(view, R.id.text_body, sheet.text);

        setText(view, R.id.text_info, getString(R.string.sheet_info,
                getString(sheet.topic.getLabelRes()), getString(sheet.language.getLabelRes())));
        setText(view, R.id.text_source, sheet.source);
        setText(view, R.id.text_review_date, Dates.full(requireContext(), sheet.reviewDate));
        setText(view, R.id.text_expiry_date, Dates.full(requireContext(), sheet.expiryDate));
        setText(view, R.id.text_evidence, getString(sheet.evidence.getLabelRes()));
        setText(view, R.id.text_reference, getString(R.string.sheet_reference,
                sheet.id, sheet.version, sheet.reviewerCode));
    }

    private static void setText(View root, @IdRes int id, String text) {
        ((TextView) root.findViewById(id)).setText(text);
    }
}
