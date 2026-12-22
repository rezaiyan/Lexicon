package domain.onboarding.model

import utils.Language
import utils.Language.ARABIC
import utils.Language.CHINESE
import utils.Language.DUTCH
import utils.Language.ENGLISH
import utils.Language.FRENCH
import utils.Language.GERMAN
import utils.Language.ITALIAN
import utils.Language.JAPANESE
import utils.Language.KOREAN
import utils.Language.PERSIAN
import utils.Language.PORTUGUESE
import utils.Language.RUSSIAN
import utils.Language.SPANISH
import utils.Language.TURKISH

/**
 * The first words a learner meets, built in so the first session needs no account and no network.
 *
 * Every list of a level holds the same ten meanings in the same order, so any two supported languages
 * make a pair. Nouns carry their article where the language has one.
 */
object StarterPack {

    /** Words per level; the first [SUGGESTED] are the ones ticked to begin with. */
    const val SIZE = 10
    const val SUGGESTED = 5

    fun words(preferences: OnboardingPreferences): List<SuggestedVocabulary> =
        words(preferences.targetLanguage, preferences.nativeLanguage, preferences.level)

    /** Empty when a language isn't one of [OnboardingPreferences.SupportedLanguages]. */
    fun words(learning: Language, native: Language, level: ProficiencyLevel): List<SuggestedVocabulary> {
        val table = tables.getValue(level)
        val terms = table[learning]?.split('|') ?: return emptyList()
        val translations = table[native]?.split('|') ?: return emptyList()
        return terms.zip(translations) { term, translation ->
            SuggestedVocabulary(
                originalWord = term,
                translation = translation,
                description = "",
                sourceLanguage = native,
                targetLanguage = learning,
            )
        }
    }

    private val beginner = mapOf(
        ENGLISH to "thank you|water|friend|bread|house|day|book|to eat|to sleep|beautiful",
        GERMAN to "danke|das Wasser|der Freund|das Brot|das Haus|der Tag|das Buch|essen|schlafen|schön",
        FRENCH to "merci|l'eau|l'ami|le pain|la maison|le jour|le livre|manger|dormir|beau",
        SPANISH to "gracias|el agua|el amigo|el pan|la casa|el día|el libro|comer|dormir|hermoso",
        ITALIAN to "grazie|l'acqua|l'amico|il pane|la casa|il giorno|il libro|mangiare|dormire|bello",
        PORTUGUESE to "obrigado|a água|o amigo|o pão|a casa|o dia|o livro|comer|dormir|bonito",
        DUTCH to "dank je|het water|de vriend|het brood|het huis|de dag|het boek|eten|slapen|mooi",
        RUSSIAN to "спасибо|вода|друг|хлеб|дом|день|книга|есть|спать|красивый",
        CHINESE to "谢谢|水|朋友|面包|房子|天|书|吃|睡觉|漂亮",
        JAPANESE to "ありがとう|水|友達|パン|家|日|本|食べる|寝る|美しい",
        KOREAN to "감사합니다|물|친구|빵|집|날|책|먹다|자다|아름답다",
        ARABIC to "شكرًا|ماء|صديق|خبز|بيت|يوم|كتاب|يأكل|ينام|جميل",
        TURKISH to "teşekkürler|su|arkadaş|ekmek|ev|gün|kitap|yemek yemek|uyumak|güzel",
        PERSIAN to "ممنون|آب|دوست|نان|خانه|روز|کتاب|خوردن|خوابیدن|زیبا",
    )

