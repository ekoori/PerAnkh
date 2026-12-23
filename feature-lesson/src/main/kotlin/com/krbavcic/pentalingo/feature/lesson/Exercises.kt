package com.krbavcic.pentalingo.feature.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krbavcic.pentalingo.core.ui.EvenRow
import com.krbavcic.pentalingo.core.ui.GlyphLine
import com.krbavcic.pentalingo.core.ui.Glyphs
import com.krbavcic.pentalingo.core.ui.IconKind
import com.krbavcic.pentalingo.core.ui.Palette
import com.krbavcic.pentalingo.core.ui.RoundIconButton
import com.krbavcic.pentalingo.core.ui.Tile
import com.krbavcic.pentalingo.core.ui.TileState
import com.krbavcic.pentalingo.core.ui.Type
import com.krbavcic.pentalingo.core.ui.Voice
import com.krbavcic.pentalingo.core.ui.glyphPaint
import com.krbavcic.pentalingo.core.ui.lineOf
import com.krbavcic.pentalingo.engine.Answer
import com.krbavcic.pentalingo.engine.Arrange
import com.krbavcic.pentalingo.engine.BuildNumber
import com.krbavcic.pentalingo.engine.Choice
import com.krbavcic.pentalingo.engine.Display
import com.krbavcic.pentalingo.engine.ExerciseKind
import com.krbavcic.pentalingo.engine.MultipleChoice
import com.krbavcic.pentalingo.engine.Numerals
import com.krbavcic.pentalingo.engine.Outcome
import com.krbavcic.pentalingo.engine.Pairs
import com.krbavcic.pentalingo.engine.ReadNumber
import com.krbavcic.pentalingo.engine.Spell
import com.krbavcic.pentalingo.engine.Verdict
import com.krbavcic.pentalingo.engine.itemTints
import com.krbavcic.pentalingo.engine.loneTints
import com.krbavcic.pentalingo.script.PlacedSign
import com.krbavcic.pentalingo.model.Course
import com.krbavcic.pentalingo.script.Mdc
import com.krbavcic.pentalingo.script.Translit
import kotlinx.coroutines.delay

/**
 * Lets a learner tap a sign to see what it is. Using it is free, but marks the answer as helped:
 * a right answer then counts as a near miss for the memory model.
 */
internal class SignHint(val course: Course, val enabled: Boolean, private val onUsed: () -> Unit) {
    fun describe(code: String): String {
        val s = course.signFor(code) ?: return code
        return when {
            s.role == com.krbavcic.pentalingo.model.SignRole.NUMERAL ->
                "${s.name} · ${Numerals.valueOf(code)?.let(Numerals::format)}"
            s.sounds.isNotEmpty() -> "${s.name} · ${Translit.display(s.sounds[0])}"
            else -> "${s.name} · ${s.meaning}"
        }
    }

    fun used() = onUsed()
}

/**
 * An item's signs in the learner's colours (Settings → Reading): by what each sign does, in its
 * tomb paint, or in plain ink. [mdc] or [words] is what is drawn; see [itemTints].
 */
@Composable
internal fun itemPaint(course: Course, itemId: String?, mdc: String? = null, words: List<String> = emptyList()): (PlacedSign) -> Color {
    val roles = remember(course, itemId, mdc, words) { itemTints(course, itemId?.let { course[it] }, mdc, words) }
    return glyphPaint(course, roles)
}

/** Signs drawn one by one, a palette or a spelling being built: each in the learner's colour for its own role. */
@Composable
internal fun lonePaint(course: Course): (PlacedSign) -> Color = glyphPaint(course, remember(course) { loneTints(course) })

