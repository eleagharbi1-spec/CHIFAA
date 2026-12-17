package com.example.projet_chifaa.health;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.session.DemoAccount;
import com.example.projet_chifaa.session.DemoSession;
import com.example.projet_chifaa.ui.Dates;
import com.example.projet_chifaa.ui.LeaveConfirmation;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Nouveau bilan : une date et les effets ressentis. */
public class CheckinFragment extends Fragment {

    private static final String DATE_PICKER_TAG = "checkin_date_picker";

    private CheckinViewModel viewModel;
    private TextView dateInput;
    private LeaveConfirmation confirmBeforeLeaving;

    public CheckinFragment() {
        super(R.layout.fragment_checkin);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        DemoAccount account = DemoSession.getAccount();
        if (account == null) {
            return; // L'activité est en train de revenir à l'écran de bienvenue.
        }
        viewModel = new ViewModelProvider(this).get(CheckinViewModel.class);
        confirmBeforeLeaving = LeaveConfirmation.attachTo(this);
        dateInput = view.findViewById(R.id.input_checkin_date);
        dateInput.setOnClickListener(v -> openDatePicker());

        ViewGroup list = view.findViewById(R.id.list_effects);
        for (SideEffect effect : SideEffect.values()) {
            addEffect(list, effect);
        }

        view.findViewById(R.id.button_save_checkin).setOnClickListener(v -> {
            if (requireActivity().isFinishing()) {
                return; // Double appui : le bilan est déjà enregistré.
            }
            account.getHealth().addCheckin(new Checkin(viewModel.date, viewModel.effects));
            Toast.makeText(requireContext(), R.string.checkin_saved, Toast.LENGTH_LONG).show();
            requireActivity().finish();
        });

        // Après une rotation, le calendrier est recréé par Android : on le rebranche.
        Fragment existing = getChildFragmentManager().findFragmentByTag(DATE_PICKER_TAG);
        if (existing instanceof MaterialDatePicker) {
            @SuppressWarnings("unchecked")
            MaterialDatePicker<Long> picker = (MaterialDatePicker<Long>) existing;
            listenToDatePicker(picker);
        }
        onChanged();
    }

    private void addEffect(ViewGroup list, SideEffect effect) {
        CheckBox box = (CheckBox) LayoutInflater.from(list.getContext())
                .inflate(R.layout.item_checkbox, list, false);
        box.setText(effect.getLabelRes());
        box.setChecked(viewModel.effects.contains(effect));
        box.setOnCheckedChangeListener((button, checked) -> {
            if (checked) {
                viewModel.effects.add(effect);
            } else {
                viewModel.effects.remove(effect);
            }
            onChanged();
        });
        list.addView(box);
    }

    private void openDatePicker() {
        if (getChildFragmentManager().findFragmentByTag(DATE_PICKER_TAG) != null) {
            return; // Déjà ouvert (double appui).
        }
        // Un bilan décrit ce qui a été ressenti : pas de date future.
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.label_checkin_date)
                .setSelection(viewModel.date.atStartOfDay(ZoneOffset.UTC)
                        .toInstant().toEpochMilli())
                .setCalendarConstraints(new CalendarConstraints.Builder()
                        .setEnd(MaterialDatePicker.todayInUtcMilliseconds())
                        .setValidator(DateValidatorPointBackward.now())
                        .build())
                .build();
        listenToDatePicker(picker);
        picker.showNow(getChildFragmentManager(), DATE_PICKER_TAG);
    }

    private void listenToDatePicker(MaterialDatePicker<Long> picker) {
        picker.addOnPositiveButtonClickListener(millis -> {
            // Le calendrier travaille en UTC : il faut convertir en UTC pour garder le bon jour.
            viewModel.date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate();
            onChanged();
        });
    }

    private void onChanged() {
        dateInput.setText(Dates.full(requireContext(), viewModel.date));
        confirmBeforeLeaving.setEnabled(!viewModel.effects.isEmpty()
                || !viewModel.date.equals(LocalDate.now()));
    }
}
