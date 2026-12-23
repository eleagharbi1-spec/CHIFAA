package tn.chifaa.api.user;

import tn.chifaa.api.error.ApiException;

/** Les trois finalités demandées dans l'application, et leur valeur dans consents.consent_purpose. */
public enum ConsentPurpose {
    SERVICE("Service use"),
    HEALTH("Health data"),
    SURVEY("Survey");

    public final String dbValue;

    ConsentPurpose(String dbValue) {
        this.dbValue = dbValue;
    }

    /** Lit « service », « health » ou « survey » dans une URL. */
    public static ConsentPurpose fromPath(String value) {
        for (ConsentPurpose purpose : values()) {
            if (purpose.name().equalsIgnoreCase(value)) {
                return purpose;
            }
        }
        throw ApiException.notFound("Finalité");
    }
}