@Composable
internal fun Instruction(text: String) {
    Text(Translit.display(text), style = Type.title, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
}

/**
 * The question itself: hieroglyphs, transliteration, English and audio, whichever it has.
 * A prompt that is only a sound plays itself, large, as soon as it appears.
 */
@Composable
internal fun Prompt(
    display: Display,
    voice: Voice,
    autoplayAudio: Boolean = true,
    hint: SignHint? = null,
    quadrat: androidx.compose.ui.unit.Dp? = null,
    /** The signs' colours, as the learner chose them: see [itemPaint]. */
    paint: (PlacedSign) -> Color = { Palette.ink },
) {
    val audioOnly = display.audio != null && display.mdc == null && display.words.isEmpty() &&
        display.translit == null && display.text == null
    var peek by remember(display) { mutableStateOf<String?>(null) }
    val onSign: ((com.krbavcic.pentalingo.script.PlacedSign) -> Unit)? = if (hint?.enabled == true) {
        { s ->
            peek = hint.describe(s.glyph.code)
            hint.used()
        }
    } else null
    Column(
        Modifier.fillMaxWidth().padding(bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (display.words.isNotEmpty()) {
            GlyphLine(display.words, quadrat = 50.dp, mirrored = display.mirrored, color = paint, onSign = onSign)
        } else display.mdc?.let { mdc ->
            val single = Mdc.parse(mdc).signs.size == 1
            Glyphs(
                mdc, quadrat = quadrat ?: if (single) 104.dp else 64.dp, mirrored = display.mirrored,
                color = paint, highlight = display.highlight, onSign = onSign,
            )
        }
        when {
            peek != null -> {
                Text(peek!!, style = Type.body.copy(color = Palette.lapisDeep))
                // Said when it happens, so "Right — with a hint" is no surprise: a learner who
                // tapped a sign took the result for a wrong answer.
                Text("With a hint, a right answer counts as nearly right.", style = Type.small)
            }
            onSign != null -> Text("Tap a sign for a hint", style = Type.small)
        }
        display.translit?.let { Text(Translit.display(it), style = Type.translit.copy(fontSize = 26.sp, lineHeight = 32.sp)) }
        display.text?.let { Text("“$it”", style = Type.title, textAlign = TextAlign.Center) }
        if (display.audio != null && voice.has(display.audio)) {
            LaunchedEffect(display.audio) { if (autoplayAudio || audioOnly) voice.play(display.audio) }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(
                    IconKind.SPEAKER, { voice.play(display.audio) },
                    size = if (audioOnly) 84.dp else 52.dp, description = "Play the sound",
                )
                SlowButton { voice.play(display.audio, slow = true) }
            }
        }
    }
}

/** "Slow": the same clip at 70% speed, for catching every consonant. */
@Composable
internal fun SlowButton(onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Palette.lapisLight.copy(alpha = 0.35f))
            .border(1.5.dp, Palette.lapis, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text("slow", style = Type.label.copy(color = Palette.lapisDeep))
    }
}

private fun stateFor(index: Int, picked: Int?, correct: Int, verdict: Verdict?): TileState = when {
    verdict == null -> if (index == picked) TileState.SELECTED else TileState.IDLE
    index == correct -> TileState.CORRECT
    index == picked -> if (verdict.outcome == Outcome.NEAR) TileState.NEAR else TileState.WRONG
    else -> TileState.DIM
}

