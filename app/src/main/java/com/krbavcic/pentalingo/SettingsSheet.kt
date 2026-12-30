package com.krbavcic.pentalingo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.krbavcic.pentalingo.core.ui.Glyphs
import com.krbavcic.pentalingo.core.ui.PaintButton
import com.krbavcic.pentalingo.core.ui.Palette
import com.krbavcic.pentalingo.core.ui.Rubric
import com.krbavcic.pentalingo.core.ui.Type
import androidx.compose.ui.text.style.TextAlign
import com.krbavcic.pentalingo.model.GlyphColours
import com.krbavcic.pentalingo.model.Progress
import com.krbavcic.pentalingo.model.ProgressFile
import com.krbavcic.pentalingo.data.Latest
import com.krbavcic.pentalingo.data.Settings
import com.krbavcic.pentalingo.model.UnitColor
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/** Problem reports kept on this device: how many, how many are still waiting to go out. */
class ReportOptions(
    val saved: Int,
    val unsent: Int,
    val sending: Boolean,
    val sendResult: String?,
    val path: String,
    val onSend: () -> Unit,
    val onShare: () -> Unit,
    val onClear: () -> Unit,
)

/** Taking progress to another device, or keeping a copy, as a file. */
class ProgressFileOptions(
    /** False until something has been learned: there would be nothing in the file. */
    val canSave: Boolean,
    val onSave: () -> Unit,
    val onRestore: () -> Unit,
)

/** Tester mode's switches. */
class TesterOptions(
    val onTester: (Boolean) -> Unit,
    val onOpenAnyLesson: (Boolean) -> Unit,
    val onAnswerButton: (Boolean) -> Unit,
    /** Plays the moment a sealed section opens, without opening it; null if there is no second section. */
    val onPreviewReveal: (() -> Unit)? = null,
)

/** What the About page knows about the newest release. */
sealed interface LatestRelease {
    data object NotChecked : LatestRelease
    data object Checking : LatestRelease
    data class Found(val latest: Latest) : LatestRelease

    /** Neither GitHub nor the Per Ankh server answered. */
    data object Unreachable : LatestRelease
}

/** The About page: this build, the newest release, and where to read more. */
class AboutOptions(
    /** The version installed, as released: "0.3.0". */
    val version: String,
    /**
     * The commit the app was built from, "+" if it had uncommitted changes: for testers. Empty for
     * everyone else, to whom it would say nothing, and outside a git checkout.
     */
    val buildCommit: String = "",
    /** That commit's day, "2026-11-15". */
    val buildDay: String = "",
    /** "Tell me when a new version is out": on or off, or null where it is not offered (Google Play's build). */
    val notices: Boolean? = null,
    val onNotices: (Boolean) -> Unit = {},
    val latest: LatestRelease,
    val onCheck: () -> Unit,
    /** Opens a web page in the browser. */
    val onOpen: (String) -> Unit,
    /** The newest release's page, whichever it is, for when it cannot be looked up. */
    val latestUrl: String,
    val projectUrl: String,
    val privacyUrl: String,
    /**
     * The app's page on Google Play, in the build from Google Play, which Play keeps up to date; null
     * in the build from GitHub, which looks up the newest release itself.
     */
    val storeUrl: String?,
    /** Where to support Per Ankh, in the build from GitHub; null in Google Play's, which may not link to payments. */
    val sponsorUrl: String? = null,
)

private enum class Page(val label: String) { SETTINGS("Settings"), TESTING("Testing"), ABOUT("About") }

/** How many taps on the About page's hieroglyphs bring out the Testing page. */
private const val TAPS_FOR_TESTING = 10

