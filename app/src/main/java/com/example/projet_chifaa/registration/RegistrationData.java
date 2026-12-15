package com.example.projet_chifaa.registration;

import java.time.LocalDate;

/**
 * Données du formulaire, une fois validées.
 *
 * <p>Le mot de passe n'y figure volontairement pas : il ne doit pas circuler
 * dans l'application. Aucune donnée médicale n'est demandée.</p>
 */
public class RegistrationData {
    public final String firstName;
    public final String lastName;
    public final String email;
    public final String phone;
    public final LocalDate birthDate;

    public RegistrationData(String firstName, String lastName, String email, String phone,
                            LocalDate birthDate) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.birthDate = birthDate;
    }
}
