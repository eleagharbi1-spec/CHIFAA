package com.example.projet_chifaa.library;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;

import com.example.projet_chifaa.ui.TextSearch;

import java.util.List;
import java.util.stream.Collectors;

/** Recherche et filtres. Ils restent en place quand on change d'onglet. */
public class LibraryViewModel extends ViewModel {

    String query = "";
    /** null = tous les sujets. */
    @Nullable
    SheetTopic topic;
    /** null = toutes les langues. */
    @Nullable
    private SheetLanguage language;
    private boolean languageChosen;

    /** Sans choix de l'utilisatrice, on propose les fiches dans la langue de l'interface. */
    void suggestLanguage(SheetLanguage interfaceLanguage) {
        if (!languageChosen) {
            language = interfaceLanguage;
        }
    }

    @Nullable
    SheetLanguage getLanguage() {
        return language;
    }

    void chooseLanguage(@Nullable SheetLanguage language) {
        this.language = language;
        languageChosen = true;
    }

    void clear() {
        query = "";
        topic = null;
        chooseLanguage(null);
    }

    List<Sheet> filter(List<Sheet> sheets) {
        return sheets.stream()
                .filter(sheet -> topic == null || sheet.topic == topic)
                .filter(sheet -> language == null || sheet.language == language)
                .filter(sheet -> TextSearch.matches(query, sheet.title + " " + sheet.text))
                .collect(Collectors.toList());
    }
}
