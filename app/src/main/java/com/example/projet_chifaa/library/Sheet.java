package com.example.projet_chifaa.library;

import java.time.LocalDate;

/** Fiche d'information. Toutes les fiches de la démonstration sont fictives. */
public class Sheet {
    public final String id;
    public final SheetLanguage language;
    public final SheetTopic topic;
    public final String title;
    public final String text;
    public final String source;
    public final EvidenceLevel evidence;
    public final String version;
    /** Code du relecteur clinique, jamais son nom. */
    public final String reviewerCode;
    public final SheetStatus status;
    public final LocalDate reviewDate;
    public final LocalDate expiryDate;

    Sheet(String id, SheetLanguage language, SheetTopic topic, String title, String text,
          String source, EvidenceLevel evidence, String version, String reviewerCode,
          SheetStatus status, LocalDate reviewDate, LocalDate expiryDate) {
        this.id = id;
        this.language = language;
        this.topic = topic;
        this.title = title;
        this.text = text;
        this.source = source;
        this.evidence = evidence;
        this.version = version;
        this.reviewerCode = reviewerCode;
        this.status = status;
        this.reviewDate = reviewDate;
        this.expiryDate = expiryDate;
    }

    /** Visible seulement si elle est approuvée et pas encore expirée. */
    boolean isVisible(LocalDate today) {
        return status == SheetStatus.APPROVED && expiryDate.isAfter(today);
    }
}
