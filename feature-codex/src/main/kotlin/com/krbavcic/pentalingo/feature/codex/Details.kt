package com.krbavcic.pentalingo.feature.codex

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.krbavcic.pentalingo.core.ui.Chip
import com.krbavcic.pentalingo.core.ui.Glyphs
import com.krbavcic.pentalingo.core.ui.glyphPaint
import com.krbavcic.pentalingo.core.ui.IconKind
import com.krbavcic.pentalingo.core.ui.Interlinear
import com.krbavcic.pentalingo.core.ui.LocalGlyphColours
import com.krbavcic.pentalingo.core.ui.Palette
import com.krbavcic.pentalingo.core.ui.ReportFlag
import com.krbavcic.pentalingo.core.ui.RoundIconButton
import com.krbavcic.pentalingo.core.ui.Rubric
import com.krbavcic.pentalingo.core.ui.TintLegend
import com.krbavcic.pentalingo.core.ui.Type
import com.krbavcic.pentalingo.core.ui.Voice
import com.krbavcic.pentalingo.core.ui.describeItem
import com.krbavcic.pentalingo.engine.Awards
import com.krbavcic.pentalingo.engine.Knowledge
import com.krbavcic.pentalingo.engine.Numerals
import com.krbavcic.pentalingo.engine.distinctReadings
import com.krbavcic.pentalingo.engine.grammarTints
import com.krbavcic.pentalingo.engine.readingsInWord
import com.krbavcic.pentalingo.engine.SignReading
import com.krbavcic.pentalingo.engine.soundIn
import com.krbavcic.pentalingo.engine.soundTint
import com.krbavcic.pentalingo.engine.itemTints
import com.krbavcic.pentalingo.model.Award
import com.krbavcic.pentalingo.model.ConceptItem
import com.krbavcic.pentalingo.model.GlyphColours
import com.krbavcic.pentalingo.model.Memory
import com.krbavcic.pentalingo.model.PhraseItem
import com.krbavcic.pentalingo.model.SignItem
import com.krbavcic.pentalingo.model.SignRole
import com.krbavcic.pentalingo.model.WordItem
import com.krbavcic.pentalingo.script.Mdc
import com.krbavcic.pentalingo.script.Pronounce
import com.krbavcic.pentalingo.script.Translit
import kotlin.math.roundToInt

@Composable
private fun SheetColumn(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(Palette.sheetLight)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

/**
 * What the memory model thinks of an item, in words: recall now, and roughly when it will next
 * need a review. Shown so the scheduling is not a black box.
 */
@Composable
private fun MemoryLine(k: Knowledge, id: String) {
    val m = k.memory(id) ?: return
    val recall = (k.recall(id) * 100).roundToInt()
    // Days from now until recall falls to the review threshold, from the forgetting curve.
    val target = 0.85
    val totalDays = m.stability * ((Math.pow(target, 1 / Memory.DECAY) - 1) / Memory.FACTOR)
    val left = (totalDays - m.elapsedDays(k.now)).coerceAtLeast(0.0)
    val due = when {
        left < 0.5 -> "due for review now"
        left < 1.5 -> "review in about a day"
        else -> "review in about ${left.roundToInt()} days"
    }
    Text("Recall $recall% · $due · reviewed ${m.reps} ${if (m.reps == 1) "time" else "times"}", style = Type.small)
    if (m.stability >= Memory.MASTERED_DAYS) Chip("Mastered", color = Palette.gold, textColor = Palette.ink)
}

/** How common a word is in real texts, from its count in 10,000 words. */
private fun frequencyLine(perTenThousand: Double): String = when {
    perTenThousand >= 10 -> "In real texts: about 1 word in ${(10_000 / perTenThousand).roundToInt()}"
    perTenThousand >= 1 -> "In real texts: about ${perTenThousand.roundToInt()} in every 10,000 words"
    else -> "Rare in the texts counted: fewer than 1 in 10,000 words"
}

@Composable
fun SignDetail(k: Knowledge, sign: SignItem, voice: Voice) {
    val course = k.course
    SheetColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Palette.sheet)
                    .border(2.dp, Palette.edge.copy(alpha = 0.6f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) { Glyphs(sign.code, quadrat = 84.dp, color = { signColor(k, sign) }) }
            Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(sign.name.replaceFirstChar { it.uppercase() }, style = Type.title)
                Text("Gardiner ${sign.code}", style = Type.small)
                when {
                    sign.role == SignRole.NUMERAL -> Text(Numerals.valueOf(sign.code)?.let(Numerals::format).orEmpty(), style = Type.title)
                    sign.sounds.isNotEmpty() -> Text(sign.sounds.joinToString(" / ") { Translit.display(it) }, style = Type.translit)
                }
            }
            if (voice.has(sign.id)) RoundIconButton(IconKind.SPEAKER, { voice.play(sign.id) }, description = "Hear it")
            ReportFlag({ mapOf("screen" to "codex") + describeItem(course, sign.id, voice) }, Modifier.padding(start = 8.dp))
        }
        MemoryLine(k, sign.id)
        sign.meaning?.let { Text(if (sign.role == SignRole.DETERMINATIVE) "Marks: $it" else "Means: $it", style = Type.heading) }
        sign.hint?.let { Text(Translit.display(it), style = Type.body) }
        sign.note?.let { Text(Translit.display(it), style = Type.bodySoft.copy(fontStyle = FontStyle.Italic)) }
        val words = course.words.filter { k.isIntroduced(it.id) && sign.code in Mdc.parse(it.mdc).signs }
        if (words.isNotEmpty()) {
            Rubric("In words you know")
            words.take(8).forEach { w ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val paint = glyphPaint(course, remember(w) { itemTints(course, w) })
                    Box(Modifier.width(110.dp)) { Glyphs(w.mdc, quadrat = 30.dp, color = paint) }
                    Text("${Translit.display(w.translit)} — ${w.gloss}", style = Type.body)
                }
            }
        }
    }
}

