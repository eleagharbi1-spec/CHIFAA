package tn.chifaa.api.chat;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextAnalyzerTest {

    @Test
    void keywordsIgnoreCaseAccentsAndPunctuation() {
        assertTrue(TextAnalyzer.containsAny("Je veux EN FINIR !", List.of("en finir")));
        assertTrue(TextAnalyzer.containsAny("Quelle posologie ?", List.of("Posologie")));
        assertTrue(TextAnalyzer.containsAny("Est-ce que j'ai un cancer ?", List.of("est ce que j ai un cancer")));
    }

    @Test
    void keywordsMatchWholeWordsOnly() {
        assertFalse(TextAnalyzer.containsAny("J'ai une migraine", List.of("mg")));
        assertTrue(TextAnalyzer.containsAny("500 mg par jour ?", List.of("mg")));
    }

    @Test
    void arabicKeywordsAreNormalizedToo() {
        // ة et ه, avec ou sans voyelles : même mot.
        assertTrue(TextAnalyzer.containsAny("نحب نعرف الجرعه", List.of("الجرعة")));
        assertTrue(TextAnalyzer.containsAny("ما عادش نحب نعيش", List.of("ما عادش نحب نعيش")));
    }

    @Test
    void languageDetection() {
        assertEquals("French", TextAnalyzer.detectLanguage("Bonjour, je suis fatiguée"));
        assertEquals("MSA", TextAnalyzer.detectLanguage("أشعر بالتعب الشديد"));
        assertEquals("Darija", TextAnalyzer.detectLanguage("نحس روحي تعبانة برشا"));
        assertEquals("Darija", TextAnalyzer.detectLanguage("ena 3ayya barcha"));
        assertEquals("Mixed", TextAnalyzer.detectLanguage("fatigue برشا"));
        assertNull(TextAnalyzer.detectLanguage("123 ?!"));
    }

    @Test
    void searchWordsDropShortAndCommonWords() {
        assertEquals(List.of("fatigue", "normale", "pendant", "chimiotherapie"),
                TextAnalyzer.searchWords("Est-ce que la fatigue est normale pendant la chimiothérapie ?"));
        assertTrue(TextAnalyzer.searchWords("Bonjour, merci !").isEmpty());
    }
}
