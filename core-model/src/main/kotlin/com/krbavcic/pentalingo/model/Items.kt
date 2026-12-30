package com.krbavcic.pentalingo.model

/**
 * Everything the course can teach is an item, and every item has a memory of its own.
 *
 * Signs, words and phrases are separate items on purpose. Knowing that the owl says "m" and
 * knowing that `jmn` is Amun are different memories that fade at different rates, and a learner
 * who can read every sign of a word may still not know what it means.
 */
sealed interface Item {
    val id: String
    val kind: ItemKind
}

enum class ItemKind { SIGN, WORD, PHRASE, CONCEPT }

/** What a sign does in writing. A sign can do several things; this is its main job in the course. */
enum class SignRole {
    /** Spells one consonant: the "alphabet". */
    UNILITERAL,

    /** Spells two consonants at once. */
    BILITERAL,

    /** Spells three. */
    TRILITERAL,

    /** Stands for a whole word by picture. */
    LOGOGRAM,

    /** Unpronounced; tells the reader what kind of word came before it. */
    DETERMINATIVE,

    NUMERAL,
}

/**
 * The traditional pigment a sign was painted in on polychrome monuments.
 *
 * Signs are drawn in plain ink until they are learned, then in their paint. The colours follow
 * Egyptian practice loosely — water and sky blue, plants green, flesh red-brown, the sun red —
 * because a sign list that fills with the colours of a tomb wall is a better record of progress
 * than a number.
 */
enum class Paint { CARNELIAN, OCHRE, LAPIS, TURQUOISE, MALACHITE, GOLD, INK }

data class SignItem(
    override val id: String,
    val code: String,
    /** What the picture shows: "owl", "twisted flax". */
    val name: String,
    val role: SignRole,
    /** Sound values in canonical transliteration; empty for pure determinatives. */
    val sounds: List<String> = emptyList(),
    /** For logograms and determinatives: what the sign means or classifies. */
    val meaning: String? = null,
    /**
     * The Egyptian word this sign is read as when that is not simply its sound — a numeral is
     * read as its number word: the stroke is wꜥ, "one".
     */
    val reading: String? = null,
    /** A memory hook. */
    val hint: String? = null,
    /** History, usage, culture. */
    val note: String? = null,
    val paint: Paint = Paint.INK,
    /** Signs easily mistaken for this one by eye; offered side by side once it is known. */
    val lookalikes: List<String> = emptyList(),
) : Item {
    override val kind get() = ItemKind.SIGN

    /** The transliteration this sign's clip says, or null for a silent determinative. */
    val spoken: String? get() = reading ?: sounds.firstOrNull()
}

enum class Pos { NOUN, VERB, ADJECTIVE, PREPOSITION, PRONOUN, NAME, PARTICLE, EXPRESSION }

data class WordItem(
    override val id: String,
    val translit: String,
    /** The standard spelling, in Manuel de Codage. */
    val mdc: String,
    /** The meaning shown and asked for. */
    val gloss: String,
    val pos: Pos,
    /** Other renderings accepted as correct in typed or tile answers. */
    val accepts: List<String> = emptyList(),
    val note: String? = null,
    /** Gardiner code of the determinative, when the spelling ends in one. */
    val determinative: String? = null,
    /** Other correct spellings, for spelling exercises. */
    val variants: List<String> = emptyList(),
    /**
     * Someone's own name: the herald Ky, his mother Merti, a scribe. Not a god's, a king's or a
     * place's, so nobody knows it before it is taught, and it is never a word to sound out.
     */
    val person: Boolean = false,
    /**
     * Its signs do not add up to its letters: ḫntj-jmntjw leaves out a j and writes one t twice.
     * Nobody could work the letters out, so it is never a word to transliterate; its note says why.
     */
    val irregular: Boolean = false,
    /**
     * The sound a sign has in this word, where it is not one the sign list gives it: the forearm
     * after the owl belongs to the m in mḫꜣt “balance”, and is no ꜥ.
     */
    val reads: Map<String, String> = emptyMap(),
    /**
     * Signs not read in this word though they are in others, with what they mark: the branch, ḫt,
     * only says that a balance is made of wood. Null where a sign marks nothing: the viper of jt.
     */
    val marks: Map<String, String?> = emptyMap(),
) : Item {
    override val kind get() = ItemKind.WORD
}