@Composable
fun WordDetail(k: Knowledge, word: WordItem, voice: Voice) {
    val course = k.course
    SheetColumn {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Glyphs(word.mdc, quadrat = 72.dp, color = { s -> course.signFor(s.glyph.code)?.let { signColor(k, it) } ?: Palette.ink })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(word.gloss.replaceFirstChar { it.uppercase() }, style = Type.title)
                Text("${Translit.display(word.translit)} · said “${Pronounce.latin(word.translit)}”", style = Type.translit)
            }
            if (voice.has(word.id)) RoundIconButton(IconKind.SPEAKER, { voice.play(word.id) }, description = "Hear it")
            ReportFlag({ mapOf("screen" to "codex") + describeItem(course, word.id, voice) }, Modifier.padding(start = 8.dp))
        }
        MemoryLine(k, word.id)
        course.frequency[word.id]?.let { Text(frequencyLine(it), style = Type.small) }
        Rubric("Sign by sign")
        for (reading in distinctReadings(readingsInWord(course, word))) {
            val code = reading.code
            val s = course.signFor(code)
            val sound = soundIn(course, reading)
            Row(verticalAlignment = Alignment.CenterVertically) {
                // What the sign does in this word: read, repeating a sound, or classifying it.
                val paint = glyphPaint(course) { soundTint(course, reading) }
                Box(Modifier.width(52.dp), contentAlignment = Alignment.Center) { Glyphs(code, quadrat = 30.dp, color = paint) }
                Text(
                    when {
                        s == null -> code
                        sound != null -> "${s.name} — ${Translit.display(sound)}"
                        (reading as? SignReading.Silent)?.classifies == true || s.role == SignRole.DETERMINATIVE ->
                            "${s.name} — silent, marks ${(reading as? SignReading.Silent)?.marks ?: s.meaning}"
                        reading is SignReading.Silent && s.sounds.isNotEmpty() -> "${s.name} — silent"
                        s.sounds.isNotEmpty() -> "${s.name} — ${Translit.display(s.sounds[0])}"
                        else -> s.name
                    },
                    style = Type.body,
                )
            }
        }
        word.note?.let { Text(Translit.display(it), style = Type.bodySoft.copy(fontStyle = FontStyle.Italic)) }
    }
}

