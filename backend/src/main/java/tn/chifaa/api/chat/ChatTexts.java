package tn.chifaa.api.chat;

/**
 * Réponses types du compagnon, en français et en arabe.
 *
 * <p>TEXTES PROVISOIRES : à faire relire par l'équipe CHIFAA et un relecteur clinique.
 * Aucun numéro d'aide n'est écrit ici : ils viennent de la configuration (help-resources).</p>
 */
final class ChatTexts {

    private ChatTexts() {
    }

    static boolean arabic(String language) {
        return "MSA".equals(language) || "Darija".equals(language);
    }

    static String distress(String language) {
        return arabic(language)
                ? "يبدو أنك تمرّين بوقت صعب جداً، ولستِ وحدك. يمكنك التحدث الآن مع شخص يستطيع مساعدتك: "
                  + "تجدين جهات المساعدة أسفل هذه الرسالة. وإذا كنتِ في خطر فوري، اتصلي بالإسعاف."
                : "Vous semblez traverser un moment très difficile, et vous n'êtes pas seule. Vous pouvez "
                  + "parler dès maintenant à quelqu'un qui peut vous aider : les contacts d'aide sont affichés "
                  + "sous ce message. Si vous êtes en danger immédiat, appelez les secours.";
    }

    static String medicalLimit(String language) {
        return arabic(language)
                ? "لا يمكنني تقديم تشخيص أو تحديد جرعة دواء. هذا السؤال يجب طرحه على فريقك الطبي، "
                  + "فهو الوحيد الذي يعرف وضعك."
                : "Je ne peux pas poser de diagnostic ni indiquer de posologie. Posez cette question à "
                  + "votre équipe soignante : elle seule connaît votre situation.";
    }

    static String noMatch(String language) {
        return arabic(language)
                ? "لم أجد بطاقة معلومات تجيب عن سؤالك. يمكنك البحث في دليل الخدمات للتحدث مع مختص."
                : "Je n'ai pas trouvé de fiche qui réponde à votre question. Vous pouvez consulter "
                  + "l'annuaire des services pour parler à un professionnel.";
    }

    static String answer(String language, String title, String excerpt) {
        return arabic(language)
                ? "حسب بطاقة « " + title + " » : " + excerpt
                : "D'après la fiche « " + title + " » : " + excerpt;
    }
}