/**
 * One word of a phrase or text, spelled as it appears there.
 *
 * Phrases spell their own tokens because inflected forms are spelled differently from the
 * dictionary form: `rn=f` "his name" is `rn` plus the viper. [wordId] links back to the lexeme so
 * knowing the word counts towards reading the phrase.
 */
data class Token(
    val mdc: String,
    val translit: String,
    val gloss: String,
    val wordId: String? = null,
) {
    /**
     * The clip of this word as written here — `jt=f` "itef", where the dictionary form `jt` is
     * only "it". The course records one only where the form sounds different from its word, so a
     * player falls back to the word's own clip ([wordId]) when there is none.
     */
    val clipId: String get() = formClipId(translit)

    companion object {
        fun formClipId(translit: String): String = "f:$translit"
    }
}

data class PhraseItem(
    override val id: String,
    val tokens: List<Token>,
    /** An idiomatic translation. */
    val translation: String,
    /** The translation cut into tiles, in order, for the arrange exercise. */
    val tiles: List<String>,
    /** A word-for-word rendering that shows the grammar. */
    val literal: String? = null,
    val note: String? = null,
    /** Other orderings of [tiles] that are also good English. */
    val tileOrders: List<List<String>> = emptyList(),
) : Item {
    override val kind get() = ItemKind.PHRASE
    val translit: String get() = tokens.joinToString(" ") { it.translit }
}

/**
 * A piece of grammar or culture: a card to read, then one question that proves it was read.
 */
data class ConceptItem(
    override val id: String,
    val title: String,
    val body: String,
    val question: String,
    val answer: String,
    val wrong: List<String>,
    /** Shown after answering either way: the reason, not just the fact. */
    val explain: String,
    /** An inscription illustrating the idea. */
    val mdc: String? = null,
    /** Draw the illustration right-to-left. */
    val mirrored: Boolean = false,
    /** The illustration read aloud, as a transliteration, when it is Egyptian to be heard. */
    val said: String? = null,
    /**
     * The card at a glance — the pronouns, the endings, the forms, or the things a culture card
     * names side by side — shown at the start of the lesson that teaches it and kept in the codex.
     */
    val table: GrammarTable? = null,
    /** About Egypt rather than its language: the ka and ba, the weighing of the heart, Punt. */
    val culture: Boolean = false,
) : Item {
    override val kind get() = ItemKind.CONCEPT
}

/** A card's table: a header row, then rows of cells, each column one [Cell] kind. */
data class GrammarTable(
    val columns: List<String>,
    val kinds: List<Cell>,
    val rows: List<List<String>>,
    /** A line under the table: an example, or what to notice. */
    val note: String? = null,
) {
    /** What a column holds: a spelling in Manuel de Codage, a transliteration, or plain words. */
    enum class Cell { GLYPHS, TRANSLIT, TEXT }

    init {
        require(columns.size == kinds.size) { "a kind for every column" }
        require(rows.all { it.size == columns.size }) { "every row fills every column" }
    }

    /** A row's spelling, its first hieroglyph cell, when it has one. */
    fun spelling(row: List<String>): String? =
        kinds.indexOf(Cell.GLYPHS).takeIf { it >= 0 }?.let { row[it] }?.takeIf { it.isNotBlank() }

    companion object {
        /**
         * Whether a transliteration cell is Egyptian to be heard, with its pronunciation and clip:
         * a word or a phrase, not an ending or an affix on its own (.kw, =f), not a dash, not a
         * pattern with English in it ("nn + a noun").
         */
        fun sayable(cell: String): Boolean {
            val c = cell.trim()
            return c.isNotEmpty() && c[0] != '.' && c[0] != '=' && c.none { it == '+' || it == '…' || it == '—' || it.isDigit() }
        }
    }
}
