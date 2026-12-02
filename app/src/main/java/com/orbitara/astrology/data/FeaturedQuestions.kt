package com.orbitara.astrology.data

/**
 * Original, offline question editions: six per Ask topic (Self, Love, Work, Social), each an
 * entry of [AskQuestionBank] in every app language. Identity and category never depend on a
 * translation; the id prefix names the topic.
 */
object FeaturedQuestions {
    val languages = listOf("English", "Hinglish", "Hindi", "Spanish", "French", "German", "Portuguese")
    data class Question(val id: String, val topic: AskQuestionBank.Topic, val editions: List<String>) {
        val canonical: String get() = editions.first()
        fun text(language: String): String = editions[languages.indexOfFirst { it.equals(language, true) }.coerceAtLeast(0)]
    }
    val all: List<Question> = edition.trimIndent().lineSequence().filter { it.isNotBlank() }.map { row ->
        val parts = row.split('|')
        check(parts.size == languages.size + 1) { "Incomplete question edition: ${parts.first()}" }
        Question(parts[0], AskQuestionBank.Topic.valueOf(parts[0].substringBefore('_').uppercase()), parts.drop(1))
    }.toList()

    /** Stable during a visit, rotates daily without making a question's identity change. */
    fun forTopic(topic: AskQuestionBank.Topic, language: String, day: Int, count: Int = 8): List<String> {
        val questions = all.filter { it.topic == topic }
        val start = ((day % questions.size) + questions.size) % questions.size
        return (questions.drop(start) + questions.take(start)).take(count).map { it.text(language) }
    }

    fun discovery(topic: AskQuestionBank.Topic, personName: String?, language: String, day: Int, count: Int = Int.MAX_VALUE): List<String> {
        val featured = forTopic(topic, language, day)
        val library = when {
            language.equals("English", true) -> AskQuestionBank.questions(topic, personName)
            language.equals("Hinglish", true) -> AskQuestionBank.hinglish(topic)
            else -> emptyList()
        }
        return (featured + library).distinct().take(count)
    }

    /**
     * A different handful on every visit: the topic's whole pool, in an order set by [seed].
     * Ask's empty page uses this, so the same three questions are not sitting there every time
     * it opens. [forTopic] stays day-stable for the question library, where order is a place.
     */
    fun fresh(
        topic: AskQuestionBank.Topic,
        personName: String?,
        language: String,
        seed: Int,
        count: Int = Int.MAX_VALUE,
        exclude: Collection<String> = emptyList(),
    ): List<String> {
        val all = discovery(topic, personName, language, day = 0).notYetAsked().shuffled(kotlin.random.Random(seed))
        // Questions the reader already asked or was just shown go last, so a visit shows new
        // ones while the topic still has any; only a nearly exhausted topic repeats.
        val seen = exclude.map { sameQuestionKey(it) }.toSet()
        val (old, unseen) = all.partition { sameQuestionKey(it) in seen }
        return (unseen + old).take(count)
    }

    /** Two wordings of one question compare equal: case, spacing and punctuation ignored. */
    fun sameQuestionKey(question: String): String =
        question.lowercase().filter { it.isLetterOrDigit() || it == ' ' }.split(' ').filter { it.isNotEmpty() }.joinToString(" ")

