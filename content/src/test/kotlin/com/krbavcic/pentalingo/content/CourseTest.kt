package com.krbavcic.pentalingo.content

import com.krbavcic.pentalingo.engine.Answer
import com.krbavcic.pentalingo.engine.Arrange
import com.krbavcic.pentalingo.engine.Checker
import com.krbavcic.pentalingo.engine.ExerciseFactory
import com.krbavcic.pentalingo.engine.ExerciseKind
import com.krbavcic.pentalingo.engine.Knowledge
import com.krbavcic.pentalingo.engine.MultipleChoice
import com.krbavcic.pentalingo.engine.Outcome
import com.krbavcic.pentalingo.engine.ReadText
import com.krbavcic.pentalingo.engine.Recording
import com.krbavcic.pentalingo.engine.ReviewMode
import com.krbavcic.pentalingo.engine.Session
import com.krbavcic.pentalingo.engine.Spell
import com.krbavcic.pentalingo.engine.Teach
import com.krbavcic.pentalingo.engine.solution
import com.krbavcic.pentalingo.model.ConceptItem
import com.krbavcic.pentalingo.model.LessonRecord
import com.krbavcic.pentalingo.model.Memory
import com.krbavcic.pentalingo.model.PhraseItem
import com.krbavcic.pentalingo.model.Pos
import com.krbavcic.pentalingo.model.Progress
import com.krbavcic.pentalingo.model.SignItem
import com.krbavcic.pentalingo.model.SignRole
import com.krbavcic.pentalingo.model.WordItem
import com.krbavcic.pentalingo.script.Mdc
import com.krbavcic.pentalingo.script.Translit
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CourseTest {

    private val course = MIDDLE_EGYPTIAN
    private val day = 86_400_000L
    private val t0 = 1_760_000_000_000L

    private fun allSpellings(): List<Pair<String, String>> = buildList {
        for (item in course.items) when (item) {
            is SignItem -> add(item.id to item.code)
            is WordItem -> { add(item.id to item.mdc); item.variants.forEach { add(item.id to it) } }
            is PhraseItem -> item.tokens.forEach { add(item.id to it.mdc) }
            is ConceptItem -> {
                item.mdc?.let { add(item.id to it) }
                tableSpellings(item).forEach { add(item.id to it) }
            }
        }
    }

    private fun tableSpellings(concept: ConceptItem): List<String> {
        val table = concept.table ?: return emptyList()
        val columns = table.kinds.indices.filter { table.kinds[it] == com.krbavcic.pentalingo.model.GrammarTable.Cell.GLYPHS }
        return table.rows.flatMap { row -> columns.map { row[it] } }.filter { it.isNotBlank() }
    }

    @Test
    fun `a text an open section reads stays in the library while a later section is sealed`() {
        val hidden = course.sealedIds(Progress())
        val openReadings = course.sections.filter { !course.isSealed(it, Progress()) }
            .flatMap(course::unitsOf).flatMap { it.lessons }.mapNotNull { it.reading }
        assertTrue("hidden though read in an open section: ${openReadings.filter { it in hidden }}", openReadings.none { it in hidden })
        assertTrue("the Sailor's opening must stay visible", "t:sailor" !in hidden)
    }

    @Test
    fun `a grammar table writes only signs met by the lesson that shows it`() {
        val order = course.lessons.map { it.id }
        val taughtIn = course.lessons.flatMap { l -> l.teach.map { it to order.indexOf(l.id) } }.toMap()
        // Met: taught as a sign, or written in a word, sentence or card taught by then — the stroke
        // after kꜣ is seen in lesson 24, long before the stroke is taught as the numeral one.
        val metAt = HashMap<String, Int>()
        course.lessons.forEachIndexed { at, lesson ->
            lesson.teach.mapNotNull { course[it] }.flatMap { item ->
                when (item) {
                    is SignItem -> listOf(item.code)
                    is WordItem -> listOf(item.mdc) + item.variants
                    is PhraseItem -> item.tokens.map { it.mdc }
                    is ConceptItem -> listOfNotNull(item.mdc)
                    else -> emptyList()
                }
            }.flatMap { Mdc.parse(it).signs }.forEach { metAt.putIfAbsent(it, at) }
        }
        val late = course.items.filterIsInstance<ConceptItem>().flatMap { concept ->
            val at = taughtIn[concept.id] ?: return@flatMap emptyList()
            tableSpellings(concept).flatMap { Mdc.parse(it).signs }.distinct()
                .filter { code -> (metAt[code] ?: Int.MAX_VALUE) > at }
                .map { "$it in ${concept.id}" }
        }
        assertTrue("signs not yet met: $late", late.isEmpty())
    }

    @Test
    fun `a table leaves a form's signs out only where the course has none for it`() {
        // dšrt ends in the hills, met long after its card; the other two need signs never taught.
        val blank = course.items.filterIsInstance<ConceptItem>().mapNotNull { it.table }.flatMap { table ->
            val glyphs = table.kinds.indexOf(com.krbavcic.pentalingo.model.GrammarTable.Cell.GLYPHS)
            val said = table.kinds.indexOf(com.krbavcic.pentalingo.model.GrammarTable.Cell.TRANSLIT)
            if (glyphs < 0) emptyList() else table.rows.filter { it[glyphs].isBlank() }.map { it[said] }
        }
        assertEquals(setOf("dšrt", "ꜥm-mwt", "tꜣ-nṯr"), blank.toSet())
    }

    @Test
    fun `every Egyptian form in a table has a recording in the app`() {
        // The clip the table plays: the word, sign, sentence or card that says the form, or its own.
        // Missing ones are recorded with `gradlew :content:run` and `tools/voice.py generate`.
        val manifest = java.io.File("../app/src/main/assets/audio/manifest.json").readText()
        fun has(id: String) = "\"${id.replace("\"", "\\\"")}\":" in manifest
        val silent = course.items.filterIsInstance<ConceptItem>().mapNotNull { it.table }.flatMap { table ->
            val said = table.kinds.indices.filter { table.kinds[it] == com.krbavcic.pentalingo.model.GrammarTable.Cell.TRANSLIT }
            table.rows.flatMap { row -> said.map { row[it] to table.spelling(row) } }
        }.filter { (cell, spelling) ->
            com.krbavcic.pentalingo.model.GrammarTable.sayable(cell) &&
                course.itemSaying(cell, spelling)?.id?.let(::has) != true && !has("f:$cell")
        }.map { it.first }.distinct()
        assertTrue("no recording for $silent", silent.isEmpty())
    }

    @Test
    fun `ids are unique`() {
        val dupes = course.items.groupBy { it.id }.filter { it.value.size > 1 }.keys
        assertTrue("duplicate ids $dupes", dupes.isEmpty())
        val lessonDupes = course.lessons.groupBy { it.id }.filter { it.value.size > 1 }.keys
        assertTrue("duplicate lessons $lessonDupes", lessonDupes.isEmpty())
        val textDupes = course.texts.groupBy { it.id }.filter { it.value.size > 1 }.keys
        assertTrue("duplicate texts $textDupes", textDupes.isEmpty())
        val awardDupes = course.awards.groupBy { it.id }.filter { it.value.size > 1 }.keys
        assertTrue("duplicate awards $awardDupes", awardDupes.isEmpty())
    }

    @Test
    fun `every spelling parses and every sign is in the font`() {
        for ((id, mdc) in allSpellings()) {
            try {
                Mdc.parseChecked(mdc)
            } catch (e: Exception) {
                fail("$id: $mdc: ${e.message}")
            }
        }
        for (lesson in course.lessons) Mdc.parseChecked(lesson.keySign)
        for (award in course.awards) Mdc.parseChecked(award.sign)
    }

    @Test
    fun `every sign written anywhere is described by a sign item`() {
        val described = course.signs.map { it.code }.toSet()
        val missing = allSpellings().flatMap { (id, mdc) -> Mdc.parse(mdc).signs.filter { it !in described }.map { "$it in $id" } }
        assertTrue("undescribed signs: $missing", missing.isEmpty())
    }

    @Test
    fun `every item is taught exactly once`() {
        val taught = course.lessons.flatMap { it.teach }
        val dupes = taught.groupBy { it }.filter { it.value.size > 1 }.keys
        assertTrue("taught twice: $dupes", dupes.isEmpty())
        val untaught = course.items.map { it.id }.filter { it !in taught }
        assertTrue("never taught: $untaught", untaught.isEmpty())
        val unknown = taught.filter { course[it] == null }
        assertTrue("unknown ids in lessons: $unknown", unknown.isEmpty())
    }

    @Test
    fun `practice only reaches back to things already taught`() {
        val seen = mutableSetOf<String>()
        for (lesson in course.lessons) {
            for (id in lesson.practice) assertTrue("${lesson.id} practises $id before it is taught", id in seen)
            seen += lesson.teach
        }
    }

    @Test
    fun `phrases build on words taught no later than they are`() {
        val order = course.lessons.flatMapIndexed { i, l -> l.teach.map { it to i } }.toMap()
        for (phrase in course.items.filterIsInstance<PhraseItem>()) {
            for (token in phrase.tokens) {
                val word = token.wordId ?: fail("${phrase.id} token ${token.translit} has no word").let { "" }
                assertNotNull("${phrase.id}: unknown word $word", course[word])
                assertTrue("${phrase.id} uses $word before it is taught", order.getValue(word) <= order.getValue(phrase.id))
            }
        }
    }

    @Test
    fun `tiles spell the translation`() {
        fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9 -]"), " ").split(' ').filter { it.isNotBlank() }
        for (phrase in course.items.filterIsInstance<PhraseItem>()) {
            assertEquals(phrase.id, norm(phrase.translation), norm(phrase.tiles.joinToString(" ")))
            for (order in phrase.tileOrders) assertEquals(phrase.id, phrase.tiles.sorted(), order.sorted())
        }
    }

    @Test
    fun `determinatives sit at the end of their words`() {
        for (word in course.words) {
            val det = word.determinative ?: continue
            assertTrue("${word.id}: $det is not the last quadrat of ${word.mdc}", word.mdc.endsWith("-$det"))
            val sign = course.signFor(det)
            assertNotNull("${word.id}: no sign item for $det", sign)
            assertTrue("${word.id}: $det is not a determinative", sign!!.role == SignRole.DETERMINATIVE || sign.role == SignRole.LOGOGRAM)
        }
    }

    @Test
    fun `a name written as a man's or a woman's is marked as someone's own`() {
        // Sound it out never gives someone's own name, which nobody knows untaught. A name with the
        // seated man or woman and no cartouche is one, unless it is a goddess's: Isis has the woman.
        val goddesses = setOf("w:Ast")
        val unmarked = course.words.filter { w ->
            w.pos == Pos.NAME && w.determinative in setOf("A1", "B1") && '<' !in w.mdc && w.id !in goddesses && !w.person
        }.map { it.id }
        assertTrue("someone's own name, not marked: $unmarked", unmarked.isEmpty())
        val misplaced = course.words.filter { it.person && (it.pos != Pos.NAME || '<' in it.mdc) }.map { it.id }
        assertTrue("marked as someone's own name, but not one: $misplaced", misplaced.isEmpty())
    }

    @Test
    fun `transliterations use only Egyptological letters`() {
        val allowed = Translit.ALPHABET.toSet()
        fun check(id: String, t: String) {
            val bad = Translit.letters(t).filter { it !in allowed }
            assertTrue("$id: '$t' has non-Egyptological letters $bad", bad.isEmpty())
        }
        for (item in course.items) when (item) {
            is SignItem -> item.sounds.forEach { check(item.id, it) }
            is WordItem -> check(item.id, item.translit)
            is PhraseItem -> item.tokens.forEach { check(item.id, it.translit) }
            else -> Unit
        }
    }

    private val factory = ExerciseFactory(course, Knowledge(course, Progress(), t0), Random(1))

    @Test
    fun `a word to transliterate is spelled out by its signs`() {
        fun asked(id: String) = factory.build(course.require(id), ExerciseKind.TRANSLITERATE, hard = false) as Arrange?
        // ḫntj-jmntjw writes three t's and two j's for its two and three; šrr has one r of two.
        assertNull(asked("w:xntjjmntjw"))
        assertNull(asked("w:Srr"))
        // Weak verbs, whose j is seldom written, are still asked.
        for (id in listOf("w:jrj", "w:jnj", "w:jwj", "w:nfr", "w:ptH")) assertNotNull(id, asked(id))
        for (word in course.words.filter { it.irregular }) assertNotNull("${word.id} does not say why", word.note)
    }

    @Test
    fun `after a you, the learner is told who is spoken to`() {
        for ((id, whom) in mapOf("w:ntk" to "to a man", "w:ntT" to "to a woman", "w:Tw" to "to a man", "w:Tn" to "for many people")) {
            val said = factory.wordExplanation(course.require(id) as WordItem)
            assertTrue("$id: $said", whom in said)
        }
        val silent = course.words.filter { it.pos == Pos.PRONOUN && it.gloss == "you" && it.note == null }.map { it.id }
        assertTrue("glossed “you” without saying who: $silent", silent.isEmpty())
    }

    @Test
    fun `sections hold every unit once, in path order`() {
        assertEquals(course.units.map { it.id }, course.sections.flatMap { it.units })
        for (section in course.sections) Mdc.parseChecked(section.seal)
    }

    @Test
    fun `a section stays sealed until everything before it is done`() {
        val (first, second) = course.sections
        val before = course.unitsOf(first).flatMap { it.lessons }
        val done = LessonRecord(1, 1.0, t0, t0)
        val almost = Progress(lessons = before.dropLast(1).associate { it.id to done })
        assertFalse(course.isSealed(first, Progress()))
        assertTrue(course.isSealed(second, almost))
        val inside = course.unitsOf(second).flatMap { it.lessons }
        assertTrue(course.sealedIds(almost).containsAll(inside.flatMap { it.teach } + inside.mapNotNull { it.reading }))
        val finished = almost.copy(lessons = almost.lessons + (before.last().id to done))
        assertFalse(course.isSealed(second, finished))
        assertTrue(course.sealedIds(finished).none { id -> inside.any { id in it.teach } })
    }

    @Test
    fun `a work's chapters each have their own place in the story`() {
        for ((work, chapters) in course.texts.filter { it.work != null }.groupBy { it.work!! }) {
            assertTrue("$work: chapters are counted from 1", chapters.all { it.chapter >= 1 })
            assertEquals("$work: two chapters share a number", chapters.size, chapters.map { it.chapter }.distinct().size)
        }
    }

    @Test
    fun `texts are made of phrases`() {
        for (text in course.texts) for (line in text.lines) {
            assertTrue("${text.id}: $line is not a phrase", course[line] is PhraseItem)
        }
        for (lesson in course.lessons) lesson.reading?.let { assertNotNull("${lesson.id} reads unknown $it", course.text(it)) }
    }

    @Test
    fun `a text grows only forward, and its last reading has every line`() {
        val order = course.lessons.flatMapIndexed { i, l -> l.teach.map { it to i } }.toMap()
        for (text in course.texts) {
            val readings = course.lessons.indices.filter { course.lessons[it].reading == text.id }
            assertTrue("${text.id} is never read", readings.isNotEmpty())
            for (line in text.lines) {
                assertTrue("${text.id}: $line is taught after the last lesson that reads it", order.getValue(line) <= readings.max())
            }
            for (i in readings) {
                assertTrue("${course.lessons[i].id} reads ${text.id} before any of it is taught", text.lines.any { order.getValue(it) <= i })
            }
        }
    }

    @Test
    fun `everything that speaks has something to say, and a way to check it was said`() {
        val all = clips(course)
        assertTrue(all.size > 150)
        for (clip in all) {
            assertTrue("${clip.id} says nothing", clip.candidates.isNotEmpty() && clip.candidates.all { it.isNotBlank() && it.length < 160 })
            assertTrue("${clip.id} has no respelling", clip.latin.isNotBlank())
            assertEquals(clip.id, clip.expect.size, clip.critical.size)
        }
        // Words with the hard consonants must be checked for them.
        val ankh = all.first { it.id == "w:anx" }
        assertTrue(ankh.critical.count { it } >= 2)
        // Numerals are spoken as their Egyptian number words.
        assertEquals("ḥeḥ", all.first { it.id == "s:C11" }.latin)
    }

    private fun play(session: Session, answer: (com.krbavcic.pentalingo.engine.Exercise) -> Answer): List<Pair<com.krbavcic.pentalingo.engine.Exercise, Outcome>> {
        val log = mutableListOf<Pair<com.krbavcic.pentalingo.engine.Exercise, Outcome>>()
        while (true) {
            val ex = session.advance() ?: break
            log += ex to session.submit(answer(ex)).outcome
            check(log.size < 120) { "session ran away" }
        }
        return log
    }

    @Test
    fun `a perfect learner walks the whole course`() {
        var progress = Progress()
        var now = t0
        // What each text's latest reading showed: a text that grows must end up shown whole.
        val lastShown = mutableMapOf<String, List<String>>()
        for (lesson in course.lessons) {
            val tested = mutableSetOf<String>()
            var sittings = 0
            while (!progress.isCompleted(lesson.id)) {
                assertTrue("${lesson.id} never completes", ++sittings <= 4)
                val session = Session.forLesson(course, progress, lesson, now, seed = lesson.id.hashCode().toLong() + sittings, clock = { now })
                val log = play(session) { it.solution() }
                for ((ex, outcome) in log) assertEquals("${lesson.id} ${ex.kind} ${ex.itemId}", Outcome.CORRECT, outcome)
                val learned = progress.memories.keys + session.result().introduced
                for (ex in log.map { it.first }.filterIsInstance<ReadText>()) {
                    assertTrue("${lesson.id} shows lines of ${ex.textId} not yet learned", learned.containsAll(ex.lines))
                    lastShown[ex.textId] = ex.lines
                }
                tested += log.filter { it.first !is Teach }.flatMap { it.first.credits + it.first.itemId }
                assertTrue("${lesson.id} sitting is too long: ${log.size}", log.size <= 32)
                progress = Recording.apply(course, progress, session.result()).progress
                now += day
            }
            for (id in lesson.teach) assertTrue("${lesson.id}: $id taught but never tested", id in tested)
        }
        assertEquals(course.lessons.size, progress.lessons.size)
        assertEquals(course.texts.map { it.id }.toSet(), progress.textsRead)
        for (text in course.texts) assertEquals("${text.id} is never shown whole", text.lines, lastShown[text.id])
    }

    @Test
    fun `an excerpt read before its text grew still reads as it did`() {
        // Unit 14 reads the serpent's second question; unit 15 adds the scene before it, where the
        // same lines also stand. A learner at unit 14 must see the three lines once, in order.
        val l74 = course.lesson("l74")!!
        var progress = Progress()
        var now = t0
        var shown: List<String>? = null
        for (lesson in course.lessons.takeWhile { it != l74 } + l74) {
            while (!progress.isCompleted(lesson.id)) {
                val session = Session.forLesson(course, progress, lesson, now, seed = 3, clock = { now })
                play(session) { it.solution() }.map { it.first }.filterIsInstance<ReadText>()
                    .firstOrNull { it.textId == "t:serpentspeaks" }?.let { shown = it.lines }
                progress = Recording.apply(course, progress, session.result()).progress
                now += day
            }
        }
        assertEquals(listOf("p:snake1", "p:snake2", "p:snake3"), shown)
    }

    @Test
    fun `a reading keeps every line in its place as its text grows`() {
        val learned = mutableSetOf<String>()
        val shown = mutableMapOf<String, MutableList<List<Int>>>()
        for (lesson in course.lessons) {
            learned += lesson.teach
            val text = course.text(lesson.reading ?: continue)!!
            val now = course.excerpt(text, learned::contains)
            assertTrue("${lesson.id} shows none of ${text.id}", now.isNotEmpty())
            val before = shown.getOrPut(text.id) { mutableListOf() }
            assertTrue("${lesson.id} moves or drops lines of ${text.id} read before", before.all(now::containsAll))
            before += now
        }
        fun upTo(text: String, line: String) = (0..course.text(text)!!.lines.lastIndexOf(line)).toList()
        // Unit 15 reads the serpent's speech whole, its questions twice over, before unit 30 adds
        // the sailor's answer after it.
        assertEquals(upTo("t:serpentspeaks", "p:snake3"), shown.getValue("t:serpentspeaks")[1])
        // Chapter 5 is read in three parts; lines it repeats from before wait for the parts they stand in.
        assertEquals(upTo("t:punt", "p:pu130b"), shown.getValue("t:punt")[0])
        assertEquals(upTo("t:punt", "p:pu149"), shown.getValue("t:punt")[1])
    }

    @Test
    fun `a hard review can ask every word and sentence, fairly and without help`() {
        val known = Progress(memories = course.items.associate { it.id to Memory(20.0, 5.0, t0, t0, bestTier = 4) })
        val factory = ExerciseFactory(course, Knowledge(course, known, t0), Random(5))
        val checker = Checker(course)
        fun means(w: WordItem) = (listOf(w.gloss) + w.accepts).map { it.lowercase() }
        val problems = mutableListOf<String>()
        for (mode in listOf(ReviewMode.ENGLISH, ReviewMode.TRANSLITERATION)) {
            for (item in course.items.filter { it is WordItem || (it is PhraseItem && mode == ReviewMode.ENGLISH) }) {
                for (reading in listOf(true, false)) for (tier in 1..4) {
                    val ex = factory.makeHard(item, mode, reading, tier)
                    if (ex == null) {
                        problems += "$mode ${item.id}: nothing to ask"
                        continue
                    }
                    val at = "$mode ${ex.kind} ${item.id}"
                    if (checker.check(ex, ex.solution()).outcome != Outcome.CORRECT) problems += "$at: its own answer is not accepted"
                    val prompt = when (ex) {
                        is MultipleChoice -> ex.prompt
                        is Arrange -> ex.prompt
                        else -> (ex as Spell).prompt
                    }
                    val given = if (mode == ReviewMode.ENGLISH) prompt.translit ?: prompt.audio else prompt.text
                    if (given != null) problems += "$at gives away $given"
                    // Another word that fits the question must not be there to be marked wrong.
                    if (item is WordItem && ex is MultipleChoice) for (choice in ex.choices.filterIndexed { i, _ -> i != ex.correct }) {
                        val other = course.require(choice.itemId!!) as WordItem
                        val fits = when {
                            prompt.mdc != null -> other.mdc == item.mdc
                            mode == ReviewMode.ENGLISH -> means(other).any { it in means(item) }
                            else -> Translit.normalize(other.translit) == Translit.normalize(item.translit)
                        }
                        if (fits) problems += "$at: ${other.id} fits too"
                    }
                }
            }
        }
        assertTrue(problems.distinct().take(20).joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun `a careless learner never gets stuck`() {
        val rng = Random(42)
        var progress = Progress()
        var now = t0
        for (lesson in course.lessons) {
            var sittings = 0
            while (!progress.isCompleted(lesson.id)) {
                assertTrue("${lesson.id} never completes", ++sittings <= 6)
                val session = Session.forLesson(course, progress, lesson, now, seed = rng.nextLong(), clock = { now })
                play(session) { ex ->
                    if (ex is MultipleChoice && rng.nextDouble() < 0.4) Answer.Pick((ex.correct + 1) % ex.choices.size) else ex.solution()
                }
                assertTrue(lesson.id, session.result().completed)
                progress = Recording.apply(course, progress, session.result()).progress
                now += day / 2
            }
        }
        // And review sessions keep working a month later.
        val review = Session.forReview(course, progress, now + 30 * day, seed = 1, clock = { now + 30 * day })
        assertNotNull(review)
        assertTrue(play(review!!) { it.solution() }.none { it.first.kind == ExerciseKind.TEACH })
    }
}