@Composable
fun SettingsSheet(
    settings: Settings,
    onSounds: (Boolean) -> Unit,
    onAutoplay: (Boolean) -> Unit,
    onHighContrast: (Boolean) -> Unit,
    onTextScale: (Int) -> Unit,
    onGlyphColours: (GlyphColours) -> Unit,
    onReset: () -> Unit,
    file: ProgressFileOptions,
    reports: ReportOptions,
    tester: TesterOptions,
    about: AboutOptions,
) {
    var page by rememberSaveable { mutableStateOf(Page.SETTINGS) }
    // The Testing page is for people who test the course, so learners are not shown it: ten taps on
    // the hieroglyphs of the About page bring it out. It stays while tester mode is on; otherwise
    // it is gone the next time this sheet opens.
    var testing by rememberSaveable { mutableStateOf(settings.tester) }
    Column(
        Modifier
            .fillMaxWidth()
            // One height for every page, so the tabs stay where the finger left them.
            .sheetHeight(max = 660.dp)
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(Palette.sheetLight)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        PageTabs(Page.entries.filter { it != Page.TESTING || testing }, page) { page = it }
        // Each page scrolls on its own, from the top.
        key(page) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (page) {
                    Page.SETTINGS -> SettingsPage(settings, onSounds, onAutoplay, onHighContrast, onTextScale, onGlyphColours, onReset, file, reports)
                    Page.TESTING -> TestingPage(settings, reports, tester)
                    Page.ABOUT -> AboutPage(about) {
                        testing = true
                        page = Page.TESTING
                    }
                }
            }
        }
    }
}

/**
 * Four fifths of the screen's height, and no more than [max]. (A fillMaxHeight followed by
 * heightIn(max) is not capped: the fill fixes the height first, so a tablet got a sheet of mostly
 * empty papyrus.)
 */
private fun Modifier.sheetHeight(max: Dp): Modifier = layout { measurable, constraints ->
    val height = (constraints.maxHeight * 0.8f).roundToInt().coerceAtMost(max.roundToPx())
    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** The pages' names, picked the way the app's own tabs are. */
@Composable
private fun PageTabs(pages: List<Page>, selected: Page, onSelect: (Page) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (page in pages) {
            val on = page == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) Palette.lapis.copy(alpha = 0.12f) else Palette.sheetLight)
                    .selectable(selected = on, role = Role.Tab) { onSelect(page) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(page.label, style = Type.heading.copy(color = if (on) Palette.lapisDeep else Palette.inkSoft))
            }
        }
    }
    Box(
        Modifier
            .padding(start = 22.dp, end = 22.dp, top = 10.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(Palette.edge.copy(alpha = 0.35f)),
    )
}

