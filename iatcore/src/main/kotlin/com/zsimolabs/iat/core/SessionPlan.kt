package com.zsimolabs.iat.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.text.Normalizer
import kotlin.random.Random

@Serializable
enum class Side {
    @SerialName("left") LEFT,

    @SerialName("right") RIGHT;

    val other: Side get() = if (this == LEFT) RIGHT else LEFT
}

/** Which target and which attribute start on the left in a session. */
@Serializable
data class SideAssignment(
    /** Category ids for the slots T1 and T2. In a single-target test one of them is [EMPTY_SLOT]. */
    val targets: List<String>,
    /** Category ids for the slots A1 and A2. */
    val attributes: List<String>,
) {
    fun categoryId(slot: TestDefinition.Slot): String = when (slot) {
        TestDefinition.Slot.T1 -> targets[0]
        TestDefinition.Slot.T2 -> targets[1]
        TestDefinition.Slot.A1 -> attributes[0]
        TestDefinition.Slot.A2 -> attributes[1]
    }

    companion object {
        /** The id that stands for the empty target slot of a single-target test. */
        const val EMPTY_SLOT = ""
    }
}

/**
 * Which pairing the first combined blocks show. The order of the two
 * pairings shifts the D-score a little, so studies usually balance it
 * across participants instead of leaving it to chance.
 */
@Serializable
enum class PairingOrder {
    /** As the definition's `counterbalancing` decides. */
    @SerialName("random") RANDOM,

    /** The first combined blocks pair the reference target with the reference attribute. */
    @SerialName("referenceFirst") REFERENCE_FIRST,

    /** The first combined blocks pair the reference target with the other attribute. */
    @SerialName("referenceLast") REFERENCE_LAST,

    /**
     * Worked out from the participant code, the same for a participant
     * every time: see [forParticipant].
     */
    @SerialName("byParticipant") BY_PARTICIPANT;

    /** This order for one participant: [BY_PARTICIPANT] becomes the order their code gives. */
    fun resolved(participant: String): PairingOrder = if (this == BY_PARTICIPANT) forParticipant(participant) else this

    companion object {
        /**
         * The order a participant code gives, so that nobody has to remember
         * whose turn it is and a participant tested twice has the same order
         * both times.
         *
         * The code is taken as a session saves it, without the spaces around
         * it, in Unicode's normalization form C; small and capital letters
         * are different. A code that ends in one of the digits 0 to 9 has the
         * reference pairing first when that digit is odd, so that codes
         * numbered one after the other take turns. Any other code is decided
         * by the SHA-256 of its UTF-8 bytes: the reference pairing is first
         * when the first byte is even. With an empty code there is nothing
         * to go by, and the answer is [RANDOM].
         *
         * The rule is the shared one (`SPEC.md`, "Sides and pairing order"),
         * and gives the same order on every device.
         */
        fun forParticipant(participant: String): PairingOrder {
            val code = Normalizer.normalize(participant.trimmed(), Normalizer.Form.NFC)
            if (code.isEmpty()) return RANDOM
            val last = code.last()
            val first = if (last in '0'..'9') {
                (last - '0') % 2 == 1
            } else {
                MessageDigest.getInstance("SHA-256").digest(code.toByteArray(Charsets.UTF_8))[0].toInt() and 1 == 0
            }
            return if (first) REFERENCE_FIRST else REFERENCE_LAST
        }
    }
}

/**
 * Everything a session will show, decided up front: the side assignment,
 * and for every block its labels and its shuffled trials.
 */
