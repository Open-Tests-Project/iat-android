package com.zsimolabs.iat.app

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zsimolabs.iat.core.Problem
import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.TestDraft
import com.zsimolabs.iat.core.trimmed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * One use of the editor: the test being written, held in one place for all
 * of its screens, which follow every change made through [change]. The rules
 * of what a change does are the core's, in [TestDraft].
 */
class EditorSession(private val draft: TestDraft, preferredLanguage: String) {
    private var changes by mutableIntStateOf(0)
    private val original = draft.definition

    /** The language being edited. */
    var language: String by mutableStateOf(draft.definition.language(listOf(preferredLanguage)))

    val definition: TestDefinition get() = changes.let { draft.definition }
    val texts: TestDefinition.Texts get() = definition.texts.getValue(language)
    val isNew: Boolean get() = draft.canChangeId
    val isChanged: Boolean get() = definition != original

    /** What is still to put right. */
    val issues: List<TestDraft.Issue> by derivedStateOf { changes.let { draft.issues } }

    /** What the editor cannot cause: it came with the test the draft started from. */
    val otherProblems: List<Problem> by derivedStateOf { changes.let { draft.otherProblems } }
    val isReady: Boolean get() = issues.isEmpty() && otherProblems.isEmpty()

    fun <T> change(edit: TestDraft.() -> T): T = draft.edit().also { changes += 1 }

    fun canWriteResultTexts(): Boolean = changes.let { draft.canWriteResultTexts(language) }

    /** The file to save. With pictures it takes a while: not for the main thread. */
    fun fileBytes(): ByteArray = draft.fileBytes()

    /** The test with every block cut short, to look at it. */
    fun shortTest(): TestDefinition = draft.cleanDefinition.shortened()

    fun removeLanguage(code: String) {
        change { removeLanguage(code) }
        if (language !in definition.texts) language = definition.defaultLanguage
    }

    // region Pictures being added

    /** A picture someone picked: a name to start from, and how to read its file. */
    class Picked(val name: String, val read: () -> ByteArray?)

    /** How many of the last pictures picked for a category could not be taken. */
    class Refused(val unreadable: Int, val leftOut: Int)

    /** The category pictures are being added to; nothing the rest of the time. */
    var addingTo: Int? by mutableStateOf(null)
        private set

    var refused: Map<Int, Refused> by mutableStateOf(emptyMap())
        private set

    // The pictures picked are all added, also when the screen of the category is left meanwhile.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Makes each picked picture fit and adds it, one after the other. */
    fun addPictures(picked: List<Picked>, category: Int) {
        if (picked.isEmpty() || addingTo != null) return
        addingTo = category
        refused = refused - category
        scope.launch {
            var unreadable = 0
            var leftOut = 0
            for (picture in picked) {
                val file = withContext(Dispatchers.Default) { picture.read()?.let { PictureMaker.file(it) } }
                when (if (file == null) TestDraft.PictureRefusal.NOT_A_PICTURE else change { pictureRefusal(file) }) {
                    null -> change { addPicture(file!!, picture.name, category) }
                    TestDraft.PictureRefusal.TOO_MANY_PICTURES -> leftOut += 1
                    else -> unreadable += 1
                }
            }
            if (unreadable + leftOut > 0) refused = refused + (category to Refused(unreadable, leftOut))
            addingTo = null
        }
    }

    // endregion

    private val scrolls = mutableMapOf<String, ScrollState>()

    /** Where a page of the editor was left, to find it there again. */
    fun scroll(page: String): ScrollState = scrolls.getOrPut(page) { ScrollState(0) }

    /** The editor was left: whatever was still being added is not wanted any more. */
    fun close() = scope.cancel()
}

/** What the editor calls the parts of a test, in the language of the app. */
class EditorWords(private val strings: Strings, private val appLanguage: String) {
    /** "Target 1", "Attribute 2": what a category is called before it has a label. */
    fun role(index: Int, definition: TestDefinition): String {
        val category = definition.categories[index]
        val word = if (category.role == TestDefinition.Role.TARGET) strings.target else strings.attribute
        if (definition.categories.count { it.role == category.role } == 1) return word
        return "$word ${definition.categories.take(index + 1).count { it.role == category.role }}"
    }

