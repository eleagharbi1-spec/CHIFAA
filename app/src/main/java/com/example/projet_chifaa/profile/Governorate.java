package com.example.projet_chifaa.profile;

import androidx.annotation.StringRes;

import com.example.projet_chifaa.R;
import com.example.projet_chifaa.ui.Choice;

/** Les 24 gouvernorats, dans l'ordre des codes ISO 3166-2:TN. */
public enum Governorate implements Choice {
    TUNIS(R.string.governorate_tunis),
    ARIANA(R.string.governorate_ariana),
    BEN_AROUS(R.string.governorate_ben_arous),
    MANOUBA(R.string.governorate_manouba),
    NABEUL(R.string.governorate_nabeul),
    ZAGHOUAN(R.string.governorate_zaghouan),
    BIZERTE(R.string.governorate_bizerte),
    BEJA(R.string.governorate_beja),
    JENDOUBA(R.string.governorate_jendouba),
    KEF(R.string.governorate_kef),
    SILIANA(R.string.governorate_siliana),
    KAIROUAN(R.string.governorate_kairouan),
    KASSERINE(R.string.governorate_kasserine),
    SIDI_BOUZID(R.string.governorate_sidi_bouzid),
    SOUSSE(R.string.governorate_sousse),
    MONASTIR(R.string.governorate_monastir),
    MAHDIA(R.string.governorate_mahdia),
    SFAX(R.string.governorate_sfax),
    GAFSA(R.string.governorate_gafsa),
    TOZEUR(R.string.governorate_tozeur),
    KEBILI(R.string.governorate_kebili),
    GABES(R.string.governorate_gabes),
    MEDENINE(R.string.governorate_medenine),
    TATAOUINE(R.string.governorate_tataouine);

    @StringRes
    private final int labelRes;

    Governorate(@StringRes int labelRes) {
        this.labelRes = labelRes;
    }

    @Override
    public int getLabelRes() {
        return labelRes;
    }
}