data class SessionPlan(
    val definitionId: String,
    val definitionVersion: String,
    val language: String,
    val sides: SideAssignment,
    val blocks: List<Block>,
) {
    data class Block(
        /** 1-based, as in the scoring rules. */
        val number: Int,
        val instructions: String,
        val left: List<Label>,
        val right: List<Label>,
        val trials: List<Trial>,
        val isScored: Boolean,
    ) {
        /**
         * Whether the block shows targets and attributes together. In such
         * blocks the two kinds are told apart by colour.
         */
        val combinesRoles: Boolean get() = (left + right).map { it.role }.toSet().size > 1
    }

    data class Label(
        val categoryId: String,
        val text: String,
        val role: TestDefinition.Role,
    )

    data class Trial(
        val stimulus: String,
        val categoryId: String,
        val role: TestDefinition.Role,
        val correctSide: Side,
    )

    val trialCount: Int get() = blocks.sumOf { it.trials.size }

    /** Whether this session's first scored block pairs the reference target with the reference attribute. */
    fun pairsReferenceFirst(definition: TestDefinition): Boolean {
        val first = definition.scoring.pairs.firstOrNull()?.firstOrNull() ?: 1
        return orientation(first, definition.reference) > 0
    }

    /**
     * +1 when the first block of a scoring pair puts the reference target on
     * the same side as the reference attribute, -1 otherwise. Multiplying the
     * raw D by this sign makes a positive D always mean the reference pairing
     * (for Gender–Career: Male with Career) was the easier one.
     */
    fun orientation(firstBlock: Int, reference: TestDefinition.Reference): Double {
        val block = blocks[firstBlock - 1]
        val referenceTargetOnLeft = block.left.any { it.categoryId == reference.target }
        val referenceAttributeOnLeft = block.left.any { it.categoryId == reference.attribute }
        return if (referenceTargetOnLeft == referenceAttributeOnLeft) 1.0 else -1.0
    }

    companion object {
        /**
         * Builds the plan for one session of a definition that passed
         * [TestDefinition.validate].
         *
         * Every category in a block gets the same share of its trials. Each
         * category's stimuli are shuffled and, when the share is larger than
         * the list, repeated from the start of that same shuffled list; the
         * block is then shuffled as a whole. This is the stimulus selection
         * of the iOS app. A single-target block with `proportions` is built
         * from mini-blocks instead, each shuffled on its own.
         *
         * [pairingOrder] fixes which pairing comes first. It is ignored when
         * [sides] are given. Left and right stay random where the definition
         * allows it: the order is met by swapping the two attributes if needed.
         * [PairingOrder.BY_PARTICIPANT] takes the order from [participant],
         * the code as it was typed.
         *
         * A [random] made from a seed gives the same plan again on the same
         * version of Kotlin. It does not give the plan the iOS app builds
         * from that seed: the two draw their numbers differently.
         */
        fun create(
            definition: TestDefinition,
            language: String? = null,
            sides: SideAssignment? = null,
            pairingOrder: PairingOrder = PairingOrder.RANDOM,
            random: Random = Random.Default,
            participant: String = "",
        ): SessionPlan {
            val order = pairingOrder.resolved(participant)
            val chosenLanguage = language?.takeIf { it in definition.texts } ?: definition.defaultLanguage
            val texts = definition.texts.getValue(chosenLanguage)

            var targets = definition.targets.map { it.id }
            if (targets.size == 1) targets = targets + SideAssignment.EMPTY_SLOT
            var attributes = definition.attributes.map { it.id }
            when (definition.counterbalancing) {
                TestDefinition.Counterbalancing.RANDOM_SIDES -> {
                    targets = targets.shuffled(random)
                    attributes = attributes.shuffled(random)
                }
                TestDefinition.Counterbalancing.RANDOM_PAIRING_ORDER -> targets = targets.shuffled(random)
                TestDefinition.Counterbalancing.FIXED -> Unit
            }
            var chosenSides = sides ?: SideAssignment(targets, attributes)
            if (sides == null && order != PairingOrder.RANDOM &&
                pairsReferenceFirst(definition, chosenSides) != (order == PairingOrder.REFERENCE_FIRST)
            ) {
                // Either swap reverses the pairing; this one keeps what the definition holds still.
                chosenSides = if (definition.counterbalancing == TestDefinition.Counterbalancing.RANDOM_PAIRING_ORDER) {
                    chosenSides.copy(targets = chosenSides.targets.reversed())
                } else {
                    chosenSides.copy(attributes = chosenSides.attributes.reversed())
                }
            }
            val scoredBlocks = definition.scoring.pairs.flatten().toSet()

            /** The category in a slot, or nothing for the empty slot. */
            fun category(slot: TestDefinition.Slot) = definition.category(chosenSides.categoryId(slot))
            fun label(slot: TestDefinition.Slot): Label? = category(slot)?.let {
                Label(categoryId = it.id, text = it.label.getValue(chosenLanguage), role = it.role)
            }

            val blocks = definition.blocks.mapIndexed { index, block ->
                val slots = block.left.mapNotNull { slot -> category(slot)?.let { it to Side.LEFT } } +
                    block.right.mapNotNull { slot -> category(slot)?.let { it to Side.RIGHT } }
                val trials = mutableListOf<Trial>()
                val proportions = block.proportions
                val targetSide = slots.firstOrNull { it.first.role == TestDefinition.Role.TARGET }?.second
                if (proportions != null && targetSide != null) {
                    // Mini-blocks with fixed numbers of each kind, each shuffled on its own.
                    // A category's shuffled stimuli run on from one mini-block to the next.
                    val words = slots.map { definition.stimuli(it.first, chosenLanguage).shuffled(random) }
                    val used = IntArray(slots.size)
                    repeat(block.trials / proportions.total) {
                        val mini = mutableListOf<Trial>()
                        for ((position, slot) in slots.withIndex()) {
                            val (category, side) = slot
                            val count = when {
                                category.role == TestDefinition.Role.TARGET -> proportions.target
                                side == targetSide -> proportions.pairedAttribute
                                else -> proportions.otherAttribute
                            }
                            repeat(count) {
                                mini += Trial(
                                    stimulus = words[position][used[position] % words[position].size],
                                    categoryId = category.id, role = category.role, correctSide = side,
                                )
                                used[position] += 1
                            }
                        }
                        mini.shuffle(random)
                        trials += mini
                    }
                } else {
                    val share = block.trials / slots.size
                    for ((category, side) in slots) {
                        val words = definition.stimuli(category, chosenLanguage).shuffled(random)
                        for (i in 0 until share) {
                            trials += Trial(
                                stimulus = words[i % words.size],
                                categoryId = category.id, role = category.role, correctSide = side,
                            )
                        }
                    }
                    trials.shuffle(random)
                }
                Block(
                    number = index + 1,
                    instructions = texts.instructions[index],
                    left = block.left.mapNotNull(::label),
                    right = block.right.mapNotNull(::label),
                    trials = trials.toList(),
                    isScored = (index + 1) in scoredBlocks,
                )
            }

            return SessionPlan(
                definitionId = definition.id, definitionVersion = definition.version,
                language = chosenLanguage, sides = chosenSides, blocks = blocks,
            )
        }

        /**
         * Whether, with these sides, the first scored block puts the reference
         * target on the same side as the reference attribute.
         */
        private fun pairsReferenceFirst(definition: TestDefinition, sides: SideAssignment): Boolean {
            val number = definition.scoring.pairs.firstOrNull()?.firstOrNull() ?: 1
            val left = definition.blocks[number - 1].left.map(sides::categoryId)
            return (definition.reference.target in left) == (definition.reference.attribute in left)
        }
    }
}