@Composable
private fun ChoiceFace(choice: Choice, course: Course, glyphSize: androidx.compose.ui.unit.Dp = 54.dp) {
    when {
        choice.mdc != null -> Glyphs(
            choice.mdc!!, quadrat = glyphSize, modifier = Modifier.padding(10.dp),
            color = itemPaint(course, choice.itemId, choice.mdc),
        )
        choice.translit != null -> Text(
            Translit.display(choice.translit!!), style = Type.translit.copy(fontSize = 26.sp, lineHeight = 30.sp),
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp), textAlign = TextAlign.Center,
        )
        else -> Text(
            Translit.display(choice.label.orEmpty()), style = Type.body.copy(fontSize = 17.sp),
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 14.dp), textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun ChoiceExercise(
    ex: MultipleChoice,
    course: Course,
    verdict: Verdict?,
    voice: Voice,
    onTap: () -> Unit,
    onPending: (Answer?) -> Unit,
    hint: SignHint? = null,
) {
    var picked by remember { mutableStateOf<Int?>(null) }
    if (ex.kind == ExerciseKind.SOUND_OUT) ReadItYourself()
    Instruction(ex.instruction)
    Prompt(
        ex.prompt, voice, autoplayAudio = ex.kind in AUDIO_KINDS, hint = hint,
        paint = itemPaint(course, ex.itemId, ex.prompt.mdc, ex.prompt.words),
    )

    fun pick(i: Int) {
        if (verdict != null) return
        picked = i
        onTap()
        onPending(Answer.Pick(i))
    }

    val grid = ex.choices.all { it.mdc != null || (it.translit != null && it.translit!!.length <= 4) }
    if (grid) {
        ex.choices.chunked(2).forEachIndexed { row, pair ->
            EvenRow(Modifier.padding(bottom = 12.dp)) {
                pair.forEachIndexed { col, choice ->
                    val i = row * 2 + col
                    Tile(
                        stateFor(i, picked, ex.correct, verdict), { pick(i) },
                        Modifier.weight(1f).heightIn(min = 96.dp),
                    ) { ChoiceFace(choice, course) }
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ex.choices.forEachIndexed { i, choice ->
                Tile(stateFor(i, picked, ex.correct, verdict), { pick(i) }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    ChoiceFace(choice, course)
                }
            }
        }
    }
}

private val AUDIO_KINDS = setOf(ExerciseKind.LISTEN_TO_SIGN, ExerciseKind.LISTEN_TO_WORD, ExerciseKind.SOUND_TO_SIGN, ExerciseKind.SOUND_TO_WORD)

@Composable
private fun TileFaceSmall(choice: Choice, course: Course, glyphSize: androidx.compose.ui.unit.Dp = 38.dp) {
    when {
        choice.mdc != null -> Glyphs(
            choice.mdc!!, quadrat = glyphSize, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            color = itemPaint(course, choice.itemId, choice.mdc),
        )
        choice.translit != null -> Text(
            Translit.display(choice.translit!!), style = Type.translit.copy(fontSize = 24.sp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), textAlign = TextAlign.Center,
        )
        else -> Text(
            choice.label.orEmpty(), style = Type.body,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), textAlign = TextAlign.Center,
        )
    }
}

/**
 * Build an answer from tiles. Tapping a tile moves it onto the ruled line; tapping it there
 * sends it back. Nothing else moves: the slot it leaves keeps its size, and the line has room for
 * the whole answer from the start, so laying it never slides the bank under the finger. (Only more
 * tiles than the answer needs can; room for every tile would push the bank off a small screen.)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ArrangeExercise(
    ex: Arrange,
    course: Course,
    verdict: Verdict?,
    voice: Voice,
    onTap: () -> Unit,
    onPending: (Answer?) -> Unit,
    hint: SignHint? = null,
) {
    var chosen by remember { mutableStateOf(listOf<Int>()) }
    fun update(next: List<Int>) {
        chosen = next
        onTap()
        onPending(if (next.isEmpty()) null else Answer.Tiles(next.map { ex.tiles[it].face }))
    }
    Instruction(ex.instruction)
    Prompt(ex.prompt, voice, autoplayAudio = false, hint = hint, paint = itemPaint(course, ex.itemId, ex.prompt.mdc, ex.prompt.words))

    val lineState = when (verdict?.outcome) {
        null -> TileState.IDLE
        Outcome.CORRECT -> TileState.CORRECT
        Outcome.NEAR -> TileState.NEAR
        Outcome.WRONG -> TileState.WRONG
    }
    val answer = remember(ex) {
        ex.answers.maxByOrNull { it.size }.orEmpty().mapNotNull { face -> ex.tiles.firstOrNull { it.face == face } }
    }
    Box(
        Modifier
            .padding(bottom = 18.dp)
            .fillMaxWidth()
            .heightIn(min = 120.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.sheetLight.copy(alpha = 0.55f))
            .border(1.5.dp, Palette.edge.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .ruled()
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        // Unseen and unheard, the answer's own tiles hold its room open: a line that grew with its
        // third row pushed the bank down as a learner was reaching for it.
        AnswerLine(Modifier.alpha(0f).clearAndSetSemantics {}) {
            answer.forEach { tile -> Tile(TileState.IDLE, null, Modifier.padding(top = 6.dp)) { TileFaceSmall(tile, course) } }
        }
        AnswerLine {
            chosen.forEach { i ->
                Tile(lineState, if (verdict == null) ({ update(chosen - i) }) else null, Modifier.padding(top = 6.dp)) {
                    TileFaceSmall(ex.tiles[i], course)
                }
            }
        }
    }
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ex.tiles.forEachIndexed { i, tile ->
            if (i in chosen) {
                // The word stays in its place, faded, so the bank keeps its shape and the eye its
                // bearings; tapping it here sends it back from the line.
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Palette.inkGhost)
                        .then(if (verdict == null) Modifier.clickable { update(chosen - i) } else Modifier),
                ) {
                    // The room a Tile takes: its face, and the edge under it.
                    Box(Modifier.padding(bottom = 3.dp).alpha(0.35f)) { TileFaceSmall(tile, course) }
                }
            } else {
                Tile(if (verdict == null) TileState.IDLE else TileState.DIM, if (verdict == null) ({ update(chosen + i) }) else null) {
                    TileFaceSmall(tile, course)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnswerLine(modifier: Modifier = Modifier, tiles: @Composable () -> Unit) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { tiles() }
}

/**
 * Over a word the course has not taught: it is asked on purpose. A learner took one for a lesson
 * that forgot to teach its word, so the exercise now says what it is, and why it is fair.
 */
@Composable
private fun ReadItYourself() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.goldLight.copy(alpha = 0.45f))
            .border(1.5.dp, Palette.gold, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text("Read it yourself", style = Type.heading.copy(color = Palette.goldInk))
        Text(
            "You have never been taught this word, but you know every sign in it. Sound it out, as Champollion read the cartouches.",
            style = Type.body,
        )
    }
}

