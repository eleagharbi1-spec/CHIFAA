package com.example.projet_chifaa.library;

import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Fiches de démonstration. Leur contenu est inventé, ne donne aucune consigne médicale
 * et s'affiche toujours avec la mention « Contenu fictif – non validé ».
 */
public final class DemoLibrary {

    private static final String SOURCE_FR = "Source fictive de démonstration";
    private static final String SOURCE_AR = "مصدر وهمي للعرض التجريبي";

    private static final List<Sheet> SHEETS = createSheets();

    private DemoLibrary() {
        // Classe utilitaire : pas d'instance.
    }

    /** Fiches que les utilisatrices ont le droit de voir. */
    public static List<Sheet> getVisible() {
        LocalDate today = LocalDate.now();
        return SHEETS.stream().filter(s -> s.isVisible(today)).collect(Collectors.toList());
    }

    /** Fiche visible, ou null si elle n'existe pas, est retirée ou a expiré. */
    @Nullable
    static Sheet findVisible(String id) {
        for (Sheet sheet : getVisible()) {
            if (sheet.id.equals(id)) {
                return sheet;
            }
        }
        return null;
    }

    private static List<Sheet> createSheets() {
        List<Sheet> list = new ArrayList<>();
        approved(list, SheetLanguage.FRENCH, SheetTopic.APPOINTMENTS, EvidenceLevel.EXPERT_OPINION,
                "Préparer son rendez-vous",
                "Avant le rendez-vous, notez vos questions au fur et à mesure qu'elles viennent."
                        + "\n\nLe jour venu, vous pouvez commencer par la question la plus importante"
                        + " pour vous, et demander que l'on reformule un mot que vous n'avez pas"
                        + " compris.\n\nSi vous le souhaitez, venez avec une personne de confiance"
                        + " et un carnet.");
        approved(list, SheetLanguage.FRENCH, SheetTopic.DAILY_LIFE, EvidenceLevel.LOW,
                "Tenir un carnet de suivi",
                "Un carnet aide à garder une trace de ce que vous vivez entre deux rendez-vous."
                        + "\n\nQuelques mots suffisent : la date, ce que vous avez ressenti, et ce"
                        + " que vous aimeriez dire à votre équipe soignante.\n\nIl n'y a pas de"
                        + " bonne façon de faire. Écrivez quand vous en avez envie.");
        approved(list, SheetLanguage.FRENCH, SheetTopic.EMOTIONS, EvidenceLevel.MODERATE,
                "Mettre des mots sur ses émotions",
                "Tristesse, colère, soulagement : des émotions différentes peuvent se suivre"
                        + " dans une même journée.\n\nLes nommer, à voix haute ou par écrit, peut"
                        + " aider à en parler avec quelqu'un.\n\nVous n'avez pas à rester seule"
                        + " avec ce que vous ressentez : l'annuaire présente des services"
                        + " d'écoute et de soutien.");
        approved(list, SheetLanguage.FRENCH, SheetTopic.LOVED_ONES, EvidenceLevel.EXPERT_OPINION,
                "En parler avec ses proches",
                "Vous choisissez à qui vous parlez, quand, et ce que vous voulez dire.\n\nVos"
                        + " proches ne savent pas toujours comment aider. Une demande précise,"
                        + " comme un trajet ou un repas, est souvent plus simple pour eux.\n\nVous"
                        + " pouvez aussi dire que vous préférez ne pas en parler aujourd'hui.");
        approved(list, SheetLanguage.FRENCH, SheetTopic.RIGHTS, EvidenceLevel.LOW,
                "Organiser ses documents",
                "Gardez vos documents dans une seule pochette : ordonnances, comptes rendus,"
                        + " courriers.\n\nClassez-les par date et faites une copie des plus"
                        + " importants.\n\nPour une question sur vos droits, l'annuaire permet de"
                        + " chercher un service juridique ou financier.");
        approved(list, SheetLanguage.FRENCH, SheetTopic.FERTILITY, EvidenceLevel.EXPERT_OPINION,
                "Fertilité : préparer mes questions",
                "La fertilité est un sujet que vous pouvez aborder avec votre équipe soignante"
                        + " à tout moment.\n\nNotez ce qui compte pour vous et les questions que"
                        + " vous voulez poser.\n\nCette fiche ne donne aucun avis médical :"
                        + " seule votre équipe peut répondre à votre situation.");
        approved(list, SheetLanguage.FRENCH, SheetTopic.FERTILITY, EvidenceLevel.LOW,
                "Fertilité : en parler à deux",
                "En parler avec votre partenaire peut prendre du temps.\n\nChoisissez un moment"
                        + " calme et dites simplement ce que vous ressentez, sans chercher une"
                        + " réponse tout de suite.\n\nSi la discussion est difficile, un"
                        + " professionnel peut vous accompagner.");

        approved(list, SheetLanguage.STANDARD_ARABIC, SheetTopic.APPOINTMENTS,
                EvidenceLevel.EXPERT_OPINION,
                "الاستعداد للموعد الطبي",
                "قبل الموعد، دوّني أسئلتك كلما خطرت ببالك.\n\nفي يوم الموعد، يمكنك البدء بالسؤال"
                        + " الأهم بالنسبة إليك، وطلب إعادة شرح أي كلمة لم تفهميها.\n\nإن رغبتِ في"
                        + " ذلك، اصطحبي معك شخصًا تثقين به ودفترًا صغيرًا.");
        approved(list, SheetLanguage.STANDARD_ARABIC, SheetTopic.EMOTIONS, EvidenceLevel.MODERATE,
                "التعبير عن المشاعر",
                "الحزن والغضب والارتياح: قد تتتابع مشاعر مختلفة في اليوم نفسه.\n\nقد تساعدك"
                        + " تسميتها، بصوت عالٍ أو كتابةً، على الحديث عنها مع شخص آخر.\n\nلست"
                        + " مضطرة إلى البقاء وحدك مع ما تشعرين به: يعرض الدليل خدمات للإصغاء"
                        + " والدعم.");
        approved(list, SheetLanguage.STANDARD_ARABIC, SheetTopic.LOVED_ONES, EvidenceLevel.LOW,
                "الحديث مع المقرّبين",
                "أنتِ من يختار مع من تتحدثين ومتى وماذا تقولين.\n\nلا يعرف المقرّبون دائمًا كيف"
                        + " يساعدون. الطلب الواضح، مثل المرافقة أو إعداد وجبة، يكون أسهل"
                        + " بالنسبة إليهم.\n\nيمكنك أيضًا أن تقولي إنك لا ترغبين في الحديث اليوم.");
        approved(list, SheetLanguage.STANDARD_ARABIC, SheetTopic.FERTILITY,
                EvidenceLevel.EXPERT_OPINION,
                "الخصوبة: تحضير أسئلتي",
                "الخصوبة موضوع يمكنك طرحه على فريقك العلاجي في أي وقت.\n\nدوّني ما يهمّك"
                        + " والأسئلة التي تريدين طرحها.\n\nلا تقدّم هذه البطاقة أي رأي طبي: فريقك"
                        + " وحده يمكنه الإجابة عن حالتك.");
        approved(list, SheetLanguage.DARIJA, SheetTopic.DAILY_LIFE, EvidenceLevel.LOW,
                "كرّاسة صغيرة تعاونك",
                "كرّاسة صغيرة تنجّم تعاونك باش ما تنسايش شنوة حسّيت بين موعد وموعد.\n\nكلمتين"
                        + " يكفيو: التاريخ، شنوة حسّيت، وشنوة تحبّي تقولي للفريق متاعك.\n\nاكتبي"
                        + " وقت اللي تحبّي، على راحتك.");

        // Ces trois fiches ne doivent JAMAIS apparaître dans la bibliothèque.
        LocalDate today = LocalDate.now();
        add(list, SheetLanguage.FRENCH, SheetTopic.DAILY_LIFE, EvidenceLevel.LOW,
                "Brouillon de démonstration", "Fiche en cours d'écriture.",
                SheetStatus.DRAFT, today.minusMonths(1), today.plusMonths(11));
        add(list, SheetLanguage.FRENCH, SheetTopic.RIGHTS, EvidenceLevel.LOW,
                "Fiche expirée de démonstration", "Fiche à relire.",
                SheetStatus.APPROVED, today.minusMonths(13), today.minusMonths(1));
        add(list, SheetLanguage.FRENCH, SheetTopic.EMOTIONS, EvidenceLevel.LOW,
                "Fiche retirée de démonstration", "Fiche retirée.",
                SheetStatus.RETIRED, today.minusMonths(6), today.plusMonths(6));
        return list;
    }

    private static void approved(List<Sheet> list, SheetLanguage language, SheetTopic topic,
                                 EvidenceLevel evidence, String title, String text) {
        // Dates relatives à aujourd'hui : la démonstration n'expire pas.
        LocalDate reviewDate = LocalDate.now().minusDays(20L + 9L * list.size());
        add(list, language, topic, evidence, title, text, SheetStatus.APPROVED, reviewDate,
                reviewDate.plusYears(1));
    }

    private static void add(List<Sheet> list, SheetLanguage language, SheetTopic topic,
                            EvidenceLevel evidence, String title, String text,
                            SheetStatus status, LocalDate reviewDate, LocalDate expiryDate) {
        // Format du cahier des charges : KB-0001, KB-0002...
        String number = String.valueOf(10_001 + list.size()).substring(1);
        list.add(new Sheet("KB-" + number, language, topic, title, text,
                language == SheetLanguage.FRENCH ? SOURCE_FR : SOURCE_AR, evidence, "v1.0",
                "CR-01", status, reviewDate, expiryDate));
    }
}
