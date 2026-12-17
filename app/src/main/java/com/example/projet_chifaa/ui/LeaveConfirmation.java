package com.example.projet_chifaa.ui;

import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;

import com.example.projet_chifaa.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Demande confirmation avant de quitter un écran modifié. À activer avec setEnabled(true). */
public final class LeaveConfirmation extends OnBackPressedCallback {

    private final Fragment fragment;

    private LeaveConfirmation(Fragment fragment) {
        super(false);
        this.fragment = fragment;
    }

    /** À appeler dans onViewCreated. */
    public static LeaveConfirmation attachTo(Fragment fragment) {
        LeaveConfirmation confirmation = new LeaveConfirmation(fragment);
        fragment.requireActivity().getOnBackPressedDispatcher()
                .addCallback(fragment.getViewLifecycleOwner(), confirmation);
        return confirmation;
    }

    @Override
    public void handleOnBackPressed() {
        new MaterialAlertDialogBuilder(fragment.requireContext())
                .setTitle(R.string.unsaved_title)
                .setMessage(R.string.unsaved_message)
                .setPositiveButton(R.string.action_keep_editing, null)
                .setNegativeButton(R.string.action_leave_without_saving,
                        (dialog, which) -> fragment.requireActivity().finish())
                .show();
    }
}
