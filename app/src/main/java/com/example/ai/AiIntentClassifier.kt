package com.example.ai

/**
 * High-level intent detected for an AI assistant turn.
 */
enum class AiTurnIntent(val badgeLabel: String) {
    CHAT("محادثة"),
    NEW_PROJECT_BUILD("بناء مشروع"),
    PROJECT_EDIT("تعديل مشروع"),
}

/**
 * Result of classifying a user prompt before routing to Gemini.
 *
 * @property intent Whether this turn should be handled as conversation, a brand-new project build,
 * or a modification to the latest generated project in the current session.
 * @property suggestBuildConfirmation True when the prompt mentions an app/project idea without
 * clearly requesting immediate code generation, so the UI can offer a subtle one-tap build chip
 * alongside the conversational reply.
 */
data class IntentClassification(
    val intent: AiTurnIntent,
    val suggestBuildConfirmation: Boolean = false,
)

/**
 * Token-aware Arabic & English intent classifier that separates casual conversation, greetings,
 * complaints, conceptual questions, explicit new-project creation, and follow-up project edits.
 *
 * Avoids raw substring matching so casual words (e.g., "شلونك", "غير صحيح", "لماذا ينشئ لوحة ملاحظات")
 * can never trigger unsolicited project generation.
 */
object AiIntentClassifier {

    private val arabicDiacriticsRegex = Regex("[\u064B-\u065F\u0670\u0640]")
    private val punctuationRegex = Regex("[!؟?.,،؛:\"'()\\[\\]{}\\-–—_~`/\\\\|]+")
    private val whitespaceRegex = Regex("\\s+")

    private val pureGreetings = setOf(
        "مرحبا", "مرحبا بك", "اهلا", "اهلا بك", "اهلين", "هلا", "هلا والله", "هلو",
        "السلام عليكم", "السلام عليكم ورحمه الله", "السلام عليكم ورحمه الله وبركاته",
        "وعليكم السلام", "صباح الخير", "مساء الخير", "كيف حالك", "كيفك", "كيف الحال",
        "شلونك", "شلونكم", "اشلونك", "شخبارك", "شو اخبارك", "اخبارك", "ازيك", "عامل ايه",
        "شكرا", "شكرا لك", "يسلمو", "ممتاز", "رائع", "تمام", "حسنا", "طيب", "نعم", "لا",
        "اوكي", "اوك", "من انت", "ما اسمك", "عرفني بنفسك", "ماذا تفعل", "ماذا تستطيع ان تفعل",
        "مساعده", "ساعدني", "اختبار", "تجربه", "تست", "تيست", "الو", "يا بوت", "يا مساعد",
        "hi", "hello", "hey", "hola", "salam", "assalamu alaikum",
        "good morning", "good evening", "good afternoon",
        "how are you", "who are you", "what is your name", "what can you do",
        "thanks", "thank you", "ok", "okay", "yes", "no", "test", "testing", "help",
    )

    private val greetingLeadTokens = setOf(
        "مرحبا", "اهلا", "اهلين", "هلا", "هلو", "السلام", "وعليكم",
        "كيفك", "شلونك", "شلونكم", "اشلونك", "شخبارك", "ازيك", "شكرا", "يسلمو",
        "الو", "hi", "hello", "hey", "hola", "salam", "thanks",
    )

    /**
     * Explicit phrases indicating the user does NOT want a project built or is reporting a bug/complaint.
     */
    private val negationAndComplaintPhrases = listOf(
        "لا تنشئ", "لا تصنع", "لا تبني", "لا تبن", "لا تعمل", "لا تكتب", "لا تولد",
        "لا اريد مشروع", "لا اريد بناء", "لا اريد كود", "لا اريد تطبيق", "لا اريد لوحه",
        "ما ابي مشروع", "ما اريد مشروع", "مش عايز مشروع", "بدون مشروع", "بدون كود",
        "توقف عن انشاء", "توقف عن بناء", "لا تقم بانشاء",
        "لماذا ينشئ", "لماذا يقوم بانشاء", "ليش ينشئ", "ليش يسوي", "ليه يعمل",
        "لا يرد", "ما يرد", "يتجاهل", "تجاهل", "بالمختصر لا يرد", "يرد علي ب",
        "يعطيني رد", "يطلع لي", "البرنامج فيه", "التطبيق فيه", "هناك خلل", "يوجد خلل", "يوجد خطا",
        "dont build", "don t build", "do not build", "dont create", "don t create", "do not create",
        "dont generate", "don t generate", "do not generate", "stop building", "stop creating",
        "no project", "without code", "why does it create", "why are you creating",
        "why did you create", "ignores my", "ignoring my", "wrong response",
    )