    private val edition: String get() = """
self_holding|Am I the one holding myself back?|Kya meri sabse badi rukaawat main khud hoon?|क्या मेरी सबसे बड़ी रुकावट मैं खुद हूँ?|¿Soy yo quien me está frenando?|Est-ce moi qui me retiens ?|Halte ich mich selbst zurück?|Sou eu quem está me segurando?
self_want|What do I actually want right now?|Mujhe abhi sach mein kya chahiye?|मुझे अभी सच में क्या चाहिए?|¿Qué quiero de verdad ahora mismo?|Qu'est-ce que je veux vraiment, maintenant ?|Was will ich gerade wirklich?|O que eu quero de verdade agora?
self_restart|Why do I keep starting over?|Mujhe har baar zero se kyun shuru karna padta hai?|मुझे हर बार शुरू से क्यों शुरू करना पड़ता है?|¿Por qué siempre vuelvo a empezar de cero?|Pourquoi je recommence toujours à zéro ?|Warum fange ich immer wieder von vorne an?|Por que eu sempre recomeço do zero?
self_hard|Why am I so hard on myself?|Main khud ke saath itna sakht kyun hoon?|मैं खुद के साथ इतना सख्त क्यों हूँ?|¿Por qué me exijo tanto?|Pourquoi je m'en demande autant ?|Warum bin ich so streng mit mir?|Por que me cobro tanto?
self_path|Am I on the right path?|Kya main sahi raaste par hoon?|क्या मैं सही रास्ते पर हूँ?|¿Voy por el camino correcto?|Suis-je sur la bonne voie ?|Bin ich auf dem richtigen Weg?|Estou no caminho certo?
self_heavy|When does my heavy stretch end?|Yeh mushkil daur kab khatam hoga?|यह मुश्किल दौर कब खत्म होगा?|¿Cuándo termina esta etapa tan pesada?|Quand cette période difficile se termine-t-elle ?|Wann endet diese schwere Phase?|Quando essa fase pesada acaba?
love_type|Why do I keep falling for the same type?|Mujhe baar baar ek hi tarah ke log kyun pasand aate hain?|मुझे बार-बार एक ही तरह के लोग क्यों पसंद आते हैं?|¿Por qué siempre me atrae el mismo tipo de persona?|Pourquoi je craque toujours pour le même genre ?|Warum verliebe ich mich immer in denselben Typ?|Por que sempre me apaixono pelo mesmo tipo?
love_thinking|Is someone thinking about me right now?|Kya abhi koi mere baare mein soch raha hai?|क्या अभी कोई मेरे बारे में सोच रहा है?|¿Alguien está pensando en mí ahora mismo?|Quelqu'un pense-t-il à moi en ce moment ?|Denkt gerade jemand an mich?|Alguém está pensando em mim agora?
love_ready|Am I ready for something real?|Kya main kisi sachche rishte ke liye taiyaar hoon?|क्या मैं किसी सच्चे रिश्ते के लिए तैयार हूँ?|¿Ha llegado mi momento para algo serio?|Est-ce le moment pour une vraie histoire ?|Bin ich bereit für etwas Echtes?|Chegou minha hora de viver algo de verdade?
love_ending|Am I the reason it keeps ending?|Kya har baar rishta meri wajah se khatam hota hai?|क्या हर बार रिश्ता मेरी वजह से खत्म होता है?|¿Soy yo la razón de que siempre termine?|Est-ce à cause de moi que ça finit toujours ?|Bin ich der Grund, warum es immer endet?|Sou eu o motivo de sempre acabar?
love_when|When does real love finally show up for me?|Sachcha pyaar aakhir kab aayega?|सच्चा प्यार आखिर कब आएगा?|¿Cuándo llega por fin el amor de verdad?|Quand le vrai amour arrive-t-il enfin ?|Wann kommt endlich die echte Liebe?|Quando o amor de verdade finalmente chega?
love_cold|Why do I go cold when it gets serious?|Baat serious hote hi mera mann kyun hat jaata hai?|बात गंभीर होते ही मेरा मन क्यों हट जाता है?|¿Por qué me enfrío cuando se pone serio?|Pourquoi je me refroidis quand ça devient sérieux ?|Warum ziehe ich mich zurück, wenn es ernst wird?|Por que eu esfrio quando fica sério?
work_quit|Is it time to quit?|Kya ab job chhodne ka waqt hai?|क्या अब नौकरी छोड़ने का समय है?|¿Es momento de renunciar?|Est-ce le moment de démissionner ?|Ist es Zeit zu kündigen?|É hora de pedir demissão?
work_wrong|Am I in the wrong career?|Kya main galat career mein hoon?|क्या मैं गलत करियर में हूँ?|¿Estoy en la carrera equivocada?|Suis-je dans le mauvais métier ?|Bin ich im falschen Beruf?|Estou na carreira errada?
work_break|When does my big break come?|Mera bada break kab aayega?|मेरा बड़ा मौका कब आएगा?|¿Cuándo llega mi gran oportunidad?|Quand vient ma grande chance ?|Wann kommt mein großer Durchbruch?|Quando chega a minha grande chance?
work_offer|Should I take the offer?|Kya mujhe yeh offer le lena chahiye?|क्या मुझे यह प्रस्ताव ले लेना चाहिए?|¿Debería aceptar la oferta?|Dois-je accepter l'offre ?|Soll ich das Angebot annehmen?|Devo aceitar a proposta?
work_worth|When will I earn what I'm worth?|Mujhe meri kaabiliyat jitna paisa kab milega?|मुझे मेरी काबिलियत जितना पैसा कब मिलेगा?|¿Cuándo voy a ganar lo que valgo?|Quand vais-je gagner ce que je vaux ?|Wann verdiene ich, was ich wert bin?|Quando vou ganhar o que eu valho?
work_rich|Will I ever be rich?|Kya mere paas kabhi bahut paisa hoga?|क्या मेरे पास कभी बहुत पैसा होगा?|¿Algún día tendré riqueza?|Est-ce que je serai riche un jour ?|Werde ich jemals reich?|Algum dia vou ter muito dinheiro?
social_think|What do people really think of me?|Log sach mein mere baare mein kya sochte hain?|लोग सच में मेरे बारे में क्या सोचते हैं?|¿Qué piensa la gente de mí en realidad?|Que pensent vraiment les gens de moi ?|Was denken die Leute wirklich über mich?|O que as pessoas pensam de mim de verdade?
social_friendship|Is this friendship worth my effort?|Kya yeh dosti meri mehnat ke laayak hai?|क्या यह दोस्ती मेरी मेहनत के लायक है?|¿Vale la pena el esfuerzo por esta amistad?|Cette amitié vaut-elle mes efforts ?|Ist diese Freundschaft meine Mühe wert?|Essa amizade vale o meu esforço?
social_outgrow|Am I outgrowing my friends?|Kya mere dost aur main ab alag raaston par hain?|क्या मेरे दोस्त और मैं अब अलग रास्तों पर हैं?|¿Estoy dejando atrás a mis amigos?|Suis-je en train de m'éloigner de mes amis ?|Wachse ich über meine Freunde hinaus?|Estou deixando meus amigos para trás?
social_give|Why do I give more than I get back?|Main jitna doon, utna wapas kyun nahi milta?|मैं जितना दूँ, उतना वापस क्यों नहीं मिलता?|¿Por qué doy más de lo que recibo?|Pourquoi je donne plus que je ne reçois ?|Warum gebe ich mehr, als ich zurückbekomme?|Por que dou mais do que recebo?
social_peace|When will my home feel peaceful again?|Ghar mein phir se sukoon kab aayega?|घर में फिर से सुकून कब आएगा?|¿Cuándo volverá la paz a casa?|Quand la paix reviendra-t-elle à la maison ?|Wann wird es zu Hause wieder friedlich?|Quando a paz volta para casa?
social_apologise|Should I be the one to apologise?|Kya pehle sorry mujhe hi bolna chahiye?|क्या पहले माफ़ी मुझे ही माँगनी चाहिए?|¿Debería ser yo quien pida perdón?|Est-ce à moi de m'excuser ?|Sollte ich mich zuerst entschuldigen?|Devo ser eu a pedir desculpas?
    """
}
