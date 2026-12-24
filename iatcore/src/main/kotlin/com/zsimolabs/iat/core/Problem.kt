package com.zsimolabs.iat.core

/**
 * One thing that keeps a file from being used as a test.
 *
 * The [code] and the [values] are the same on every platform: the shared
 * cases (`definition-cases.json`) list, for many files, the codes and values
 * an app must find. The [sentence] is this core's own wording, in English,
 * the one the iOS core gives.
 */
data class Problem(
    val code: Code,
    val sentence: String,
    /** Where the problem is: a block (counted from 1), a category, a language, a word, a picture. */
    val values: Map<String, Any> = emptyMap(),
) {
    /** The codes of the shared cases; [id] is how a code is written there. */
    enum class Code(val id: String) {
        // The file as a whole
        TOO_LARGE("tooLarge"),
        UNREADABLE("unreadable"),
        NOT_A_TEST("notATest"),
        UNSUPPORTED_VERSION("unsupportedVersion"),
        STUDY_DEFINITION_FORMAT("studyDefinitionFormat"),
        RESERVED_ID("reservedID"),

        // Identity, categories, languages and texts
        INVALID_ID("invalidID"),
        MISSING_VERSION("missingVersion"),
        WRONG_CATEGORIES("wrongCategories"),
        REPEATED_CATEGORY("repeatedCategory"),
        INVALID_CATEGORY_ID("invalidCategoryID"),
        NO_TEXTS("noTexts"),
        DEFAULT_LANGUAGE_WITHOUT_TEXTS("defaultLanguageWithoutTexts"),
        MISSING_NAME("missingName"),
        INVALID_LANGUAGE("invalidLanguage"),
        MISSING_LABEL("missingLabel"),
        NO_STIMULI("noStimuli"),
        EMPTY_STIMULUS("emptyStimulus"),
        REPEATED_STIMULUS("repeatedStimulus"),
        SHARED_STIMULUS("sharedStimulus"),
        PICTURES_NEED_VERSION_2("picturesNeedVersion2"),
        INVALID_PICTURE_NAME("invalidPictureName"),
        INVALID_PICTURE("invalidPicture"),
        PICTURE_TOO_LARGE("pictureTooLarge"),

        /** The bytes follow the format, but the device cannot draw the picture. No shared case asks for it. */
        UNREADABLE_PICTURE("unreadablePicture"),
        UNKNOWN_PICTURE("unknownPicture"),
        UNUSED_PICTURE("unusedPicture"),
        REPEATED_PICTURE("repeatedPicture"),
        SHARED_PICTURE("sharedPicture"),
        PICTURE_NAMED_AS_WORD("pictureNamedAsWord"),
        WRONG_INSTRUCTION_COUNT("wrongInstructionCount"),
        WRONG_INTERPRETATION_COUNT("wrongInterpretationCount"),
        MISSING_TITLE_OR_BUTTONS("missingTitleOrButtons"),
        INVALID_REFERENCE("invalidReference"),

        // Blocks
        NO_BLOCKS("noBlocks"),
        INVALID_SIDES("invalidSides"),
        SINGLE_TARGET_SLOTS("singleTargetSlots"),
        SINGLE_TARGET_NEEDS_ATTRIBUTES("singleTargetNeedsAttributes"),
        PROPORTIONS_NOT_ALLOWED("proportionsNotAllowed"),
        INVALID_PROPORTIONS("invalidProportions"),
        UNEVEN_MINI_BLOCKS("unevenMiniBlocks"),
        UNEVEN_TRIALS("unevenTrials"),
        TOO_MANY_TRIALS("tooManyTrials"),

        // Scoring
        UNKNOWN_SCORING_METHOD("unknownScoringMethod"),
        INVALID_THRESHOLDS("invalidThresholds"),
        INVALID_LATENCY_LIMITS("invalidLatencyLimits"),
        INVALID_DROP_BELOW("invalidDropBelow"),
        INVALID_FAST_PROPORTION("invalidFastProportion"),
        INVALID_INTER_TRIAL_INTERVAL("invalidInterTrialInterval"),
        NO_SCORING_PAIRS("noScoringPairs"),
        INVALID_SCORING_PAIR("invalidScoringPair"),
        SCORED_BLOCK_NOT_COMBINED("scoredBlockNotCombined"),
        PAIRING_NOT_REVERSED("pairingNotReversed"),
        MIXED_FIRST_PAIRINGS("mixedFirstPairings"),
        BLOCK_SCORED_TWICE("blockScoredTwice"),
    }
}