    /**
     * Conceptual / explanatory question openers (unless paired with an explicit build imperative).
     */
    private val conceptualQuestionPrefixes = listOf(
        "ما هو", "ما هي", "ماهو", "ماهي", "ما الفرق", "ما معني", "ما سبب", "ما هذه", "ما هذا",
        "كيف يعمل", "كيف تعمل", "كيف استخدم", "كيف يمكنني فهم",
        "لماذا", "ليش", "ليه", "اشرح", "وضح", "عرفني", "هل يمكنك شرح", "هل يعمل",
        "what is", "what are", "what does", "how does", "how do i understand",
        "why does", "why is", "explain", "difference between", "tell me about",
    )

    /**
     * Whole-word explicit creation verbs (checked as normalized tokens, NOT raw substrings).
     */
    private val explicitBuildVerbTokens = setOf(
        "انشئ", "انشاء", "اصنع", "ابني", "ابن", "صمم", "برمج", "جهز", "سوي", "اعمل",
        "build", "create", "generate", "develop", "scaffold",
    )

    /**
     * Multi-word explicit build imperatives (matched on whole-word boundaries).
     */
    private val explicitBuildPhrases = listOf(
        "انشئ لي", "اصنع لي", "ابن لي", "ابني لي", "صمم لي", "برمج لي", "جهز لي",
        "سوي لي", "اعمل لي", "طور لي", "اكتب لي مشروع", "اكتب لي موقع", "اكتب لي تطبيق",
        "اكتب لي صفحه", "اكتب لي نظام", "اكتب لي سكربت", "اكتب لي سكريبت", "اكتب لي كود",
        "اكتب كود", "اكتب ملف", "اريد انشاء", "اريد بناء", "اريد تصميم", "ابي مشروع", "عايز مشروع",
        "build me", "create a", "create me", "make me", "make a", "design a", "develop a",
        "generate a", "write a php", "write me a", "build a",
    )

    /**
     * Project / web-app domain nouns (single normalized tokens).
     * Never sufficient on their own to trigger generation — require an explicit build verb,
     * otherwise they trigger a conversational reply with an optional one-tap build suggestion.
     */
    private val projectDomainTokens = setOf(
        "مشروع", "موقع", "تطبيق", "صفحه", "صفحات", "نظام", "متجر", "مدونه",
        "حاسبه", "نموذج", "فورم", "مهام", "فواتير", "مكتبه", "عياده", "مطعم",
        "معرض", "بورتفوليو", "لعبه", "استبيان", "سكربت", "سكريبت", "واجهه",
        "project", "website", "webapp", "dashboard", "store", "ecommerce", "shop",
        "blog", "todo", "calculator", "login", "register", "crud", "portfolio",
        "invoice", "game", "quiz", "form", "script",
    )

    private val projectDomainPhrases = listOf(
        "لوحه تحكم", "لوحه ملاحظات", "تسجيل دخول", "قاعده بيانات", "قائمه مهام",
        "سله مشتريات", "اختبار تفاعلي", "اداره مهام", "اداره فواتير",
        "web app", "landing page", "rest api", "notes app", "chat app", "php app",
        "html page", "to do", "shopping cart", "contact form",
    )

