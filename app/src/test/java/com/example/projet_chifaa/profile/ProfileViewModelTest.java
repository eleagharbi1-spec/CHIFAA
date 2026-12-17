package com.example.projet_chifaa.profile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Vérifie les règles du profil. */
public class ProfileViewModelTest {

    private final ProfileViewModel viewModel = new ProfileViewModel();

    @Test
    public void thereAre24Governorates() {
        assertEquals(24, Governorate.values().length);
    }

    @Test
    public void incompleteProfileCannotBeSaved() {
        viewModel.load(null);
        assertFalse(viewModel.hasUnsavedChanges());
        viewModel.ageBand = AgeBand.FROM_60;
        assertTrue(viewModel.hasUnsavedChanges());
        assertThrows(IllegalStateException.class, viewModel::save);
    }

    @Test
    public void goingBackToTheSavedAnswerIsNotAChange() {
        viewModel.load(new UserProfile(AgeBand.FROM_60, Governorate.SFAX,
                PreferredLanguage.DARIJA));
        viewModel.governorate = Governorate.GABES;
        assertTrue(viewModel.hasUnsavedChanges());
        viewModel.governorate = Governorate.SFAX;
        assertFalse(viewModel.hasUnsavedChanges());
        viewModel.governorate = Governorate.GABES;
        assertEquals(Governorate.GABES, viewModel.save().governorate);
        assertFalse(viewModel.hasUnsavedChanges());
    }
}