    private val intermediate = mapOf(
        ENGLISH to "experience|decision|neighbor|to improve|reliable|suddenly|to promise|habit|to explain|opportunity",
        GERMAN to "die Erfahrung|die Entscheidung|der Nachbar|verbessern|zuverlässig|plötzlich|versprechen|" +
            "die Gewohnheit|erklären|die Gelegenheit",
        FRENCH to "l'expérience|la décision|le voisin|améliorer|fiable|soudain|promettre|l'habitude|" +
            "expliquer|l'occasion",
        SPANISH to "la experiencia|la decisión|el vecino|mejorar|fiable|de repente|prometer|la costumbre|explicar|" +
            "la oportunidad",
        ITALIAN to "l'esperienza|la decisione|il vicino|migliorare|affidabile|all'improvviso|promettere|l'abitudine|" +
            "spiegare|l'opportunità",
        PORTUGUESE to "a experiência|a decisão|o vizinho|melhorar|confiável|de repente|prometer|o hábito|explicar|" +
            "a oportunidade",
        DUTCH to "de ervaring|de beslissing|de buurman|verbeteren|betrouwbaar|plotseling|beloven|de gewoonte|" +
            "uitleggen|de kans",
        RUSSIAN to "опыт|решение|сосед|улучшать|надёжный|вдруг|обещать|привычка|объяснять|возможность",
        CHINESE to "经验|决定|邻居|改善|可靠|突然|答应|习惯|解释|机会",
        JAPANESE to "経験|決定|隣人|改善する|信頼できる|突然|約束する|習慣|説明する|機会",
        KOREAN to "경험|결정|이웃|개선하다|믿을 만하다|갑자기|약속하다|습관|설명하다|기회",
        ARABIC to "خبرة|قرار|جار|يحسّن|موثوق|فجأة|يعد|عادة|يشرح|فرصة",
        TURKISH to "deneyim|karar|komşu|geliştirmek|güvenilir|aniden|söz vermek|alışkanlık|açıklamak|fırsat",
        PERSIAN to "تجربه|تصمیم|همسایه|بهبود دادن|قابل اعتماد|ناگهان|قول دادن|عادت|توضیح دادن|فرصت",
    )

    private val advanced = mapOf(
        ENGLISH to "consequence|prejudice|inevitable|to persuade|to hesitate|ambiguous|to overcome|persistent|" +
            "thorough|contradiction",
        GERMAN to "die Konsequenz|das Vorurteil|unvermeidlich|überzeugen|zögern|mehrdeutig|überwinden|beharrlich|" +
            "gründlich|der Widerspruch",
        FRENCH to "la conséquence|le préjugé|inévitable|persuader|hésiter|ambigu|surmonter|persévérant|minutieux|" +
            "la contradiction",
        SPANISH to "la consecuencia|el prejuicio|inevitable|persuadir|vacilar|ambiguo|superar|persistente|minucioso|" +
            "la contradicción",
        ITALIAN to "la conseguenza|il pregiudizio|inevitabile|persuadere|esitare|ambiguo|superare|tenace|accurato|" +
            "la contraddizione",
        PORTUGUESE to "a consequência|o preconceito|inevitável|persuadir|hesitar|ambíguo|superar|persistente|" +
            "minucioso|a contradição",
        DUTCH to "het gevolg|het vooroordeel|onvermijdelijk|overtuigen|aarzelen|dubbelzinnig|overwinnen|volhardend|" +
            "grondig|de tegenstrijdigheid",
        RUSSIAN to "последствие|предубеждение|неизбежный|убеждать|колебаться|двусмысленный|преодолевать|настойчивый|" +
            "тщательный|противоречие",
        CHINESE to "后果|偏见|不可避免|说服|犹豫|模棱两可|克服|坚持不懈|彻底|矛盾",
        JAPANESE to "結果|偏見|避けられない|説得する|ためらう|曖昧な|克服する|粘り強い|徹底的な|矛盾",
        KOREAN to "결과|편견|불가피하다|설득하다|망설이다|모호하다|극복하다|끈질기다|철저하다|모순",
        ARABIC to "عاقبة|تحيّز|حتمي|يقنع|يتردد|غامض|يتغلب على|مثابر|دقيق|تناقض",
        TURKISH to "sonuç|önyargı|kaçınılmaz|ikna etmek|tereddüt etmek|belirsiz|üstesinden gelmek|azimli|titiz|çelişki",
        PERSIAN to "پیامد|پیش‌داوری|اجتناب‌ناپذیر|قانع کردن|تردید کردن|مبهم|غلبه کردن|پیگیر|دقیق|تناقض",
    )

    private val tables = mapOf(
        ProficiencyLevel.BEGINNER to beginner,
        ProficiencyLevel.INTERMEDIATE to intermediate,
        ProficiencyLevel.ADVANCED to advanced,
    )
}
