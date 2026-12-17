package com.example.projet_chifaa.profile;

/** Profil enregistré : toujours complet, et sans nom ni numéro de téléphone. */
public class UserProfile {
    public final AgeBand ageBand;
    public final Governorate governorate;
    public final PreferredLanguage preferredLanguage;

    public UserProfile(AgeBand ageBand, Governorate governorate,
                       PreferredLanguage preferredLanguage) {
        this.ageBand = ageBand;
        this.governorate = governorate;
        this.preferredLanguage = preferredLanguage;
    }
}
