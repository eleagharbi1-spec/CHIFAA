package com.example.projet_chifaa.library;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Vérifie ce que la bibliothèque montre, et surtout ce qu'elle cache. */
public class LibraryTest {

    private final LibraryViewModel viewModel = new LibraryViewModel();

    private int count() {
        return viewModel.filter(DemoLibrary.getVisible()).size();
    }

    @Test
    public void draftExpiredAndRetiredSheetsAreHidden() {
        assertEquals(12, DemoLibrary.getVisible().size());
        assertTrue(DemoLibrary.getVisible().stream()
                .noneMatch(s -> s.title.contains("démonstration")));
        assertNull(DemoLibrary.findVisible("KB-0013"));
        assertNull(DemoLibrary.findVisible("KB-0014"));
        assertNull(DemoLibrary.findVisible("KB-0015"));
    }

    @Test
    public void filtersCombine() {
        viewModel.topic = SheetTopic.FERTILITY;
        assertEquals(3, count());
        viewModel.chooseLanguage(SheetLanguage.STANDARD_ARABIC);
        assertEquals(1, count());
        viewModel.clear();
        assertEquals(12, count());
    }

    @Test
    public void searchIgnoresAccentsAndArabicVowels() {
        viewModel.query = "EMOTIONS colere";
        assertEquals(1, count());
        viewModel.query = "الخصوبه";
        assertEquals(1, count());
        viewModel.query = "introuvable";
        assertEquals(0, count());
    }

    @Test
    public void interfaceLanguageNeverReplacesTheUsersChoice() {
        viewModel.suggestLanguage(SheetLanguage.FRENCH);
        viewModel.suggestLanguage(SheetLanguage.STANDARD_ARABIC);
        assertEquals(SheetLanguage.STANDARD_ARABIC, viewModel.getLanguage());
        viewModel.chooseLanguage(null);
        viewModel.suggestLanguage(SheetLanguage.FRENCH);
        assertNull(viewModel.getLanguage());
    }
}