/** Faint ruling, like the guide lines a scribe drew before writing. */
private fun Modifier.ruled(): Modifier = drawBehind {
    var y = 58f * density
    while (y < size.height - 8f * density) {
        drawLine(Palette.edge.copy(alpha = 0.55f), Offset(14f * density, y), Offset(size.width - 14f * density, y), 1.5f * density)
        y += 56f * density
    }
}

/** Spell a word by tapping its signs in order. Repeats are allowed: ḫwfw has its w twice. */
@Composable
internal fun SpellExercise(
    ex: Spell,
    course: Course,
    verdict: Verdict?,
    voice: Voice,
    onTap: () -> Unit,
    onPending: (Answer?) -> Unit,
) {
    var chosen by remember { mutableStateOf(listOf<String>()) }
    fun update(next: List<String>) {
        chosen = next
        onTap()
        onPending(if (next.isEmpty()) null else Answer.Signs(next))
    }
    Instruction(ex.instruction)
    Prompt(ex.prompt, voice, autoplayAudio = false, paint = itemPaint(course, ex.itemId, ex.prompt.mdc, ex.prompt.words))
    // The palette and the spelling being built are coloured sign by sign, never by the answer:
    // colouring them by the word would show which tiles belong to it.
    val loose = lonePaint(course)

    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.sheetLight.copy(alpha = 0.7f))
            .border(2.dp, if (verdict?.outcome == Outcome.CORRECT) Palette.turquoise else Palette.edge, RoundedCornerShape(16.dp))
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            verdict?.outcome == Outcome.CORRECT -> Glyphs(ex.mdc, quadrat = 64.dp, color = itemPaint(course, ex.itemId, ex.mdc))
            chosen.isEmpty() -> Text("Tap the signs in order", style = Type.bodySoft)
            else -> Glyphs(chosen.joinToString("-"), quadrat = 56.dp, color = loose)
        }
        if (chosen.isNotEmpty() && verdict == null) {
            RoundIconButton(
                IconKind.BACKSPACE, { update(chosen.dropLast(1)) }, Modifier.align(Alignment.TopEnd),
                size = 36.dp, fill = Palette.sheetDeep, tint = Palette.inkSoft, description = "Remove last sign",
            )
        }
    }
    Spacer(Modifier.height(18.dp))
    ex.palette.chunked(4).forEach { row ->
        EvenRow(Modifier.padding(bottom = 10.dp), gap = 10.dp) {
            row.forEach { code ->
                Tile(if (verdict == null) TileState.IDLE else TileState.DIM, if (verdict == null) ({ update(chosen + code) }) else null,
                    Modifier.weight(1f).aspectRatio(1f)) {
                    Glyphs(code, quadrat = 46.dp, color = loose, description = course.signFor(code)?.name)
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun Keypad(onKey: (Char) -> Unit, onBack: () -> Unit, enabled: Boolean) {
    val keys = listOf("123", "456", "789", "<0 ")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        keys.forEach { row ->
            EvenRow(gap = 10.dp) {
                row.forEach { k ->
                    when (k) {
                        ' ' -> Spacer(Modifier.weight(1f))
                        '<' -> Tile(TileState.IDLE, if (enabled) onBack else null, Modifier.weight(1f).height(58.dp)) {
                            com.krbavcic.pentalingo.core.ui.DrawnIcon(IconKind.BACKSPACE, Modifier.size(26.dp), Palette.inkSoft)
                        }
                        else -> Tile(TileState.IDLE, if (enabled) ({ onKey(k) }) else null, Modifier.weight(1f).height(58.dp)) {
                            Text(k.toString(), style = Type.title)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReadNumberExercise(ex: ReadNumber, course: Course, verdict: Verdict?, onTap: () -> Unit, onPending: (Answer?) -> Unit, hint: SignHint? = null) {
    var typed by remember { mutableStateOf("") }
    fun update(next: String) {
        typed = next.take(8)
        onTap()
        onPending(typed.toIntOrNull()?.let { Answer.Value(it) })
    }
    Instruction(ex.instruction)
    // Numbers are counted sign by sign, so they are drawn large enough to count.
    Prompt(Display(mdc = ex.mdc), voice = com.krbavcic.pentalingo.core.ui.rememberVoice(), hint = hint, quadrat = 104.dp, paint = lonePaint(course))
    Text(
        typed.toIntOrNull()?.let(Numerals::format) ?: "?",
        style = Type.display.copy(fontSize = 40.sp, color = if (verdict == null) Palette.ink else Palette.inkSoft),
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        textAlign = TextAlign.Center,
    )
    Keypad({ update(typed + it) }, { update(typed.dropLast(1)) }, enabled = verdict == null)
}

@Composable
internal fun BuildNumberExercise(ex: BuildNumber, course: Course, verdict: Verdict?, onTap: () -> Unit, onPending: (Answer?) -> Unit) {
    var chosen by remember { mutableStateOf(listOf<String>()) }
    fun update(next: List<String>) {
        chosen = next
        onTap()
        onPending(if (next.isEmpty()) null else Answer.Signs(next))
    }
    Instruction(ex.instruction)
    val loose = lonePaint(course)
    Text(Numerals.format(ex.value), style = Type.display.copy(fontSize = 44.sp), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    Spacer(Modifier.height(14.dp))
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.sheetLight.copy(alpha = 0.7f))
            .border(2.dp, Palette.edge, RoundedCornerShape(16.dp))
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val mdc = Numerals.group(chosen)
        if (mdc == null) Text("Tap the signs to write it", style = Type.bodySoft) else Glyphs(mdc, quadrat = 58.dp, color = loose)
        if (chosen.isNotEmpty() && verdict == null) {
            RoundIconButton(
                IconKind.BACKSPACE, { update(chosen.dropLast(1)) }, Modifier.align(Alignment.TopEnd),
                size = 36.dp, fill = Palette.sheetDeep, tint = Palette.inkSoft, description = "Remove last sign",
            )
        }
    }
    Spacer(Modifier.height(18.dp))
    ex.numerals.chunked(4).forEach { row ->
        EvenRow(Modifier.padding(bottom = 10.dp), gap = 10.dp) {
            row.forEach { (code, value) ->
                Tile(if (verdict == null) TileState.IDLE else TileState.DIM, if (verdict == null) ({ update(chosen + code) }) else null,
                    Modifier.weight(1f).heightIn(min = 92.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Glyphs(
                            code, quadrat = 40.dp, modifier = Modifier.padding(top = 8.dp),
                            color = loose, description = course.signFor(code)?.name,
                        )
                        Text(Numerals.format(value), style = Type.small, modifier = Modifier.padding(bottom = 6.dp))
                    }
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/**
 * Two tiles side by side, both as tall as the second one's label needs: a long meaning takes three
 * lines, more with large text, and a fixed height cut it off. The signs in the first are fitted
 * into that height.
 */
@Composable
private fun PairRow(tiles: @Composable () -> Unit) {
    Layout(tiles, Modifier.fillMaxWidth()) { (signs, label), constraints ->
        val gap = 14.dp.roundToPx()
        val width = (constraints.maxWidth - gap) / 2
        val second = label.measure(Constraints(minWidth = width, maxWidth = width, minHeight = 76.dp.roundToPx()))
        val first = signs.measure(Constraints.fixed(width, second.height))
        layout(constraints.maxWidth, second.height) {
            first.placeRelative(0, 0)
            second.placeRelative(width + gap, 0)
        }
    }
}

/**
 * Match signs to sounds or words to meanings. A wrong pairing flashes red and is remembered as a
 * slip for both items, but the exercise simply carries on until everything is matched.
 */
@Composable
internal fun PairsExercise(ex: Pairs, course: Course, verdict: Verdict?, voice: Voice, onTap: () -> Unit, onDone: (Answer) -> Unit) {
    var left by remember { mutableStateOf<Int?>(null) }
    var right by remember { mutableStateOf<Int?>(null) }
    var matched by remember { mutableStateOf(setOf<Int>()) }
    var missed by remember { mutableStateOf(setOf<String>()) }
    var wrongFlash by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(wrongFlash) {
        if (wrongFlash != null) {
            delay(650)
            wrongFlash = null
        }
    }

    fun attempt(l: Int?, r: Int?) {
        if (l == null || r == null) return
        if (ex.match[l] == r) {
            matched = matched + l
            voice.play(ex.left[l].itemId)
            if (matched.size == ex.left.size) onDone(Answer.Matched(missed))
        } else {
            wrongFlash = l to r
            missed = missed + listOfNotNull(ex.left[l].itemId, ex.right[r].itemId)
        }
        left = null
        right = null
    }

    Instruction(ex.instruction)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ex.left.forEachIndexed { i, c ->
            PairRow {
                val state = when {
                    i in matched -> TileState.CORRECT
                    wrongFlash?.first == i -> TileState.WRONG
                    left == i -> TileState.SELECTED
                    else -> TileState.IDLE
                }
                // A matched pair can be heard again, during the exercise and after it.
                Tile(state, if (i in matched || verdict != null) ({ voice.play(c.itemId) }) else ({ onTap(); left = i; attempt(i, right) })) {
                    TileFaceSmall(c, course, glyphSize = 52.dp)
                }
                val partner = ex.match.indexOf(i)
                val done = partner in matched
                val rightState = when {
                    done -> TileState.CORRECT
                    wrongFlash?.second == i -> TileState.WRONG
                    right == i -> TileState.SELECTED
                    else -> TileState.IDLE
                }
                Tile(rightState, if (done || verdict != null) ({ ex.left.getOrNull(partner)?.let { voice.play(it.itemId) } }) else ({ onTap(); right = i; attempt(left, i) })) {
                    TileFaceSmall(ex.right[i], course)
                }
            }
        }
    }
}
