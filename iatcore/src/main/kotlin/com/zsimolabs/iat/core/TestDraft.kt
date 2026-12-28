package com.zsimolabs.iat.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.text.Normalizer
import java.util.Locale

/**
 * A test being written or changed by hand, for an editor.
 *
 * The draft holds a [TestDefinition] and changes it through functions that
 * keep it coherent: the test's id follows its name until someone types an
 * id, a category's id follows its label, and the result texts are written
 * again from the category labels until someone edits them. The blocks and
 * the scoring rules are not edited here: they come from a blank test or from
 * the test the draft was made from. Pictures are added, removed, renamed
 * and described here; making a picked photo fit is the app's.
 *
 * What a draft makes of the same steps is the same on every platform: the
 * shared cases (`draft-cases.json`) say what, and `SPEC.md` describes it
 * ("Writing a test in an editor"). Categories and blocks are given here by
 * their place in the definition, counted from 0 as in a list; the shared
 * cases count them from 1.
 */
class TestDraft private constructor(
    definition: TestDefinition,
    /**
     * Ids the test may not take: those of the tests that come with the app
     * and, for a new test, of the other tests on the device.
     */
    var takenIds: Set<String>,
    /** False when the draft changes a test that exists: its id is what identifies it. */
    val canChangeId: Boolean,
    /** The blank test of a draft that started blank, used again when a language is added. */
    private val template: Kind?,
) {
    enum class Kind(val id: String) {
        /** Two targets and two attributes, in seven blocks. */
        STANDARD("standard"),

        /** One target and two attributes (Single-Target IAT). */
        SINGLE_TARGET("single-target"),
    }

    /** A text of a language that an editor sets by its name in the test file. */
    enum class TextField(val id: String) {
        TEST_TYPE("testType"),
        ENTER_PARTICIPANT_NAME("enterParticipantName"),
        PARTICIPANT_NAME("participantName"),
        UNKNOWN_PARTICIPANT("unknownParticipant"),
        START("start"),
        CONTINUE("continue"),
        LEFT("left"),
        RIGHT("right"),
        OR("or"),
        YOUR_SCORE("yourScore"),
        WHICH_SUGGESTS("whichSuggests"),
        NOT_VALID("notValid"),
        MORE_INFO("moreInfo"),
    }

    /**
     * Something to put right before the draft can be saved. The [code] is
     * that of the shared cases; categories are given by their place in the
     * definition, counted from 0.
     */
    sealed interface Issue {
        val code: String

        data class NoName(val language: String) : Issue { override val code get() = "noName" }
        data object InvalidId : Issue { override val code get() = "invalidID" }

        /** Another test already has this id. */
        data object IdTaken : Issue { override val code get() = "idTaken" }
        data object NoVersion : Issue { override val code get() = "noVersion" }
        data class NoLabel(val category: Int, val language: String) : Issue { override val code get() = "noLabel" }
        data class NoWords(val category: Int, val language: String) : Issue { override val code get() = "noWords" }
        data class RepeatedWord(val word: String, val category: Int, val language: String) : Issue {
            override val code get() = "repeatedWord"
        }
        data class SharedWord(val word: String, val categories: List<Int>, val language: String) : Issue {
            override val code get() = "sharedWord"
        }

        /** The text of the start or of the continue button is empty. */
        data class NoButtonText(val language: String) : Issue { override val code get() = "noButtonText" }
        data class InvalidLanguage(val language: String) : Issue { override val code get() = "invalidLanguage" }

        /** A picture's name is also one of the words of the test. */
        data class PictureNamedAsWord(val picture: String) : Issue { override val code get() = "pictureNamedAsWord" }
    }

    /** Why a file cannot be added as a picture. The [code] is that of the shared cases. */
    enum class PictureRefusal(val code: String) {
        /** The file is neither a PNG nor a JPEG. */
        NOT_A_PICTURE("notAPicture"),

        /** The file is larger than a picture of a test may be. */
        PICTURE_TOO_LARGE("pictureTooLarge"),

        /** With it the pictures of the test would weigh more than [MAX_PICTURE_BYTES]. */
        TOO_MANY_PICTURES("tooManyPictures"),
    }

    var definition: TestDefinition = definition
        private set

    /** The id is written again from the name in the default language. */
    var idFollowsName: Boolean = canChangeId
        private set

    /** Languages whose result texts are written again whenever a label changes. */
    var writtenResultTexts: Set<String> = emptySet()
        private set

    // region Name, id, version

    /** Sets the name and the title participants see, which an editor shows as one. */
    fun setName(name: String, language: String) {
        val texts = definition.texts[language] ?: return
        definition = definition.copy(
            name = definition.name + (language to name),
            texts = definition.texts + (language to texts.copy(title = name)),
        )
        if (idFollowsName && language == definition.defaultLanguage) {
            definition = definition.copy(id = freeId(slug(name)))
        }
    }

    /** Sets the id as typed. From then on it no longer follows the name. */
    fun setId(id: String) {
        if (!canChangeId) return
        idFollowsName = false
        definition = definition.copy(id = id)
    }

    fun setVersion(version: String) {
        definition = definition.copy(version = version)
    }

    fun setLicense(license: String) {
        definition = definition.copy(license = license)
    }

    fun setSources(sources: List<String>) {
        definition = definition.copy(sources = sources)
    }

    // endregion
    // region Categories

    /**
     * Sets a category's label. In the default language the category's id
     * follows, because the id is what the data files show.
     */
    fun setLabel(label: String, category: Int, language: String) {
        val current = definition.categories.getOrNull(category) ?: return
        if (language !in definition.texts) return
        replaceCategory(category, current.copy(label = current.label + (language to label)))
        if (language == definition.defaultLanguage) renameCategory(category, label)
        if (language in writtenResultTexts) writeResultTexts(language)
    }

    fun setWords(words: List<String>, category: Int, language: String) {
        val current = definition.categories.getOrNull(category) ?: return
        if (language !in definition.texts) return
        replaceCategory(category, current.copy(stimuli = current.stimuli + (language to words)))
    }

    /** Which pairing a positive score stands for. */
    fun setReference(target: String, attribute: String) {
        if (definition.category(target)?.role != TestDefinition.Role.TARGET) return
        if (definition.category(attribute)?.role != TestDefinition.Role.ATTRIBUTE) return
        definition = definition.copy(reference = definition.reference.copy(target = target, attribute = attribute))
        writtenResultTexts.forEach(::writeResultTexts)
    }

    // endregion
    // region Pictures

    /**
     * Why a file cannot be added as a picture; nothing when it can. An
     * editor first makes a picked photo fit: see the README.
     */
    fun pictureRefusal(file: ByteArray): PictureRefusal? {
        if (file.isEmpty() || TestDefinition.Picture.type(file) == null) return PictureRefusal.NOT_A_PICTURE
        if (file.size > TestDefinition.Picture.MAX_BYTES) return PictureRefusal.PICTURE_TOO_LARGE
        val stored = definition.pictures.orEmpty().values.sumOf { (it.bytes?.size ?: 0).toLong() }
        return if (stored + file.size > MAX_PICTURE_BYTES) PictureRefusal.TOO_MANY_PICTURES else null
    }

    /**
     * Adds a picture at the end of a category's pictures, under a name made
     * from [wanted]: "apple", or "apple-2", "apple-3" and so on when a
     * picture or a word of the test is called that already. Gives the name,
     * or nothing when the file is refused or the category is not there.
     */
    fun addPicture(file: ByteArray, wanted: String, category: Int): String? {
        val current = definition.categories.getOrNull(category) ?: return null
        if (pictureRefusal(file) != null) return null
        val picture = TestDefinition.Picture.of(file) ?: return null
        val base = pictureName(wanted)
        val words = allWords
        val stored = definition.pictures.orEmpty()
        var name = base
        var number = 2
        while (name in stored || name in words) {
            name = "$base-$number"
            number += 1
        }
        definition = definition.copy(
            pictures = stored + (name to picture),
            categories = definition.categories.replaced(category, current.copy(pictures = current.pictures.orEmpty() + name)),
        )
        return name
    }

    /** Takes a picture out of the test and out of every category that lists it. False when none has it. */
    fun removePicture(name: String): Boolean {
        val listed = definition.categories.any { name in it.pictures.orEmpty() }
        if (definition.pictures?.containsKey(name) != true && !listed) return false
        definition = definition.copy(
            pictures = definition.pictures?.minus(name),
            categories = definition.categories.map { category -> category.copy(pictures = category.pictures?.filter { it != name }) },
        )
        return true
    }

    /**
     * Gives a picture the name made from a text, which is what the data
     * files show for it. Gives the name the picture has now; nothing, and
     * nothing changes, when there is no such picture, the text gives no
     * name, or another picture or a word of the test is called that.
     */
    fun renamePicture(name: String, text: String): String? {
        val stored = definition.pictures.orEmpty()
        val picture = stored[name] ?: return null
        val new = slug(text)
        if (new == name) return name
        if (new.isEmpty() || new in stored || new in allWords) return null
        definition = definition.copy(
            pictures = stored - name + (new to picture),
            categories = definition.categories.map { category ->
                category.copy(pictures = category.pictures?.map { if (it == name) new else it })
            },
        )
        return new
    }

    /**
     * Says what a picture shows, in a language of the test, for screen
     * readers and lists. A blank description is left out of the file.
     */
    fun setPictureDescription(text: String, picture: String, language: String) {
        val stored = definition.pictures.orEmpty()
        val current = stored[picture] ?: return
        if (language !in definition.texts) return
        val description = current.description.orEmpty().let { if (text.isBlankText()) it - language else it + (language to text) }
        definition = definition.copy(pictures = stored + (picture to current.copy(description = description.ifEmpty { null })))
    }

    /** Every word of the test, in every language. */
    private val allWords: Set<String>
        get() = definition.categories.flatMapTo(mutableSetOf()) { category -> category.stimuli.values.flatten() }

    // endregion
    // region Texts

    fun setText(text: String, field: TextField, language: String) = changeTexts(language) {
        when (field) {
            TextField.TEST_TYPE -> it.copy(testType = text)
            TextField.ENTER_PARTICIPANT_NAME -> it.copy(enterParticipantName = text)
            TextField.PARTICIPANT_NAME -> it.copy(participantName = text)
            TextField.UNKNOWN_PARTICIPANT -> it.copy(unknownParticipant = text)
            TextField.START -> it.copy(start = text)
            TextField.CONTINUE -> it.copy(continueText = text)
            TextField.LEFT -> it.copy(left = text)
            TextField.RIGHT -> it.copy(right = text)
            TextField.OR -> it.copy(or = text)
            TextField.YOUR_SCORE -> it.copy(yourScore = text)
            TextField.WHICH_SUGGESTS -> it.copy(whichSuggests = text)
            TextField.NOT_VALID -> it.copy(notValid = text)
            TextField.MORE_INFO -> it.copy(moreInfo = text)
        }
    }

    /** The optional description of the test. An empty one is left out of the file. */
    fun setAbout(about: String, language: String) = changeTexts(language) { it.copy(about = about.takeUnless { it.isBlankText() }) }

    fun setInstructions(text: String, block: Int, language: String) = changeTexts(language) {
        if (block !in it.instructions.indices) it else it.copy(instructions = it.instructions.replaced(block, text))
    }

    /**
     * Sets one of the result texts by hand. The texts of that language are
     * then no longer written again when a label changes.
     */
    fun setResultText(text: String, band: Int, language: String) {
        val texts = definition.texts[language] ?: return
        if (band !in texts.interpretation.indices) return
        changeTexts(language) { it.copy(interpretation = it.interpretation.replaced(band, text)) }
        writtenResultTexts = writtenResultTexts - language
    }

    /**
     * Whether the result texts of a language can be written from the
     * category labels: there are patterns for English and Italian.
     */
    fun canWriteResultTexts(language: String): Boolean = patterns(language) != null && language in definition.texts

    /**
     * Writes the result texts of a language from the category labels, and
     * keeps them in step with the labels until one is edited by hand.
     * False when there are no patterns for the language.
     */
    fun writeResultTexts(language: String): Boolean {
        val patterns = patterns(language) ?: return false
        if (language !in definition.texts) return false
        fun label(category: TestDefinition.Category?) = category?.label?.get(language).orEmpty().trim { it.isSpace() }
        val reference = definition.reference
        val values = mapOf(
            "{target}" to label(definition.category(reference.target)),
            "{otherTarget}" to label(definition.targets.firstOrNull { it.id != reference.target }),
            "{attribute}" to label(definition.category(reference.attribute)),
            "{otherAttribute}" to label(definition.attributes.firstOrNull { it.id != reference.attribute }),
        )
        changeTexts(language) { texts ->
            texts.copy(interpretation = patterns.map { pattern -> PLACE.replace(pattern) { values.getValue(it.value) } })
        }
        writtenResultTexts = writtenResultTexts + language
        return true
    }

    private fun patterns(language: String): List<String>? {
        val kind = if (definition.isSingleTarget) Kind.SINGLE_TARGET else Kind.STANDARD
        return Template.of(kind).resultTexts[language]?.takeIf { it.size == 2 * definition.scoring.thresholds.size + 1 }
    }

    // endregion
    // region Languages

    /**
     * Adds a language. Names, labels and words start as copies of the
     * default language, to be translated. The other texts come from the
     * blank test when the draft started blank and the blank test has the
     * language; otherwise they are copies too. False when the code is not a
     * language code or the language is there already.
     */
    fun addLanguage(code: String): Boolean {
        val source = definition.defaultLanguage
        val copied = definition.texts[source] ?: return false
        if (!isLanguageCode(code) || code in definition.texts) return false
        val translated = template?.let { Template.of(it).definition.texts[code] }
        val texts = translated?.copy(title = copied.title, about = copied.about) ?: copied
        definition = definition.copy(
            texts = definition.texts + (code to texts),
            name = definition.name[source]?.let { definition.name + (code to it) } ?: definition.name,
            categories = definition.categories.map { category ->
                category.copy(
                    label = category.label[source]?.let { category.label + (code to it) } ?: category.label,
                    stimuli = category.stimuli[source]?.let { category.stimuli + (code to it) } ?: category.stimuli,
                )
            },
        )
        if (translated != null || source in writtenResultTexts) writeResultTexts(code)
        return true
    }

    /**
     * Removes a language, unless it is the only one. When the default
     * language goes, the first of the others takes its place.
     */
    fun removeLanguage(code: String): Boolean {
        if (code !in definition.texts || definition.texts.size <= 1) return false
        definition = definition.copy(
            texts = definition.texts - code,
            name = definition.name - code,
            categories = definition.categories.map { it.copy(label = it.label - code, stimuli = it.stimuli - code) },
            // A picture's description in that language goes too, and with the last one the description itself.
            pictures = definition.pictures?.mapValues { (_, picture) ->
                if (picture.description?.containsKey(code) == true) {
                    picture.copy(description = (picture.description - code).ifEmpty { null })
                } else {
                    picture
                }
            },
        )
        writtenResultTexts = writtenResultTexts - code
        if (definition.defaultLanguage == code) definition = definition.copy(defaultLanguage = definition.languages[0])
        return true
    }

    // endregion
    // region Checking and saving

    /** What is still to put right, in the order an editor shows its fields. */
    val issues: List<Issue>
        get() {
            val issues = mutableListOf<Issue>()
            val languages = definition.languages
            languages.filterNot(::isLanguageCode).mapTo(issues) { Issue.InvalidLanguage(it) }
            for (language in languages) {
                val isDefault = language == definition.defaultLanguage
                if (definition.texts[language]?.title.orEmpty().isBlankText() ||
                    (isDefault && definition.name[language].orEmpty().isBlankText())
                ) {
                    issues += Issue.NoName(language)
                }
            }
            if (!TestDefinition.ID_PATTERN.matches(definition.id)) {
                issues += Issue.InvalidId
            } else if (canChangeId && definition.id in takenIds) {
                issues += Issue.IdTaken
            }
            if (definition.version.isBlankText()) issues += Issue.NoVersion
            for (language in languages) {
                val owner = mutableMapOf<String, Int>()
                definition.categories.forEachIndexed { index, category ->
                    if (category.label[language].orEmpty().isBlankText()) issues += Issue.NoLabel(index, language)
                    val words = category.stimuli[language].orEmpty()
                    if ((words.isEmpty() && category.pictures.isNullOrEmpty()) || words.any { it.isBlankText() }) {
                        issues += Issue.NoWords(index, language)
                    }
                    for (word in words) {
                        val other = owner[word]
                        if (other == index) {
                            issues += Issue.RepeatedWord(word, index, language)
                        } else if (other != null) {
                            issues += Issue.SharedWord(word, listOf(other, index), language)
                        }
                        owner[word] = index
                    }
                }
                val texts = definition.texts[language]
                if (texts != null && (texts.start.isBlankText() || texts.continueText.isBlankText())) issues += Issue.NoButtonText(language)
            }
            val words = allWords
            definition.pictures.orEmpty().keys.sorted().filter { it in words }.mapTo(issues) { Issue.PictureNamedAsWord(it) }
            return issues
        }

    /**
     * Problems of the definition that [issues] does not describe. An editor
     * cannot cause them; they would come from the test the draft started from.
     */
    val otherProblems: List<Problem> get() = if (issues.isEmpty()) cleanDefinition.problems() else emptyList()

    val isReady: Boolean get() = issues.isEmpty() && otherProblems.isEmpty()

    /**
     * The definition as it will be saved: names, labels and words without
     * spaces around them.
     */
    val cleanDefinition: TestDefinition
        get() = definition.copy(
            // A test without pictures is written as version 1, which every app reads,
            // and then without the empty lists a file of version 1 may not have.
            formatVersion = if (definition.hasPictures) TestDefinition.PICTURE_FORMAT_VERSION else TestDefinition.SUPPORTED_FORMAT_VERSION,
            pictures = definition.pictures.takeIf { definition.hasPictures }?.mapValues { (_, picture) ->
                val description = picture.description ?: return@mapValues picture
                val kept = description.mapValues { it.value.trimmed() }.filterValues { it.isNotEmpty() }
                // A picture that came with an empty description stays as it came.
                picture.copy(description = if (kept.isEmpty() && description.isNotEmpty()) null else kept)
            },
            version = definition.version.trimmed(),
            license = definition.license.trimmed(),
            name = definition.name.mapValues { it.value.trimmed() },
            categories = definition.categories.map { category ->
                category.copy(
                    label = category.label.mapValues { it.value.trimmed() },
                    stimuli = category.stimuli.mapValues { words -> words.value.map { it.trimmed() } },
                    pictures = category.pictures.takeIf { definition.hasPictures },
                )
            },
            texts = definition.texts.mapValues { it.value.copy(title = it.value.title.trimmed()) },
        )

    /** The file of the test, ready to be kept or shared. */
    fun fileBytes(): ByteArray = cleanDefinition.fileBytes()

    // endregion

    private fun changeTexts(language: String, change: (TestDefinition.Texts) -> TestDefinition.Texts) {
        val texts = definition.texts[language] ?: return
        definition = definition.copy(texts = definition.texts + (language to change(texts)))
    }

    private fun replaceCategory(index: Int, category: TestDefinition.Category) {
        definition = definition.copy(categories = definition.categories.replaced(index, category))
    }

    /** `wanted`, or `wanted-2`, `wanted-3` and so on when another test has it. */
    private fun freeId(wanted: String): String {
        val base = wanted.ifEmpty { NEW_TEST_ID }
        var id = base
        var number = 2
        while (id in takenIds) {
            id = "$base-$number"
            number += 1
        }
        return id
    }

    private fun renameCategory(index: Int, label: String) {
        val category = definition.categories[index]
        // A label that gives no letters or digits: "target-1", "attribute-2".
        val base = slug(label).ifEmpty {
            val place = definition.categories.take(index + 1).count { it.role == category.role }
            "${if (category.role == TestDefinition.Role.TARGET) "target" else "attribute"}-$place"
        }
        var id = base
        var number = 2
        while (definition.categories.withIndex().any { it.index != index && it.value.id == id }) {
            id = "$base-$number"
            number += 1
        }
        if (id == category.id) return
        val reference = definition.reference
        definition = definition.copy(
            categories = definition.categories.replaced(index, category.copy(id = id)),
            reference = reference.copy(
                target = if (reference.target == category.id) id else reference.target,
                attribute = if (reference.attribute == category.id) id else reference.attribute,
            ),
        )
    }

    companion object {
        internal const val NEW_TEST_ID = "new-test"

        /**
         * Writes a text in Latin letters, "чай" as "čaj". Plain Java has no
         * rules for this and the system does: an app gives its own here once,
         * when it starts.
         */
        @Volatile
        var latinLetters: (String) -> String = { it }

        /**
         * The most the files of a test's pictures may weigh together, in
         * bytes, for an editor to add one more: 6 MB. In base64 that is 8 MB
         * of the 10 MB a test file may be, which leaves room for the rest.
         */
        const val MAX_PICTURE_BYTES = 6 * 1_048_576

        /**
         * The name a picture gets from a text, such as the name of its
         * file: made like an id, and "picture" when the text gives none.
         */
        fun pictureName(text: String): String = slug(text).ifEmpty { "picture" }
        private val PLACE = Regex("""\{(target|otherTarget|attribute|otherAttribute)\}""")
        private val LANGUAGE_CODE = Regex("[a-z]{2,3}")
        private val LIST_BREAK = Regex("""\r\n|[\n\r\u000B\u000C\u0085\u2028\u2029,;]""")

        /**
         * A blank test of a kind, in one language. A language the blank
         * tests do not have starts from the English texts.
         */
        fun blank(kind: Kind, language: String, takenIds: Set<String> = emptySet()): TestDraft {
            val blank = Template.of(kind).definition
            val source = if (language in blank.texts) language else "en"
            val definition = blank.copy(
                name = mapOf(language to blank.name[source].orEmpty()),
                texts = mapOf(language to blank.texts.getValue(source)),
                categories = blank.categories.map { it.copy(label = mapOf(language to ""), stimuli = mapOf(language to emptyList())) },
                defaultLanguage = language,
            )
            return TestDraft(definition, takenIds, canChangeId = true, template = kind).apply {
                this.definition = this.definition.copy(id = freeId(NEW_TEST_ID))
                writeResultTexts(language)
            }
        }

        /**
         * A copy of a test, to change into a new one. [copySuffix] is added
         * to the name in every language, such as "(copy)".
         */
        fun copyOf(source: TestDefinition, copySuffix: String = "(copy)", takenIds: Set<String> = emptySet()): TestDraft {
            val definition = source.copy(
                name = source.name.mapValues { "${it.value} $copySuffix" },
                version = "1.0.0",
                reference = source.reference.copy(note = null),
                sources = source.sources +
                    "Based on “${source.displayName(source.defaultLanguage)}” (${source.id}, version ${source.version}).",
            )
            return TestDraft(definition, takenIds, canChangeId = true, template = null).apply {
                this.definition = definition.copy(id = freeId(slug(definition.name[definition.defaultLanguage].orEmpty())))
            }
        }

        /** A test that exists, to change in place. Its id stays. */
        fun editing(definition: TestDefinition): TestDraft =
            TestDraft(definition, emptySet(), canChangeId = false, template = null)

        fun isLanguageCode(code: String): Boolean = LANGUAGE_CODE.matches(code)

        /**
         * The words of a list someone typed or pasted: one on each line, or
         * separated by commas or semicolons.
         */
        fun words(text: String): List<String> = text.split(LIST_BREAK).map { it.trim { it.isSpace() } }.filter { it.isNotEmpty() }

        /**
         * Lowercase letters, digits and hyphens made from a name: "Tè e
         * caffè" gives "te-e-caffe". Letters lose their accents; whatever
         * lies between letters and digits becomes one hyphen.
         *
         * A name in another script than the Latin one is first turned into
         * Latin letters by [latinLetters]; without it, it gives nothing.
         */
        fun slug(text: String, maxLength: Int = 56): String {
            // Kotlin has no full case folding: lowercase, and the one letter that folds to two.
            val folded = latinLetters(text).lowercase(Locale.ROOT).replace("ß", "ss")
            val plain = Normalizer.normalize(folded, Normalizer.Form.NFKD)
            val slug = StringBuilder()
            var gap = false
            for (character in plain) {
                if (Character.getType(character) == Character.NON_SPACING_MARK.toInt()) continue
                if (character in 'a'..'z' || character in '0'..'9') {
                    if (gap && slug.isNotEmpty()) slug.append('-')
                    slug.append(character)
                    gap = false
                } else {
                    gap = true
                }
                if (slug.length >= maxLength) break
            }
            return slug.toString()
        }
    }
}