    /**
     * Whole-word edit/refinement verbs for modifying an already generated project in the session.
     */
    private val explicitEditVerbTokens = setOf(
        "اضف", "اضافه", "عدل", "تعديل", "غير", "تغيير", "حسن", "تحسين",
        "احذف", "حذف", "ازل", "ازاله", "اصلح", "اصلاح", "طور", "طوره",
        "اجعله", "خليه", "اربط", "اربطه", "حدث", "تحديث", "بدل", "انسق", "نسق",
        "add", "update", "modify", "change", "edit", "fix", "improve", "remove",
        "delete", "refactor", "style", "convert", "replace", "redesign",
    )

    private val explicitEditPhrases = listOf(
        "الوضع الداكن", "الوضع الليلي", "الوضع الفاتح", "صفحه جديده", "ملف جديد",
        "زر جديد", "حقل جديد", "جدول جديد", "dark mode", "light mode", "make it",
    )

    /**
     * Words that commonly follow "غير" in Arabic meaning "not X" (negation) rather than "change X" (edit verb).
     */
    private val arabicNotAdjectivesAfterGhayr = setOf(
        "صحيح", "موجود", "متصل", "شغال", "واضح", "مناسب", "مطلوب", "صالح",
        "كافي", "مفهوم", "معروف", "ممكن", "جيد", "سليم", "مدعوم", "متاح",
    )

    /**
     * Signals that the user wants a BRAND-NEW project rather than editing an existing one.
     */
    private val newProjectSignals = setOf(
        "جديد", "جديده", "اخر", "اخري", "مختلف", "مختلفه", "بدايه",
        "new", "another", "different", "scratch",
    )

    fun classify(
        rawPrompt: String,
        selectedMode: AiChatMode,
        hasExistingProjectInSession: Boolean,
        forceProjectBuild: Boolean = false,
    ): IntentClassification {
        val norm = normalize(rawPrompt)
        if (norm.isBlank()) {
            return IntentClassification(AiTurnIntent.CHAT, suggestBuildConfirmation = false)
        }

        // Explicit user override (e.g. tapped one-tap confirmation chip or preset prompt)
        if (forceProjectBuild) {
            return IntentClassification(AiTurnIntent.NEW_PROJECT_BUILD, suggestBuildConfirmation = false)
        }

        // User explicitly selected Quick Chat mode -> always stay conversational
        if (selectedMode == AiChatMode.QUICK_CHAT) {
            return IntentClassification(AiTurnIntent.CHAT, suggestBuildConfirmation = false)
        }

        val tokens = norm.split(' ').filter { it.isNotBlank() }
        val normalizedTokens = tokens.map { stripCommonArabicPrefix(it) }
        val tokenSet = (tokens + normalizedTokens).toSet()

        // 1. Negation or bug complaint -> NEVER build or edit a project
        if (containsAnyPhrase(norm, negationAndComplaintPhrases)) {
            return IntentClassification(AiTurnIntent.CHAT, suggestBuildConfirmation = false)
        }

        // 2. Pure greeting or casual phrase -> NEVER build or edit
        if (norm in pureGreetings) {
            return IntentClassification(AiTurnIntent.CHAT, suggestBuildConfirmation = false)
        }

        val hasExplicitBuildVerb = hasBuildVerb(norm, tokenSet)
        val hasDomainNoun = hasProjectDomainNoun(norm, tokenSet)

        // 3. Short greeting-led utterance (e.g., "مرحبا كيف حالك اليوم", "هلا شلونك") without explicit build verb
        if (tokens.size <= 4 && tokens.firstOrNull() in greetingLeadTokens && !hasExplicitBuildVerb) {
            return IntentClassification(AiTurnIntent.CHAT, suggestBuildConfirmation = false)
        }

        // 4. Conceptual/explanatory question (e.g., "ما هو PHP؟", "اشرح لي نظام الجلسات") without explicit build verb
        val isConceptualQuestion = conceptualQuestionPrefixes.any { prefix ->
            norm == prefix || norm.startsWith("$prefix ")
        }
        if (isConceptualQuestion && !hasExplicitBuildVerb) {
            return IntentClassification(AiTurnIntent.CHAT, suggestBuildConfirmation = false)
        }

        // 5. Explicit project build imperative -> NEW_PROJECT_BUILD
        if (hasExplicitBuildVerb) {
            return IntentClassification(AiTurnIntent.NEW_PROJECT_BUILD, suggestBuildConfirmation = false)
        }

        // 6. Follow-up refinement of an already-generated project in the same conversation
        if (hasExistingProjectInSession && hasExplicitEditIntent(norm, tokens, tokenSet)) {
            val wantsBrandNew = tokenSet.any { it in newProjectSignals } && hasDomainNoun
            return if (wantsBrandNew) {
                IntentClassification(AiTurnIntent.NEW_PROJECT_BUILD, suggestBuildConfirmation = false)
            } else {
                IntentClassification(AiTurnIntent.PROJECT_EDIT, suggestBuildConfirmation = false)
            }
        }

        // 7. Ambiguous prompt mentioning a project/app topic without a build verb:
        //    Reply conversationally first and offer a subtle one-tap confirmation chip to build it.
        val isQuestionOrComplaint = rawPrompt.contains('?') || rawPrompt.contains('؟') ||
            tokenSet.any { it in setOf("مشكله", "خطا", "خلل", "بطيئ", "بطيء", "توقف", "error", "bug", "slow", "issue") }
        val suggestBuild = hasDomainNoun && !isQuestionOrComplaint && tokens.size >= 2

        return IntentClassification(
            intent = AiTurnIntent.CHAT,
            suggestBuildConfirmation = suggestBuild,
        )
    }

