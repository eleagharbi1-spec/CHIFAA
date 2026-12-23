package tn.chifaa.api.security;

/** Les rôles du cahier des charges (section 2). Le nom sert d'autorité Spring : ROLE_xxx. */
public enum Role {
    USER(null),
    DATA_STEWARD("Data steward"),
    CLINICAL_REVIEWER("Clinical reviewer"),
    SAFETY_REVIEWER("Safety reviewer"),
    CONTENT_TEAM("Content team"),
    ADMIN("Admin");

    /** Valeur de staff.role dans la base, null pour une utilisatrice. */
    public final String dbValue;

    Role(String dbValue) {
        this.dbValue = dbValue;
    }

    public static Role fromDb(String value) {
        for (Role role : values()) {
            if (role.dbValue != null && role.dbValue.equals(value)) {
                return role;
            }
        }
        throw new IllegalArgumentException("Rôle inconnu");
    }
}