    /** A category by its label, or by its role while it has none. */
    fun name(index: Int, definition: TestDefinition, language: String): String =
        definition.categories[index].label[language].orEmpty().trimmed().ifEmpty { role(index, definition) }

    /** "Italian (it)". */
    fun language(code: String): String {
        val locale = Locale.forLanguageTag(appLanguage)
        val name = Locale.forLanguageTag(code).getDisplayLanguage(locale)
        return if (name.isEmpty() || name == code) code else "${name.replaceFirstChar { it.titlecase(locale) }} ($code)"
    }

    fun words(count: Int): String = Strings.fill(strings.wordCount, "count" to count.toString())
    fun pictures(count: Int): String = Strings.fill(strings.pictureCount, "count" to count.toString())

    /** An issue in words. The language is named when the test has more than one. */
    fun issue(issue: TestDraft.Issue, definition: TestDefinition): String {
        fun tagged(text: String, language: String) = if (definition.languages.size > 1) "$text ($language)" else text
        fun named(index: Int, language: String) = "category" to name(index, definition, language)
        return when (issue) {
            is TestDraft.Issue.NoName -> tagged(strings.issueNoName, issue.language)
            TestDraft.Issue.InvalidId -> strings.issueInvalidId
            TestDraft.Issue.IdTaken -> strings.issueIdTaken
            TestDraft.Issue.NoVersion -> strings.issueNoVersion
            is TestDraft.Issue.NoLabel ->
                tagged(Strings.fill(strings.issueNoLabel, "category" to role(issue.category, definition)), issue.language)
            is TestDraft.Issue.NoWords ->
                tagged(Strings.fill(strings.issueNoWords, named(issue.category, issue.language)), issue.language)
            is TestDraft.Issue.RepeatedWord -> tagged(
                Strings.fill(strings.issueRepeatedWord, named(issue.category, issue.language), "word" to issue.word), issue.language,
            )
            is TestDraft.Issue.SharedWord -> tagged(
                Strings.fill(
                    strings.issueSharedWord, named(issue.categories[0], issue.language),
                    "other" to name(issue.categories[1], definition, issue.language), "word" to issue.word,
                ),
                issue.language,
            )
            is TestDraft.Issue.NoButtonText -> tagged(strings.issueNoButtonText, issue.language)
            is TestDraft.Issue.InvalidLanguage -> Strings.fill(strings.issueInvalidLanguage, "code" to issue.language)
            is TestDraft.Issue.PictureNamedAsWord -> Strings.fill(strings.issuePictureNamedAsWord, "name" to issue.picture)
        }
    }

    companion object {
        /** The issues that belong on the page of one category. */
        fun issuesOf(category: Int, issues: List<TestDraft.Issue>, definition: TestDefinition): List<TestDraft.Issue> = issues.filter {
            when (it) {
                is TestDraft.Issue.NoLabel -> it.category == category
                is TestDraft.Issue.NoWords -> it.category == category
                is TestDraft.Issue.RepeatedWord -> it.category == category
                is TestDraft.Issue.SharedWord -> category in it.categories
                is TestDraft.Issue.PictureNamedAsWord -> it.picture in definition.categories[category].pictures.orEmpty()
                else -> false
            }
        }

        /**
         * The range of scores a result text is for, such as "0.35 … 0.65".
         * The texts run from the most positive to the most negative; the
         * middle one is around zero.
         */
        fun scoreRange(band: Int, thresholds: List<Double>): String {
            fun number(value: Double) = String.format(Locale.ROOT, "%.2f", value)
            val count = thresholds.size
            return when {
                count == 0 -> "D"
                band == 0 -> "D ≥ ${number(thresholds[count - 1])}"
                band == 2 * count -> "D < −${number(thresholds[count - 1])}"
                band < count -> "${number(thresholds[count - band - 1])} … ${number(thresholds[count - band])}"
                band == count -> "−${number(thresholds[0])} … ${number(thresholds[0])}"
                else -> "−${number(thresholds[band - count])} … −${number(thresholds[band - count - 1])}"
            }
        }
    }
}