@Composable
private fun SettingsPage(
    settings: Settings,
    onSounds: (Boolean) -> Unit,
    onAutoplay: (Boolean) -> Unit,
    onHighContrast: (Boolean) -> Unit,
    onTextScale: (Int) -> Unit,
    onGlyphColours: (GlyphColours) -> Unit,
    onReset: () -> Unit,
    file: ProgressFileOptions,
    reports: ReportOptions,
) {
    var confirming by remember { mutableStateOf(false) }
    Toggle("Sound effects", "Harp plucks for right and wrong answers", settings.sounds, onSounds)
    Toggle("Speak automatically", "Play each word’s pronunciation as it appears", settings.autoplay, onAutoplay)

    Rubric("Reading")
    Toggle("High contrast", "Darker text and signs on a plain, pale page", settings.highContrast, onHighContrast)
    Text("Text size", style = Type.heading)
    TextSizes(settings.textScale, onTextScale)
    Text("Hieroglyph colours", style = Type.heading)
    Choices(GLYPH_COLOURS, settings.glyphColours, onGlyphColours)
    Text(glyphColoursNote(settings.glyphColours) + " The codex keeps its own paints, which show what you remember.", style = Type.small)

    // Reports go out as soon as they are written; this shows only while some are still waiting.
    if (reports.unsent > 0) {
        val n = reports.unsent
        Text("$n ${if (n == 1) "report is" else "reports are"} waiting to be sent", style = Type.heading)
        PaintButton(
            if (reports.sending) "Sending…" else "Send now",
            reports.onSend, Modifier.fillMaxWidth(), enabled = !reports.sending,
        )
    }
    reports.sendResult?.let { Text(it, style = Type.body) }

    Rubric("Your progress")
    Text(
        "To carry on another device, or to keep a copy: save your progress to a file, then restore it " +
            "there from the same file. It stays where you put it; it is not sent to us.",
        style = Type.small,
    )
    PaintButton("Save to a file", file.onSave, Modifier.fillMaxWidth(), enabled = file.canSave)
    PaintButton(
        "Restore from a file", file.onRestore, Modifier.fillMaxWidth(),
        pigment = Palette.Pigment(Palette.sheetDeep, Palette.edge, Palette.sheet), textColor = Palette.lapisDeep,
    )

    Rubric("Start again")
    if (!confirming) {
        PaintButton(
            "Reset all progress", { confirming = true }, Modifier.fillMaxWidth(),
            pigment = Palette.Pigment(Palette.sheetDeep, Palette.edge, Palette.sheet), textColor = Palette.rubric,
        )
    } else {
        Text("This forgets every sign, word and amulet. It cannot be undone.", style = Type.body)
        PaintButton("Yes, forget everything", onReset, Modifier.fillMaxWidth(), pigment = Palette.unit(UnitColor.CARNELIAN))
        PaintButton("Keep my progress", { confirming = false }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun TestingPage(settings: Settings, reports: ReportOptions, tester: TesterOptions) {
    var confirmClear by remember { mutableStateOf(false) }
    Toggle(
        "Tester mode", "Tools for testing the course: open locked lessons, an answer button, and the reports kept on this device",
        settings.tester, tester.onTester,
    )
    if (!settings.tester) return
    Toggle("Open any lesson", "Start lessons that are still locked", settings.openAnyLesson, tester.onOpenAnyLesson)
    Toggle(
        "Answer button", "A “solve” chip that answers for you, to reach a later page quickly",
        settings.answerButton, tester.onAnswerButton,
    )
    tester.onPreviewReveal?.let { PaintButton("Preview the section reveal", it, Modifier.fillMaxWidth()) }
    val saved = "${reports.saved} ${if (reports.saved == 1) "report" else "reports"} on this device"
    Text(if (reports.saved > 0 && reports.unsent == 0) "$saved · all sent" else saved, style = Type.heading)
    Text("Kept in ${reports.path}", style = Type.small)
    if (reports.saved > 0) {
        PaintButton("Share reports", reports.onShare, Modifier.fillMaxWidth())
        if (!confirmClear) {
            PaintButton(
                "Clear reports", { confirmClear = true }, Modifier.fillMaxWidth(),
                pigment = Palette.Pigment(Palette.sheetDeep, Palette.edge, Palette.sheet), textColor = Palette.rubric,
            )
        } else {
            Text(
                "Delete the ${reports.saved} reports on this device? Ones already sent stay on the server.",
                style = Type.body,
            )
            PaintButton(
                "Yes, delete them", { reports.onClear(); confirmClear = false }, Modifier.fillMaxWidth(),
                pigment = Palette.unit(UnitColor.CARNELIAN),
            )
            PaintButton("Keep them", { confirmClear = false }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AboutPage(about: AboutOptions, onTesting: () -> Unit) {
    val store = about.storeUrl
    var taps by remember { mutableIntStateOf(0) }
    // Each time the page opens without an answer, ask again. A build from Google Play never asks.
    LaunchedEffect(Unit) {
        if (store == null && (about.latest is LatestRelease.NotChecked || about.latest is LatestRelease.Unreachable)) {
            about.onCheck()
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        // pr-ꜥnḫ, "House of Life": the house and the ankh.
        Box(
            // A gesture and not a button: nothing on the page, or in a screen reader, offers it.
            Modifier.pointerInput(Unit) {
                detectTapGestures { if (++taps == TAPS_FOR_TESTING) onTesting() }
            },
        ) { Glyphs("O1-S34", quadrat = 44.dp, description = "pr-ꜥnḫ") }
        Column(Modifier.padding(start = 14.dp)) {
            Text("Per Ankh", style = Type.display)
            Text("Version ${about.version}", style = Type.small)
            if (about.buildCommit.isNotEmpty()) {
                Text(
                    "Build ${about.buildCommit}" + about.buildDay.takeIf { it.isNotEmpty() }?.let { " · ${formatDay(it)}" }.orEmpty() +
                        if (about.buildCommit.endsWith("+")) " (with changes not yet committed)" else "",
                    style = Type.small,
                )
            }
        }
    }
    about.notices?.let { on ->
        Toggle(
            "Tell me when a new version is out",
            "Looks for a new release about once a day, as this page does, and sends one notification for each",
            on, about.onNotices,
        )
    }
    if (store != null) {
        Text("Google Play keeps Per Ankh up to date.", style = Type.body)
        Link("Per Ankh on Google Play") { about.onOpen(store) }
    } else {
        NewestRelease(about)
    }

    about.sponsorUrl?.let { url ->
        Rubric("Support Per Ankh")
        Text(
            "Per Ankh is free, with no ads and nothing to buy, and it keeps growing: new texts, new " +
                "lessons, better recordings. If it helps you read Egyptian, you can support its maker " +
                "on GitHub Sponsors.",
            style = Type.small,
        )
        Link("Sponsor on GitHub") { about.onOpen(url) }
    }

    Rubric("About the voice")
    Text(
        "Nobody knows exactly how Middle Egyptian sounded — the script wrote no vowels — so the app speaks " +
            "the Egyptological convention: an e between consonants (nfr is “nefer”), and the consonants " +
            "Egyptian really had. ḥ is a breathy h from deep in the throat, ꜥ (ʿayin) a throaty catch, ḫ " +
            "the kh of Scottish “loch”, q a k made far back: ptḥ is “peteḥ”, not “Ptah”.\n\n" +
            "The voice is Chaouki, a native Arabic narrator from the ElevenLabs library, speaking with the " +
            "Eleven v4 model. Each word is handed to him written in Arabic letters, because Arabic still has " +
            "letters for exactly these sounds. Short words that came out wrong on their own were said inside " +
            "a little Arabic frame — “qul: …”, “say: …” — and cut out of it. Every take was transcribed by " +
            "speech recognition, and the one in which the hard consonants were heard was kept.",
        style = Type.small,
    )
    Rubric("Credits")
    Text(
        "Hieroglyphs: Noto Sans Egyptian Hieroglyphs. Text: Noto Serif. Both © Google, under the SIL Open " +
            "Font License 1.1. Sign codes follow Gardiner’s sign list; transliteration follows Allen’s " +
            "Middle Egyptian. Royal names and several spellings were checked against Wikipedia’s hieroglyph " +
            "markup; the offering formula is simplified for learners.\n\n" +
            "The stelae, the Book of the Dead spells, the Shipwrecked Sailor, Ptahhotep’s last words and the " +
            "tale from Papyrus Westcar are read in full, written as in Ancient Egyptian Sentences (AES, by " +
            "Simon D. Schweitzer, made from the Thesaurus Linguae Aegyptiae’s database), and translated from " +
            "its translations. Word frequencies were counted in the Thesaurus Linguae Aegyptiae " +
            "(Berlin-Brandenburg Academy of Sciences and Saxon Academy of Sciences, Leipzig), Earlier Egyptian " +
            "corpus v18: its 3,631 Middle Egyptian sentences. Both are shared under CC BY-SA 4.0, and so is " +
            "the course built on them.",
        style = Type.small,
    )

    Rubric("Privacy")
    // Only the build from GitHub asks for the newest release.
    val releaseQuestion = if (store != null) "" else {
        " To see whether a newer version is out, this page asks GitHub, or our own server if GitHub " +
            "cannot be reached; the question carries only the app’s version."
    }
    Text(
        "Per Ankh works offline and collects nothing about you; your progress stays on this device, " +
            "unless you save it to a file yourself. " +
            "If you report a problem with the flag on a page, the report goes to the people who make " +
            "Per Ankh over an encrypted connection, with what was on screen. No name, account or " +
            "device ID is sent.$releaseQuestion",
        style = Type.small,
    )
    Link("Read the privacy policy") { about.onOpen(about.privacyUrl) }

    Rubric("Open source")
    Text(
        "Per Ankh is free and open source, published by LOVI Tech: its code under the MIT licence, its " +
            "course under CC BY-SA 4.0. " +
            // Someone who has it from Google Play gets new versions there, and nowhere else.
            if (store != null) "Its source is on GitHub, for anyone who wants to read it or build on it."
            else "Code, course and every release are on GitHub.",
        style = Type.small,
    )
    Link(if (store != null) "Source code on GitHub" else "Per Ankh on GitHub") { about.onOpen(about.projectUrl) }
}

/** Whether this is the newest release, and the way to it. */
@Composable
private fun NewestRelease(about: AboutOptions) {
    when (val latest = about.latest) {
        LatestRelease.NotChecked, LatestRelease.Checking -> Text("Looking for a newer version…", style = Type.small)
        LatestRelease.Unreachable -> {
            Text("Could not check for a newer version just now.", style = Type.body)
            Link("Open the newest release") { about.onOpen(about.latestUrl) }
            Link("Try again", about.onCheck)
        }
        is LatestRelease.Found -> {
            val (public, test) = latest.latest
            val onTest = latest.latest.isTest(about.version)
            val update = latest.latest.update(about.version)
            if (onTest) Text("You have a test version: it comes out before the public one.", style = Type.body)
            if (update != null) {
                Text(
                    if (update == test) "Test version ${update.version} is out" else "Version ${update.version} is out",
                    style = Type.heading,
                )
                Text(
                    "On its page, tap the .apk file to download it, then open it to install over this " +
                        "version. Your progress stays.",
                    style = Type.small,
                )
                PaintButton("Get version ${update.version}", { about.onOpen(update.url) }, Modifier.fillMaxWidth())
            } else if (onTest && test != null) {
                Text("There is no newer one yet.", style = Type.body)
            }
            if (onTest) {
                Link("The public version is ${public.version}") { about.onOpen(public.url) }
            } else if (update == null) {
                Text("This is the newest version.", style = Type.body)
                Link("What’s new in ${public.version}") { about.onOpen(public.url) }
            }
        }
    }
}

/** What a progress file holds, before it is added to this device: nothing is changed until then. */
@Composable
fun RestoreSheet(file: ProgressFile, here: Progress, onRestore: () -> Unit, onCancel: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(Palette.sheetLight)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // The buttons stay on the screen; what the file holds scrolls when it does not fit.
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Restore your progress", style = Type.title)
            val day = Instant.ofEpochMilli(file.saved).atZone(ZoneId.systemDefault()).toLocalDate()
            Text("Saved on ${formatDay(day.toString())}, in Per Ankh ${file.version}:", style = Type.small)
            Text(file.progress.inBrief(), style = Type.heading)
            if (here.hasContent()) {
                Text("On this device: ${here.inBrief()}.", style = Type.small)
                Text(
                    "The two are joined, and nothing you have learned is lost. Of a sign or word that both know, " +
                        "the later review counts.",
                    style = Type.body,
                )
            }
        }
        PaintButton(if (here.hasContent()) "Add it to this device" else "Restore it here", onRestore, Modifier.fillMaxWidth())
        PaintButton(
            "Cancel", onCancel, Modifier.fillMaxWidth(),
            pigment = Palette.Pigment(Palette.sheetDeep, Palette.edge, Palette.sheet), textColor = Palette.inkSoft,
        )
    }
}

/** Whether there is anything to save, or to join a file with. */
fun Progress.hasContent(): Boolean = memories.isNotEmpty() || lessons.isNotEmpty()

/** "113 lessons done, 1,081 signs, words and lines learned, 12 amulets". */
private fun Progress.inBrief(): String {
    fun count(n: Int, one: String, many: String) = "%,d %s".format(Locale.ENGLISH, n, if (n == 1) one else many)
    return listOf(
        count(lessons.size, "lesson done", "lessons done"),
        count(memories.size, "sign, word or line learned", "signs, words and lines learned"),
        count(awards.size, "amulet", "amulets"),
    ).joinToString(", ")
}

/** Text that opens something, in lapis like a link. */
@Composable
private fun Link(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = Type.body.copy(color = Palette.lapisDeep),
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
    )
}

/** Text sizes on offer, in percent: larger ones still fit every screen of the app. */
private val TEXT_SIZES = listOf(100 to "Normal", 115 to "Large", 130 to "Larger")

/**
 * What the chosen colours mean, and how near the tomb paints come to real painted hieroglyphs. The
 * paints are given by [com.krbavcic.pentalingo.content.paintFor], one per group of Gardiner's list.
 */
private fun glyphColoursNote(colours: GlyphColours): String = when (colours) {
    GlyphColours.BY_ROLE ->
        "By role colours what each sign does. In a word: the signs that are read, a sound written " +
            "twice, and the determinative, which is not read. In a sentence: the kind of word each sign " +
            "belongs to. It is a modern reading aid, not an Egyptian custom."
    GlyphColours.PAINT ->
        "Tomb paints gives each sign one colour by what it shows: men, gods and the body red-brown; " +
            "women, animals, buildings and things ochre; birds, sky and water blue; plants, reptiles " +
            "and fish green; crowns and sacred things gold. Egyptian painters chose colours by what a " +
            "sign showed too, but often gave one sign several colours and fine detail, and their " +
            "choices changed with place and time, so these paints are a simplification."
    GlyphColours.INK ->
        "Plain ink draws every sign in black, as scribes wrote on papyrus, where red ink was kept " +
            "for headings and words that had to stand out."
}

private val GLYPH_COLOURS = listOf(GlyphColours.BY_ROLE to "By role", GlyphColours.PAINT to "Tomb paints", GlyphColours.INK to "Plain ink")

/** One choice among a few, as a row of segments. */
@Composable
private fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((value, label) in options) {
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) Palette.lapis.copy(alpha = 0.14f) else Palette.sheet)
                    .border(1.5.dp, if (on) Palette.lapis else Palette.edge.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(value) }
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = Type.heading.copy(color = if (on) Palette.lapisDeep else Palette.ink), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun TextSizes(selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((percent, label) in TEXT_SIZES) {
            val on = percent == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) Palette.lapis.copy(alpha = 0.14f) else Palette.sheet)
                    .border(1.5.dp, if (on) Palette.lapis else Palette.edge.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(percent) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = Type.heading.copy(color = if (on) Palette.lapisDeep else Palette.ink, fontSize = Type.heading.fontSize * (percent / 100f)))
            }
        }
    }
}

@Composable
private fun Toggle(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = Type.heading)
            Text(detail, style = Type.small)
        }
        Switch(
            checked = on,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Palette.sheetLight,
                checkedTrackColor = Palette.lapis,
                uncheckedThumbColor = Palette.inkFaint,
                uncheckedTrackColor = Palette.sheetDeep,
            ),
        )
    }
}

/** "2026-11-15" as "15 Nov 2026"; anything else as it is. */
private fun formatDay(iso: String): String = try {
    java.time.LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH))
} catch (e: java.time.format.DateTimeParseException) {
    iso
}