/** Which lesson taught an item. */
@Composable
private fun LessonLine(k: Knowledge, id: String) {
    val lesson = k.course.lessonTeaching(id) ?: return
    Text("From lesson ${lesson.id.removePrefix("l")}, ${lesson.title}", style = Type.small)
}

/**
 * A line of a text, opened from the library: the card its lesson began with, for going back to how
 * the line is built once the lesson is long done.
 */
@Composable
fun PhraseDetail(k: Knowledge, phrase: PhraseItem, voice: Voice) {
    val course = k.course
    val tints = remember(phrase) { phrase.tokens.map { grammarTints(course, it) } }
    SheetColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Rubric("Phrase", Modifier.weight(1f))
            ReportFlag({ mapOf("screen" to "reader", "card" to "phrase") + describeItem(course, phrase.id, voice) })
        }
        Interlinear(phrase, course, tints, voice)
        if (LocalGlyphColours.current == GlyphColours.BY_ROLE) TintLegend(tints.flatten().toSet())
        Text(phrase.translation.replaceFirstChar { it.uppercase() }, style = Type.title)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Translit.display(phrase.translit), style = Type.translit)
                Text("said “${Pronounce.latin(phrase.translit)}”", style = Type.bodySoft)
            }
            if (voice.has(phrase.id)) RoundIconButton(IconKind.SPEAKER, { voice.play(phrase.id) }, description = "Hear the line")
        }
        phrase.literal?.let { Text("Word for word: $it", style = Type.bodySoft.copy(fontStyle = FontStyle.Italic)) }
        phrase.note?.let { Text(Translit.display(it), style = Type.body) }
        Text("Tap a word to hear it alone.", style = Type.small)
        // A line can be read before its own lesson, once all its words are known from elsewhere.
        if (k.isIntroduced(phrase.id)) LessonLine(k, phrase.id)
        MemoryLine(k, phrase.id)
    }
}

@Composable
fun AwardDetail(k: Knowledge, award: Award) {
    val earned = award.id in k.progress.awards
    val at = Awards.progress(award, k.course, k.progress, k.now)
    SheetColumn {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(
                        if (earned) Brush.radialGradient(listOf(Palette.goldLight, Palette.gold))
                        else Brush.radialGradient(listOf(Palette.sheetLight, Palette.sheetDeep)),
                    )
                    .border(3.dp, if (earned) Palette.goldDeep else Palette.edge, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Glyphs(award.sign, quadrat = 54.dp, color = { if (earned) Palette.ink else Palette.inkFaint }) }
            Column(Modifier.weight(1f)) {
                Text(award.title, style = Type.title)
                Text(Translit.display(award.egyptian), style = Type.translit)
                Text(if (earned) "Earned" else award.howTo, style = Type.small)
            }
        }
        if (!earned && at.target > 1) Measured(at.fraction, "${at.current.coerceAtMost(at.target)} of ${at.target}")
        Text(Translit.display(award.lore), style = Type.body.copy(fontStyle = FontStyle.Italic))
    }
}

/** A grammar card, a note or a culture card, opened from the codex: as it was taught, with its table. */
@Composable
fun ConceptDetail(k: Knowledge, concept: ConceptItem, voice: Voice) {
    SheetColumn {
        com.krbavcic.pentalingo.core.ui.Rubric(
            when {
                concept.culture -> "Culture"
                concept.table != null -> "Grammar"
                else -> "Note"
            },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(concept.title, style = Type.display, modifier = Modifier.weight(1f))
            ReportFlag({ mapOf("screen" to "codex") + describeItem(k.course, concept.id, null) }, Modifier.padding(start = 8.dp))
        }
        // A card's signs have no roles to show: by role they stay in ink, paint follows the choice.
        val paint = glyphPaint(k.course) { null }
        concept.mdc?.let { Glyphs(it, quadrat = 56.dp, mirrored = concept.mirrored, color = paint) }
        Text(Translit.display(concept.body), style = Type.body)
        concept.table?.let { com.krbavcic.pentalingo.core.ui.GrammarTableView(it, glyphColor = paint, course = k.course, voice = voice) }
        LessonLine(k, concept.id)
        MemoryLine(k, concept.id)
    }
}
