@file:UseSerializers(StrictInt::class, StrictDouble::class)

package com.zsimolabs.iat.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import java.util.Base64

/**
 * A complete Implicit Association Test, as described by an
 * `open-tests/iat-definition` JSON file: categories and their stimuli, the
 * block structure, the scoring rules and every text the participant sees.
 *
 * A definition with two targets is a standard IAT. One with a single target
 * is a Single-Target (Single-Category) IAT: its second target slot is empty,
 * so in a combined block one side shows the target with an attribute and the
 * other side shows the other attribute alone.
 *
 * The format is described in `SPEC.md`, which is shared with the iOS app.
 */
@Serializable
data class TestDefinition(
    val format: String,
    val formatVersion: Int,
    val id: String,
    val version: String,
    val name: Map<String, String>,
    val license: String,
    val sources: List<String>,
    val defaultLanguage: String,
    val categories: List<Category>,
    val reference: Reference,
    val counterbalancing: Counterbalancing,
    val interTrialIntervalMs: Int,
    val blocks: List<BlockDefinition>,
    val scoring: ScoringRules,
    val texts: Map<String, Texts>,
    /** The pictures of the test, by name. Only in a file of version 2. */
    val pictures: Map<String, Picture>? = null,
) {
    @Serializable
    data class Category(
        val id: String,
        val role: Role,
        val label: Map<String, String>,
        /** The words, by language. A category of pictures may have none. */
        val stimuli: Map<String, List<String>>,
        /** The names of the category's pictures, the same in every language. */
        val pictures: List<String>? = null,
    )

    /** A picture shown as a stimulus, kept inside the test file. */
    @Serializable
    data class Picture(
        /** `image/png` or `image/jpeg`. */
        val type: String,
        /** The file of the picture in base64 (RFC 4648), without line breaks. */
        val data: String,
        /** What the picture shows, by language, for screen readers and lists. Optional. */
        val description: Map<String, String>? = null,
    ) {
        /**
         * The bytes of the picture's file; nothing when [data] is not base64
         * as the format asks for it: only the 64 characters, in groups of
         * four, the last one padded with `=`. The rule is on the text, so
         * that every platform refuses the same files.
         */
        val bytes: ByteArray?
            get() {
                // Read letter by letter: a pattern over megabytes of text is slow, and an editor asks often.
                val length = data.length
                if (length % 4 != 0) return null
                var padding = 0
                for (index in 0 until length) {
                    val character = data[index]
                    when {
                        character in 'A'..'Z' || character in 'a'..'z' || character in '0'..'9' ||
                            character == '+' || character == '/' -> if (padding > 0) return null
                        // Only the last two places may be padding.
                        character == '=' -> if (length - index > 2) return null else padding += 1
                        else -> return null
                    }
                }
                return Base64.getDecoder().decode(data)
            }

        companion object {
            const val PNG = "image/png"
            const val JPEG = "image/jpeg"

            /** The largest picture a file may hold, in bytes once decoded. */
            const val MAX_BYTES = 1_048_576

            private val PNG_START = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            private val JPEG_START = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())

            /** A picture from the bytes of a PNG or JPEG file; nothing for anything else. */
            fun of(file: ByteArray, description: Map<String, String>? = null): Picture? =
                type(file)?.let { Picture(it, Base64.getEncoder().encodeToString(file), description) }

            /** The type a file's first bytes say it is; nothing when it is neither. */
            fun type(file: ByteArray): String? = when {
                file.startsWith(PNG_START) -> PNG
                file.startsWith(JPEG_START) -> JPEG
                else -> null
            }

            private fun ByteArray.startsWith(start: ByteArray) =
                size >= start.size && start.indices.all { this[it] == start[it] }
        }
    }

    @Serializable
    enum class Role {
        @SerialName("target") TARGET,
        @SerialName("attribute") ATTRIBUTE,
    }

    /**
     * The pairing a positive D refers to: the reference target sharing a side
     * with the reference attribute (and the other target with the other attribute).
     */
    @Serializable
    data class Reference(
        val target: String,
        val attribute: String,
        val note: String? = null,
    )

    @Serializable
    enum class Counterbalancing {
        /** Each session shuffles, independently, which target and which attribute start on the left. */
        @SerialName("randomSides") RANDOM_SIDES,

        /**
         * The attributes keep the sides of the definition (first on the left);
         * each session draws at random which target starts on the left, and
         * with it which pairing comes first.
         */
        @SerialName("randomPairingOrder") RANDOM_PAIRING_ORDER,

        /** Always the order of the definition: first target and first attribute on the left. */
        @SerialName("fixed") FIXED,
    }

    /**
     * A block lists the slots shown on each side. Slots are `T1`/`T2` (the two
     * targets) and `A1`/`A2` (the two attributes), in the order chosen for the
     * session. In a single-target test one of `T1`/`T2` is empty.
     */
    @Serializable
    data class BlockDefinition(
        val left: List<Slot>,
        val right: List<Slot>,
        val trials: Int,
        /**
         * Single-target tests only: how many trials of each kind a mini-block
         * has. Without it every category gets the same share of the block.
         */
        val proportions: Proportions? = null,
    )

    /**
     * The make-up of one mini-block of a combined single-target block. The
     * block is built from mini-blocks of this size, each shuffled on its own,
     * so the proportions hold throughout the block. Giving more trials to the
     * attribute that is alone on its side keeps the two responses from being
     * too unbalanced (7 : 7 : 10 gives 58% and 42%).
     */
    @Serializable
    data class Proportions(
        /** Trials of the target. */
        val target: Int,
        /** Trials of the attribute on the target's side. */
        val pairedAttribute: Int,
        /** Trials of the attribute alone on the other side. */
        val otherAttribute: Int,
    ) {
        val total: Int get() = target + pairedAttribute + otherAttribute
    }

    @Serializable
    enum class Slot { T1, T2, A1, A2 }

    @Serializable
    data class ScoringRules(
        val method: String,
        /** 1-based block numbers: each pair is (first pairing, reversed pairing). */
        val pairs: List<List<Int>>,
        val dropAboveMs: Double,
        /** Trials faster than this are left out of the score. Optional: none are, without it. */
        val dropBelowMs: Double? = null,
        /** How the pairs are combined. Optional: [Pooling.PER_PAIR] without it. */
        val pooling: Pooling? = null,
        val fastBelowMs: Double,
        val maxFastProportion: Double,
        val standardDeviation: StandardDeviation,
        /** Band limits for |D|, ascending: little-or-none / slight / moderate / strong. */
        val thresholds: List<Double>,
    ) {
        @Serializable
        enum class StandardDeviation {
            @SerialName("population") POPULATION,
            @SerialName("sample") SAMPLE,
        }

        @Serializable
        enum class Pooling {
            /** One ratio per pair of blocks; D is their mean. The default. */
            @SerialName("perPair") PER_PAIR,

            /** One ratio over all the first blocks together and all the second blocks together. */
            @SerialName("pooled") POOLED,
        }
    }

    @Serializable
    data class Texts(
        val title: String,
        /** One or two sentences saying what the test measures, for a list of tests. Optional. */
        val about: String? = null,
        val testType: String,
        val enterParticipantName: String,
        val participantName: String,
        val unknownParticipant: String,
        val start: String,
        /** The file's `continue`, which is a reserved word in Kotlin. */
        @SerialName("continue") val continueText: String,
        val left: String,
        val right: String,
        val or: String,
        val yourScore: String,
        val whichSuggests: String,
        val notValid: String,
        val moreInfo: String,
        /** One text per block, shown before it. */
        val instructions: List<String>,
        /**
         * Seven texts, from a strong association in the reference direction
         * to a strong association in the opposite direction.
         */
        val interpretation: List<String>,
    )

    val languages: List<String> get() = texts.keys.sorted()

    val targets: List<Category> get() = categories.filter { it.role == Role.TARGET }
    val attributes: List<Category> get() = categories.filter { it.role == Role.ATTRIBUTE }

    /** A Single-Target IAT: one target, sorted with two attributes. */
    val isSingleTarget: Boolean get() = targets.size == 1

    /**
     * How many categories a block shows. In a single-target test the empty
     * target slot does not count.
     */
    fun categoriesShown(block: BlockDefinition): Int {
        val slots = block.left + block.right
        val showsBothTargetSlots = Slot.T1 in slots && Slot.T2 in slots
        return slots.size - if (isSingleTarget && showsBothTargetSlots) 1 else 0
    }

    fun category(id: String): Category? = categories.firstOrNull { it.id == id }

    /**
     * What a category shows in a language: its words of that language, then
     * its pictures by name.
     */
    fun stimuli(category: Category, language: String): List<String> =
        category.stimuli[language].orEmpty() + category.pictures.orEmpty()

    /**
     * The picture a stimulus stands for; nothing when the stimulus is a
     * word. A picture's name is never also a word of the test.
     */
    fun picture(stimulus: String): Picture? = pictures?.get(stimulus)

    /** Whether the test has any picture, and so a file of version 2. */
    val hasPictures: Boolean
        get() = !pictures.isNullOrEmpty() || categories.any { !it.pictures.isNullOrEmpty() }

    /**
     * The best language for a list of preferred language tags, most wanted
     * first, such as the device's locales (`"it-IT"` matches `"it"`).
     */
    fun language(preferred: List<String>): String {
        for (tag in preferred) {
            val code = tag.lowercase().split('-', '_').firstOrNull { it.isNotEmpty() } ?: continue
            if (code in texts) return code
        }
        return defaultLanguage
    }

    /** The test's name in a language, falling back to the default language and then the id. */
    fun displayName(language: String): String = name[language] ?: name[defaultLanguage] ?: id

    /**
     * The same test with every block cut down to one trial per category:
     * a quick run to look at a test, not one to score.
     */
    fun shortened(): TestDefinition =
        copy(blocks = blocks.map { it.copy(trials = categoriesShown(it), proportions = null) })

    /**
     * Throws the first of [problems], or [DefinitionException.UnsupportedFormat]
     * for a file of another format or version.
     */
    fun validate() {
        if (format != FORMAT || formatVersion !in FORMAT_VERSIONS) {
            throw DefinitionException.UnsupportedFormat(format, formatVersion)
        }
        problems().firstOrNull()?.let { throw DefinitionException.Invalid(it.sentence) }
    }

    /**
     * Everything that keeps the definition from being used. Empty when the
     * definition is valid. The format and its version are checked by
     * [validate]. Each problem has the code and the values of the shared
     * cases, and a sentence in plain words, the one the iOS core gives.
     *
     * The core cannot tell whether a picture can be drawn: that takes the
     * platform. [canShow] is asked for every picture whose bytes pass the
     * rules of the format, and a picture it refuses is `unreadablePicture`.
     * An app passes its own decoder; without one the question is not asked.
     */
    fun problems(canShow: ((ByteArray) -> Boolean)? = null): List<Problem> {
        val problems = mutableListOf<Problem>()
        fun add(code: Problem.Code, sentence: String, vararg values: Pair<String, Any>) {
            problems += Problem(code, sentence, values.toMap())
        }

        if (!ID_PATTERN.matches(id)) {
            add(Problem.Code.INVALID_ID, "the id “$id” must be 1 to 64 lowercase letters, digits or hyphens, starting with a letter or digit")
        }
        if (version.isBlankText()) add(Problem.Code.MISSING_VERSION, "the version is empty")

        if (targets.size !in 1..2 || attributes.size != 2) {
            add(Problem.Code.WRONG_CATEGORIES, "a test needs one or two target categories and exactly two attribute categories")
        }
        if (categories.map { it.id }.toSet().size != categories.size) {
            add(Problem.Code.REPEATED_CATEGORY, "category ids must be unique")
        }
        for (category in categories) {
            if (!ID_PATTERN.matches(category.id)) {
                add(
                    Problem.Code.INVALID_CATEGORY_ID,
                    "the category id “${category.id}” must be 1 to 64 lowercase letters, digits or hyphens",
                    "category" to category.id,
                )
            }
        }

        if (texts.isEmpty()) add(Problem.Code.NO_TEXTS, "there are no texts in any language")
        if (defaultLanguage !in texts) {
            add(
                Problem.Code.DEFAULT_LANGUAGE_WITHOUT_TEXTS,
                "no texts for the default language $defaultLanguage", "language" to defaultLanguage,
            )
        }
        if (name[defaultLanguage]?.isBlankText() != false) {
            add(
                Problem.Code.MISSING_NAME,
                "the test has no name in the default language $defaultLanguage", "language" to defaultLanguage,
            )
        }
        for (language in languages) {
            val text = texts.getValue(language)
            if (!LANGUAGE_PATTERN.matches(language)) {
                add(
                    Problem.Code.INVALID_LANGUAGE,
                    "the language code “$language” must be two or three lowercase letters, such as en or it",
                    "language" to language,
                )
            }
            for (category in categories) {
                if (category.label[language]?.isBlankText() != false) {
                    add(
                        Problem.Code.MISSING_LABEL, "category ${category.id} has no label in $language",
                        "category" to category.id, "language" to language,
                    )
                }
                val words = category.stimuli[language].orEmpty()
                if (words.isEmpty() && category.pictures.isNullOrEmpty()) {
                    add(
                        Problem.Code.NO_STIMULI, "category ${category.id} has no stimuli in $language",
                        "category" to category.id, "language" to language,
                    )
                }
                if (words.any { it.isBlankText() }) {
                    add(
                        Problem.Code.EMPTY_STIMULUS, "category ${category.id} has an empty stimulus in $language",
                        "category" to category.id, "language" to language,
                    )
                }
            }
            val seen = mutableMapOf<String, String>()
            for (category in categories) {
                for (word in category.stimuli[language].orEmpty()) {
                    val other = seen[word]
                    if (other == category.id) {
                        add(
                            Problem.Code.REPEATED_STIMULUS, "category ${category.id} lists “$word” twice in $language",
                            "category" to category.id, "language" to language, "stimulus" to word,
                        )
                    } else if (other != null) {
                        add(
                            Problem.Code.SHARED_STIMULUS,
                            "a stimulus appears in more than one category in $language: “$word” ($other and ${category.id})",
                            "language" to language, "stimulus" to word, "categories" to listOf(other, category.id),
                        )
                    }
                    seen[word] = category.id
                }
            }
            if (text.instructions.size != blocks.size) {
                add(
                    Problem.Code.WRONG_INSTRUCTION_COUNT,
                    "$language needs one instruction text per block (${blocks.size})", "language" to language,
                )
            }
            if (text.interpretation.size != 2 * scoring.thresholds.size + 1) {
                add(
                    Problem.Code.WRONG_INTERPRETATION_COUNT,
                    "$language needs ${2 * scoring.thresholds.size + 1} interpretation texts", "language" to language,
                )
            }
            if (text.title.isBlankText() || text.start.isBlankText() || text.continueText.isBlankText()) {
                add(
                    Problem.Code.MISSING_TITLE_OR_BUTTONS,
                    "$language needs a title and the texts of the start and continue buttons", "language" to language,
                )
            }
        }

        problems += pictureProblems(canShow)

        if (category(reference.target)?.role != Role.TARGET || category(reference.attribute)?.role != Role.ATTRIBUTE) {
            add(Problem.Code.INVALID_REFERENCE, "the reference must name a target and an attribute")
        }

        if (blocks.isEmpty()) add(Problem.Code.NO_BLOCKS, "there are no blocks")
        for ((index, block) in blocks.withIndex()) {
            val number = index + 1
            val slots = block.left + block.right
            if (block.left.isEmpty() || block.right.isEmpty() || slots.toSet().size != slots.size) {
                add(Problem.Code.INVALID_SIDES, "block $number must show different slots on both sides", "block" to number)
                continue
            }
            var shown = slots.size
            if (isSingleTarget) {
                val leftTarget = block.left.any { it.isTarget }
                val rightTarget = block.right.any { it.isTarget }
                if ((Slot.T1 in slots) != (Slot.T2 in slots) || (Slot.T1 in slots && leftTarget != rightTarget)) {
                    // One of the two slots is empty and the session decides which,
                    // so a block that shows the target must offer both sides.
                    add(
                        Problem.Code.SINGLE_TARGET_SLOTS,
                        "block $number: with a single target, a block that shows it needs T1 on one side and T2 on the other",
                        "block" to number,
                    )
                    continue
                }
                if (block.left.none { it.isAttribute } || block.right.none { it.isAttribute }) {
                    add(
                        Problem.Code.SINGLE_TARGET_NEEDS_ATTRIBUTES,
                        "block $number: with a single target, each side needs an attribute", "block" to number,
                    )
                    continue
                }
                shown = categoriesShown(block)
            }
            val proportions = block.proportions
            if (proportions != null) {
                if (!isSingleTarget || shown != 3) {
                    add(
                        Problem.Code.PROPORTIONS_NOT_ALLOWED,
                        "block $number: proportions are for blocks that show a single target with both attributes",
                        "block" to number,
                    )
                    continue
                }
                if (proportions.target <= 0 || proportions.pairedAttribute <= 0 || proportions.otherAttribute <= 0) {
                    add(Problem.Code.INVALID_PROPORTIONS, "block $number: the proportions must be positive whole numbers", "block" to number)
                } else if (block.trials <= 0 || block.trials % proportions.total != 0) {
                    add(
                        Problem.Code.UNEVEN_MINI_BLOCKS,
                        "block $number: ${block.trials} trials can't be split into mini-blocks of ${proportions.total}",
                        "block" to number,
                    )
                } else if (block.trials > MAX_TRIALS_PER_BLOCK) {
                    add(
                        Problem.Code.TOO_MANY_TRIALS,
                        "block $number: ${block.trials} trials is more than the limit of $MAX_TRIALS_PER_BLOCK", "block" to number,
                    )
                }
            } else if (block.trials <= 0 || block.trials % shown != 0) {
                add(
                    Problem.Code.UNEVEN_TRIALS,
                    "block $number: ${block.trials} trials can't be split evenly over $shown categories", "block" to number,
                )
            } else if (block.trials > MAX_TRIALS_PER_BLOCK) {
                add(
                    Problem.Code.TOO_MANY_TRIALS,
                    "block $number: ${block.trials} trials is more than the limit of $MAX_TRIALS_PER_BLOCK", "block" to number,
                )
            }
        }

        if (scoring.method != "greenwald2003") {
            add(Problem.Code.UNKNOWN_SCORING_METHOD, "unknown scoring method ${scoring.method}")
        }
        val thresholds = scoring.thresholds
        if (thresholds.isEmpty() || thresholds.any { !(it > 0) } || thresholds.zipWithNext().any { (a, b) -> a >= b }) {
            add(Problem.Code.INVALID_THRESHOLDS, "scoring thresholds must be positive and ascending")
        }
        if (!(scoring.fastBelowMs >= 0 && scoring.dropAboveMs > scoring.fastBelowMs)) {
            add(Problem.Code.INVALID_LATENCY_LIMITS, "scoring: dropAboveMs must be larger than fastBelowMs, and neither may be negative")
        }
        val low = scoring.dropBelowMs
        if (low != null && !(low >= 0 && low < scoring.dropAboveMs)) {
            add(Problem.Code.INVALID_DROP_BELOW, "scoring: dropBelowMs must be between 0 and dropAboveMs")
        }
        if (!(scoring.maxFastProportion >= 0 && scoring.maxFastProportion <= 1)) {
            add(Problem.Code.INVALID_FAST_PROPORTION, "scoring: maxFastProportion must be between 0 and 1")
        }
        if (interTrialIntervalMs !in 0..MAX_INTER_TRIAL_INTERVAL_MS) {
            add(Problem.Code.INVALID_INTER_TRIAL_INTERVAL, "interTrialIntervalMs must be between 0 and $MAX_INTER_TRIAL_INTERVAL_MS")
        }

        if (scoring.pairs.isEmpty()) add(Problem.Code.NO_SCORING_PAIRS, "scoring needs at least one pair of blocks")

        /** Whether a combined block puts the first target on the side of the first attribute. */
        fun pairsFirstSlots(block: BlockDefinition): Boolean? {
            val combined = listOf(block.left, block.right).all { side ->
                side.size == 2 && side.any { it.isTarget } && side.any { it.isAttribute }
            }
            return if (combined) (Slot.T1 in block.left) == (Slot.A1 in block.left) else null
        }
        val firstPairings = mutableListOf<Boolean>()
        val scored = mutableListOf<Int>()
        for (pair in scoring.pairs) {
            if (pair.size != 2 || pair.any { it < 1 || it > blocks.size }) {
                add(Problem.Code.INVALID_SCORING_PAIR, "each scoring pair must name two existing blocks")
                continue
            }
            scored += pair
            val first = pairsFirstSlots(blocks[pair[0] - 1])
            val second = pairsFirstSlots(blocks[pair[1] - 1])
            if (first == null || second == null) {
                add(Problem.Code.SCORED_BLOCK_NOT_COMBINED, "scored blocks must combine a target and an attribute on each side")
                continue
            }
            if (first == second) {
                add(
                    Problem.Code.PAIRING_NOT_REVERSED,
                    "scoring pair ${pair[0]} and ${pair[1]}: the second block must reverse the pairing of the first",
                    "pair" to pair,
                )
            }
            firstPairings += first
        }
        if (firstPairings.toSet().size > 1) {
            add(Problem.Code.MIXED_FIRST_PAIRINGS, "the first blocks of all scoring pairs must show the same pairing")
        }
        if (scored.toSet().size != scored.size) {
            add(Problem.Code.BLOCK_SCORED_TWICE, "a block can be in one scoring pair only")
        }
        return problems
    }

    /** What is wrong with the pictures of the definition and with the lists that name them. */
    private fun pictureProblems(canShow: ((ByteArray) -> Boolean)?): List<Problem> {
        val problems = mutableListOf<Problem>()
        fun add(code: Problem.Code, sentence: String, vararg values: Pair<String, Any>) {
            problems += Problem(code, sentence, values.toMap())
        }
        val stored = pictures.orEmpty()
        if (formatVersion < PICTURE_FORMAT_VERSION && (pictures != null || categories.any { it.pictures != null })) {
            add(Problem.Code.PICTURES_NEED_VERSION_2, "a file with pictures must be version $PICTURE_FORMAT_VERSION of the format")
        }

        val words = categories.flatMap { it.stimuli.values.flatten() }.toSet()
        val owner = mutableMapOf<String, String>()
        for (category in categories) {
            val seen = mutableSetOf<String>()
            for (name in category.pictures.orEmpty()) {
                if (name !in stored) {
                    add(
                        Problem.Code.UNKNOWN_PICTURE,
                        "category ${category.id} lists the picture “$name”, which the file does not hold",
                        "category" to category.id, "picture" to name,
                    )
                }
                val other = owner[name]
                if (!seen.add(name)) {
                    add(
                        Problem.Code.REPEATED_PICTURE, "category ${category.id} lists the picture “$name” twice",
                        "category" to category.id, "picture" to name,
                    )
                } else if (other != null) {
                    add(
                        Problem.Code.SHARED_PICTURE,
                        "a picture appears in more than one category: “$name” ($other and ${category.id})",
                        "categories" to listOf(other, category.id), "picture" to name,
                    )
                } else {
                    owner[name] = category.id
                }
            }
        }

        for (name in stored.keys.sorted()) {
            val picture = stored.getValue(name)
            if (!ID_PATTERN.matches(name)) {
                add(
                    Problem.Code.INVALID_PICTURE_NAME,
                    "the picture name “$name” must be 1 to 64 lowercase letters, digits or hyphens, starting with a letter or digit",
                    "picture" to name,
                )
            }
            val bytes = picture.bytes
            if (bytes != null && bytes.isNotEmpty() && Picture.type(bytes) == picture.type) {
                if (bytes.size > Picture.MAX_BYTES) {
                    add(
                        Problem.Code.PICTURE_TOO_LARGE,
                        "the picture “$name” is ${bytes.size / 1024} KB; a picture may be up to ${Picture.MAX_BYTES / 1024} KB",
                        "picture" to name,
                    )
                } else if (canShow != null && !canShow(bytes)) {
                    add(Problem.Code.UNREADABLE_PICTURE, "the picture “$name” cannot be shown on this device", "picture" to name)
                }
            } else {
                add(
                    Problem.Code.INVALID_PICTURE,
                    "the picture “$name” must be a PNG or JPEG file in base64, with the type that says which",
                    "picture" to name,
                )
            }
            for (language in picture.description.orEmpty().keys.sorted()) {
                if (LANGUAGE_PATTERN.matches(language)) continue
                add(
                    Problem.Code.INVALID_LANGUAGE,
                    "the picture “$name” has a description in “$language”; a language code must be two or three lowercase letters, such as en or it",
                    "language" to language, "picture" to name,
                )
            }
            if (name !in owner) add(Problem.Code.UNUSED_PICTURE, "no category lists the picture “$name”", "picture" to name)
            if (name in words) {
                add(
                    Problem.Code.PICTURE_NAMED_AS_WORD,
                    "the picture name “$name” is also one of the words; give the picture another name",
                    "picture" to name,
                )
            }
        }
        return problems
    }

    companion object {
        const val FORMAT = "open-tests/iat-definition"

        /** The version of a file without pictures, which is every file written before there were any. */
        const val SUPPORTED_FORMAT_VERSION = 1

        /** The version of a file with pictures. */
        const val PICTURE_FORMAT_VERSION = 2

        /** The versions this core reads. */
        val FORMAT_VERSIONS = SUPPORTED_FORMAT_VERSION..PICTURE_FORMAT_VERSION

        /** Limits that keep a mistyped file from producing an unusable session. */
        const val MAX_TRIALS_PER_BLOCK = 400
        const val MAX_INTER_TRIAL_INTERVAL_MS = 5000

        /** What an id may be: it becomes a file name. */
        internal val ID_PATTERN = Regex("[a-z0-9][a-z0-9-]{0,63}")
        private val LANGUAGE_PATTERN = Regex("[a-z]{2,3}")

        /** Fields this version does not know are passed over, as the iOS core does. */
        internal val json = Json { ignoreUnknownKeys = true }

        /**
         * Reads a definition and checks it. Throws [DefinitionException] for a
         * definition that cannot be used, and a
         * [kotlinx.serialization.SerializationException] for text that is not
         * a definition at all (not JSON, a field missing or of the wrong kind).
         * For a file a researcher wrote, [TestFile.read] reports everything
         * that is wrong with it at once.
         */
        fun load(text: String): TestDefinition =
            json.decodeFromString(serializer(), text).also { it.validate() }

        fun load(bytes: ByteArray): TestDefinition = load(bytes.decodeToString(throwOnInvalidSequence = true))

        /** The ids of the definitions that come with the core, in alphabetical order. */
        val bundledIds: List<String> = listOf("flowers-insects", "gender-career", "gender-science")

        /** The contents of a bundled definition file, as shipped. */
        fun bundledBytes(id: String): ByteArray {
            if (id !in bundledIds) throw DefinitionException.Invalid("no bundled definition named $id")
            val stream = TestDefinition::class.java.getResourceAsStream("/iat-definitions/$id.json")
                ?: throw DefinitionException.Invalid("no bundled definition named $id")
            return stream.use { it.readBytes() }
        }

        /** A definition that comes with the core, by id (for example `"gender-career"`). */
        fun bundled(id: String): TestDefinition = load(bundledBytes(id))

        /** Every definition that comes with the core, in the order of [bundledIds]. */
        fun allBundled(): List<TestDefinition> = bundledIds.map(::bundled)
    }
}

private val TestDefinition.Slot.isTarget: Boolean
    get() = this == TestDefinition.Slot.T1 || this == TestDefinition.Slot.T2

private val TestDefinition.Slot.isAttribute: Boolean
    get() = this == TestDefinition.Slot.A1 || this == TestDefinition.Slot.A2

sealed class DefinitionException(message: String) : Exception(message) {
    data class UnsupportedFormat(val format: String, val version: Int) :
        DefinitionException("unsupported definition format $format version $version")

    data class Invalid(val reason: String) : DefinitionException("invalid test definition: $reason")
}