    /**
     * Convenience wrapper returning true only when the prompt should trigger project creation or editing.
     */
    fun shouldGenerateProject(
        rawPrompt: String,
        hasExistingProjectInSession: Boolean,
    ): Boolean {
        val result = classify(
            rawPrompt = rawPrompt,
            selectedMode = AiChatMode.PROJECT_BUILDER,
            hasExistingProjectInSession = hasExistingProjectInSession,
        )
        return result.intent != AiTurnIntent.CHAT
    }

    private fun hasBuildVerb(norm: String, tokenSet: Set<String>): Boolean {
        if (containsAnyPhrase(norm, explicitBuildPhrases)) return true
        return tokenSet.any { it in explicitBuildVerbTokens }
    }

    private fun hasProjectDomainNoun(norm: String, tokenSet: Set<String>): Boolean {
        if (containsAnyPhrase(norm, projectDomainPhrases)) return true
        return tokenSet.any { it in projectDomainTokens }
    }

    private fun hasExplicitEditIntent(
        norm: String,
        rawTokens: List<String>,
        tokenSet: Set<String>,
    ): Boolean {
        if (containsAnyPhrase(norm, explicitEditPhrases)) return true

        for (i in rawTokens.indices) {
            val raw = rawTokens[i]
            val stripped = stripCommonArabicPrefix(raw)
            // Guard against Arabic "غير صحيح" / "غير موجود" (means "not valid", NOT "change")
            if (raw == "غير" || stripped == "غير") {
                val nextToken = rawTokens.getOrNull(i + 1)?.let { stripCommonArabicPrefix(it) }
                if (nextToken != null && nextToken in arabicNotAdjectivesAfterGhayr) {
                    continue
                }
            }
            if (raw in explicitEditVerbTokens || stripped in explicitEditVerbTokens) {
                return true
            }
        }
        return false
    }

    private fun containsAnyPhrase(norm: String, phrases: List<String>): Boolean {
        val padded = " $norm "
        return phrases.any { phrase -> padded.contains(" $phrase ") }
    }

    private fun stripCommonArabicPrefix(token: String): String {
        if (token.length <= 3) return token
        val withoutDefinite = if (token.startsWith("ال") && token.length >= 5) {
            token.removePrefix("ال")
        } else {
            token
        }
        if (withoutDefinite.length >= 4 && withoutDefinite.first() in setOf('و', 'ف', 'ب', 'ل')) {
            val candidate = withoutDefinite.drop(1)
            if (candidate in explicitBuildVerbTokens ||
                candidate in projectDomainTokens ||
                candidate in explicitEditVerbTokens
            ) {
                return candidate
            }
        }
        return withoutDefinite
    }

    internal fun normalize(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(arabicDiacriticsRegex, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace(punctuationRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
    }
}
