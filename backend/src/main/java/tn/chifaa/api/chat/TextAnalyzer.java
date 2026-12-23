package tn.chifaa.api.chat;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Analyse simple d'un message, sans intelligence artificielle (version de base de M5).
 *
 * <p>Le texte est ramené à une forme normale : minuscules, sans accents ni signes
 * diacritiques, ponctuation remplacée par des espaces. Les mots-clés sont cherchés
 * comme mots entiers : « mg » ne se trouve pas dans « migraine ».</p>
 */
public final class TextAnalyzer {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NOT_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern ARABIC = Pattern.compile("\\p{IsArabic}");
    private static final Pattern LATIN = Pattern.compile("\\p{IsLatin}");

    /** Mots fréquents en darija tunisienne, absents de l'arabe standard. */
    private static final Set<String> DARIJA_MARKERS = normalizedSet(
            "برشا", "شنوة", "شنية", "كيفاش", "علاش", "نحب", "باش", "توا", "ياسر", "فما", "موش",
            "برشة", "نجم", "تنجم", "شكون", "وقتاش", "قداش", "chnowa", "barcha", "nheb", "kifech",
            "3lech", "famma", "mouch", "behi", "ya3tik", "taw", "9adech", "nejem", "chkoun");

    /** Mots trop courants pour servir à chercher une fiche. */
    private static final Set<String> STOP_WORDS = normalizedSet(
            "avec", "pour", "dans", "mais", "comme", "plus", "moins", "sont", "suis", "etre", "avoir",
            "quoi", "quel", "quelle", "quels", "quelles", "comment", "pourquoi", "est", "que", "qui",
            "une", "des", "les", "aux", "ces", "mes", "mon", "vos", "votre", "nous", "vous", "elle",
            "cette", "faire", "peux", "peut", "dois", "doit", "bonjour", "merci", "aussi", "tres",
            "في", "من", "على", "إلى", "الى", "عن", "هل", "ما", "ماذا", "كيف", "لماذا", "هذا", "هذه");

    private TextAnalyzer() {
    }

    /** Les listes passent par la même normalisation que les messages. */
    private static Set<String> normalizedSet(String... words) {
        Set<String> set = new java.util.HashSet<>();
        for (String word : words) {
            set.add(normalize(word));
        }
        return Set.copyOf(set);
    }

    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        String plain = MARKS.matcher(decomposed).replaceAll("")
                .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ة', 'ه').replace('ى', 'ي');
        return NOT_WORD.matcher(plain).replaceAll(" ").trim();
    }

    /** Vrai si l'un des mots-clés figure dans le texte, comme mot ou suite de mots entiers. */
    public static boolean containsAny(String text, List<String> keywords) {
        String padded = " " + normalize(text) + " ";
        for (String keyword : keywords) {
            String k = normalize(keyword);
            if (!k.isEmpty() && padded.contains(" " + k + " ")) {
                return true;
            }
        }
        return false;
    }

    /** Langue détectée, avec les valeurs de messages.detected_language. */
    public static String detectLanguage(String text) {
        boolean arabic = ARABIC.matcher(text).find();
        boolean latin = LATIN.matcher(text).find();
        if (arabic && latin) {
            return "Mixed";
        }
        boolean darija = Arrays.stream(normalize(text).split(" ")).anyMatch(DARIJA_MARKERS::contains);
        if (arabic) {
            return darija ? "Darija" : "MSA";
        }
        if (latin) {
            return darija ? "Darija" : "French";
        }
        return null;
    }

    /** Mots utiles pour chercher une fiche : au moins 3 lettres, sans les mots courants. */
    public static List<String> searchWords(String text) {
        Set<String> words = new LinkedHashSet<>();
        for (String word : normalize(text).split(" ")) {
            if (word.length() >= 3 && !STOP_WORDS.contains(word)) {
                words.add(word);
            }
        }
        return words.stream().limit(12).toList();
    }
}
