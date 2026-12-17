package com.example.projet_chifaa.health;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.navigation.Destination;
import com.example.projet_chifaa.navigation.DetailActivity;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;
import com.example.projet_chifaa.ui.Dates;

import java.util.List;
import java.util.stream.Collectors;

/** Historique des bilans : un graphique des derniers bilans, puis la liste complète. */
public class CheckinHistoryFragment extends Fragment {

    /** Au-delà, les dates ne tiendraient plus sous les colonnes. */
    private static final int CHART_SIZE = 6;

    public CheckinHistoryFragment() {
        super(R.layout.fragment_checkin_history);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.findViewById(R.id.button_first_checkin).setOnClickListener(v ->
                DetailActivity.open(requireActivity(), Destination.CHECKIN));
    }

    @Override
    public void onStart() {
        super.onStart();
        // Ici plutôt que dans onViewCreated : un bilan a pu être ajouté entre-temps.
        DemoAccount account = DemoSession.getAccount();
        if (account != null) {
            show(account.getHealth().getCheckins());
        }
    }

    private void show(List<Checkin> checkins) {
        View view = requireView();
        boolean empty = checkins.isEmpty();
        view.findViewById(R.id.history_empty).setVisibility(empty ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.history_content).setVisibility(empty ? View.GONE : View.VISIBLE);

        showChart(view.findViewById(R.id.chart), checkins.subList(
                Math.max(0, checkins.size() - CHART_SIZE), checkins.size()));

        ViewGroup list = view.findViewById(R.id.list_checkins);
        list.removeAllViews();
        for (int i = checkins.size() - 1; i >= 0; i--) {
            addToList(list, checkins.get(i));
        }
    }

    /** Colonnes du plus ancien au plus récent ; l'ordre s'inverse tout seul en arabe. */
    private void showChart(ViewGroup chart, List<Checkin> checkins) {
        chart.removeAllViews();
        int barHeight = getResources().getDimensionPixelSize(R.dimen.chart_height);
        int max = 1;
        for (Checkin checkin : checkins) {
            max = Math.max(max, checkin.effects.size());
        }
        for (Checkin checkin : checkins) {
            View column = LayoutInflater.from(chart.getContext())
                    .inflate(R.layout.item_chart_column, chart, false);
            int count = checkin.effects.size();
            ((TextView) column.findViewById(R.id.text_value)).setText(
                    getString(R.string.number, count));
            ((TextView) column.findViewById(R.id.text_date)).setText(
                    Dates.dayAndMonth(requireContext(), checkin.date));
            View bar = column.findViewById(R.id.bar);
            bar.getLayoutParams().height = barHeight * count / max;
            // Une colonne se lit d'un seul coup : « 17 décembre 2026 : 3 effets ».
            column.setContentDescription(getString(R.string.history_point,
                    Dates.full(requireContext(), checkin.date), countText(checkin)));
            chart.addView(column);
        }
    }

    private void addToList(ViewGroup list, Checkin checkin) {
        View item = LayoutInflater.from(list.getContext())
                .inflate(R.layout.item_checkin, list, false);
        ((TextView) item.findViewById(R.id.text_date)).setText(
                Dates.full(requireContext(), checkin.date));
        ((TextView) item.findViewById(R.id.text_count)).setText(countText(checkin));
        TextView effects = item.findViewById(R.id.text_effects);
        effects.setVisibility(checkin.effects.isEmpty() ? View.GONE : View.VISIBLE);
        effects.setText(checkin.effects.stream()
                .map(effect -> getString(effect.getLabelRes()))
                .collect(Collectors.joining(getString(R.string.list_separator))));
        list.addView(item);
    }

    private String countText(Checkin checkin) {
        int count = checkin.effects.size();
        return count == 0 ? getString(R.string.no_effect)
                : getResources().getQuantityString(R.plurals.effect_count, count, count);
    }
}