/**
 * A blank test of one kind, with its texts in the languages of the app, and
 * the patterns its result texts are written from: by language, seven texts
 * with `{target}`, `{otherTarget}`, `{attribute}` and `{otherAttribute}`
 * where the labels go.
 */
@Serializable
internal data class Template(val definition: TestDefinition, val resultTexts: Map<String, List<String>>) {
    companion object {
        private val loaded = TestDraft.Kind.entries.associateWith { kind ->
            // The blank tests come with the core and are checked by its tests.
            val stream = checkNotNull(Template::class.java.getResourceAsStream("/iat-templates/${kind.id}.json")) {
                "The blank test “${kind.id}” is missing."
            }
            TestDefinition.json.decodeFromString(serializer(), stream.use { it.readBytes() }.decodeToString())
        }

        fun of(kind: TestDraft.Kind): Template = loaded.getValue(kind)
    }
}

private val fileJson = Json {
    explicitNulls = false
    prettyPrint = true
    prettyPrintIndent = "  "
}

/**
 * The file for this definition: JSON with its fields in the order of the
 * alphabet, so that the same definition always gives the same bytes and the
 * same fingerprint. A whole number is written without a fraction.
 */
fun TestDefinition.fileBytes(): ByteArray = tidyFile(TestDefinition.serializer(), this)

/** A value as the text of a file, its fields in the order of the alphabet. */
internal fun <T> tidyFile(serializer: KSerializer<T>, value: T): ByteArray {
    fun tidy(element: JsonElement): JsonElement = when (element) {
        is JsonObject -> JsonObject(element.toSortedMap().mapValues { tidy(it.value) })
        is JsonArray -> JsonArray(element.map(::tidy))
        is JsonPrimitive -> {
            val number = if (element.isString) null else element.doubleOrNull
            if (number != null && number == Math.rint(number) && Math.abs(number) < 9e15) JsonPrimitive(number.toLong()) else element
        }
    }
    val tree = tidy(fileJson.encodeToJsonElement(serializer, value))
    return (fileJson.encodeToString(JsonElement.serializer(), tree) + "\n").encodeToByteArray()
}

private fun <T> List<T>.replaced(index: Int, value: T): List<T> = toMutableList().also { it[index] = value }
