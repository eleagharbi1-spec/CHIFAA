package com.example.projet_chifaa.library;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.ChoiceChips;

import java.util.List;

/** M4 : fiches approuvées, avec recherche et filtres par sujet et par langue. */
public class LibraryFragment extends Fragment {

    private LibraryViewModel viewModel;

    public LibraryFragment() {
        super(R.layout.fragment_library);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(LibraryViewModel.class);
        viewModel.suggestLanguage(SheetCards.interfaceLanguage(requireContext()));

        EditText searchInput = view.findViewById(R.id.input_search);
        searchInput.setText(viewModel.query);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                viewModel.query = s.toString();
                showResults();
            }
        });
        showFilters();
        view.findViewById(R.id.button_clear_filters).setOnClickListener(v -> {
            viewModel.clear();
            showFilters();
            searchInput.setText(""); // Met aussi la liste à jour.
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        // Ici plutôt que dans onViewCreated : une fiche a pu être lue entre-temps.
        showResults();
    }

    private void showFilters() {
        View view = requireView();
        ChoiceChips.fillFilter(view.findViewById(R.id.group_topic), R.string.filter_all_topics,
                SheetTopic.values(), viewModel.topic, topic -> {
                    viewModel.topic = topic;
                    showResults();
                });
        ChoiceChips.fillFilter(view.findViewById(R.id.group_language),
                R.string.filter_all_languages, SheetLanguage.values(), viewModel.getLanguage(),
                language -> {
                    viewModel.chooseLanguage(language);
                    showResults();
                });
    }

    private void showResults() {
        View view = requireView();
        List<Sheet> sheets = viewModel.filter(DemoLibrary.getVisible());
        SheetCards.show(view.findViewById(R.id.list_sheets), sheets);

        boolean empty = sheets.isEmpty();
        view.findViewById(R.id.button_clear_filters)
                .setVisibility(empty ? View.VISIBLE : View.GONE);
        ((TextView) view.findViewById(R.id.text_result_count)).setText(empty
                ? getString(R.string.library_empty)
                : getResources().getQuantityString(
                        R.plurals.sheet_count, sheets.size(), sheets.size()));
    }
}
