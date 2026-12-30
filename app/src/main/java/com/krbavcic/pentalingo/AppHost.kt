package com.krbavcic.pentalingo

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.Manifest
import com.krbavcic.pentalingo.core.ui.Contrast
import com.krbavcic.pentalingo.core.ui.LocalGlyphColours
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.krbavcic.pentalingo.content.MIDDLE_EGYPTIAN
import com.krbavcic.pentalingo.core.ui.Glyphs
import com.krbavcic.pentalingo.core.ui.LocalReporter
import com.krbavcic.pentalingo.core.ui.PageWidth
import com.krbavcic.pentalingo.core.ui.Palette
import com.krbavcic.pentalingo.core.ui.Reporter
import com.krbavcic.pentalingo.core.ui.Scrim
import com.krbavcic.pentalingo.core.ui.Type
import com.krbavcic.pentalingo.core.ui.page
import com.krbavcic.pentalingo.core.ui.papyrus
import com.krbavcic.pentalingo.core.ui.rememberVoice
import com.krbavcic.pentalingo.data.ProgressStore
import com.krbavcic.pentalingo.data.ReleaseCheck
import com.krbavcic.pentalingo.data.Report
import com.krbavcic.pentalingo.data.ReportStore
import com.krbavcic.pentalingo.data.ReportUploader
import com.krbavcic.pentalingo.data.Settings
import com.krbavcic.pentalingo.engine.Knowledge
import com.krbavcic.pentalingo.engine.Recording
import com.krbavcic.pentalingo.engine.ReviewMode
import com.krbavcic.pentalingo.engine.Session
import com.krbavcic.pentalingo.engine.SessionResult
import com.krbavcic.pentalingo.feature.codex.AwardDetail
import com.krbavcic.pentalingo.feature.codex.CodexScreen
import com.krbavcic.pentalingo.feature.codex.ConceptDetail
import com.krbavcic.pentalingo.feature.codex.PhraseDetail
import com.krbavcic.pentalingo.model.ConceptItem
import com.krbavcic.pentalingo.feature.codex.LibraryScreen
import com.krbavcic.pentalingo.feature.codex.ReaderScreen
import com.krbavcic.pentalingo.feature.codex.SignDetail
import com.krbavcic.pentalingo.feature.codex.TreasuryScreen
import com.krbavcic.pentalingo.feature.codex.WordDetail
import com.krbavcic.pentalingo.feature.lesson.LessonScreen
import com.krbavcic.pentalingo.feature.lesson.Summary
import com.krbavcic.pentalingo.feature.lesson.SummaryScreen
import com.krbavcic.pentalingo.feature.path.HardReviewSheet
import com.krbavcic.pentalingo.feature.path.LessonSheet
import com.krbavcic.pentalingo.feature.path.PathScreen
import com.krbavcic.pentalingo.feature.path.RevealScreen
import com.krbavcic.pentalingo.model.Award
import com.krbavcic.pentalingo.model.CourseSection
import com.krbavcic.pentalingo.model.Lesson
import com.krbavcic.pentalingo.model.PhraseItem
import com.krbavcic.pentalingo.model.Progress
import com.krbavcic.pentalingo.model.ProgressFile
import com.krbavcic.pentalingo.model.ReadingText
import com.krbavcic.pentalingo.model.SignItem
import com.krbavcic.pentalingo.model.WordItem
import com.krbavcic.pentalingo.model.mergedWith
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Tab(val label: String, val sign: String) {
    PATH("Path", "D54"),
    CODEX("Codex", "Y3"),
    LIBRARY("Library", "Y1"),
    TREASURY("Treasury", "S34"),
}

private sealed interface Screen {
    data object Home : Screen
    data class Playing(val session: Session, val lesson: Lesson?) : Screen
    data class Done(val summary: Summary) : Screen
    data class Reading(val text: ReadingText) : Screen
    /** Tester mode: a section's reveal played on request, changing nothing. */
    data class RevealPreview(val section: CourseSection) : Screen
}

private sealed interface Overlay {
    data class Preview(val lesson: Lesson) : Overlay
    data class SignInfo(val sign: SignItem) : Overlay
    data class WordInfo(val word: WordItem) : Overlay
    data class ConceptInfo(val concept: ConceptItem) : Overlay
    /** The one sheet that opens over the reader rather than over the tabs. */
    data class PhraseInfo(val phrase: PhraseItem) : Overlay
    data object HardReview : Overlay
    data class AwardInfo(val award: Award) : Overlay
    data object SettingsSheet : Overlay
    /** A progress file the learner opened, shown before it is added. */
    data class Restore(val file: ProgressFile) : Overlay
    data class Message(val text: String) : Overlay
}

/**
 * The whole app: four tabs over the papyrus, and full-screen lessons on top.
 *
 * Navigation is a few pieces of state rather than a navigation library: four tabs with the history
 * of those visited, which the back button walks back through; one lesson flow; a reader. Each
 * tab's own state is held while it is away, so it is found again where it was left.
 */
/**
 * The reading options, around the whole app: high contrast repaints every colour drawn from
 * [Palette], and the text size scales every text (the phone's own font size still applies).
 */
@Composable
fun AppHost() {
    val context = LocalContext.current
    val store = remember(context) { ProgressStore(context) }
    val settings by store.settings.collectAsState(initial = Settings())
    LaunchedEffect(settings.highContrast) { Contrast.high = settings.highContrast }
    val base = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(base.density, base.fontScale * settings.textScale / 100f),
        LocalGlyphColours provides settings.glyphColours,
    ) {
        AppScreens()
    }
}

@Composable
private fun AppScreens() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { ProgressStore(context) }
    val reports = remember(context) { ReportStore(context) }
    val loaded by store.progress.collectAsState(initial = null)
    // Waited for, like progress: the path opens where the learner left it, which is a setting.
    val savedSettings by store.settings.collectAsState(initial = null)
    val course = MIDDLE_EGYPTIAN
    val voice = rememberVoice()

    // The tabs visited, oldest first, always starting at the path: the back button walks back
    // through them before it leaves the app. Going back to the path starts again from there.
    // Kept as names in one string, which survives the app being stopped in the background.
    var history by rememberSaveable { mutableStateOf(Tab.PATH.name) }
    val visited = history.split(',').map(Tab::valueOf)
    val tab = visited.last()
    fun selectTab(next: Tab) {
        if (next == tab) return
        history = (if (next == Tab.PATH) listOf(Tab.PATH) else visited.filter { it != next } + next).joinToString(",") { it.name }
    }
    // Each tab's own state (its scroll, the codex's shelf and search), held while the tab is away:
    // on another tab, in a lesson, in the reader. Coming back finds everything where it was.
    val holder = rememberSaveableStateHolder()
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }

    // Recall decays with the clock, so "now" advances while the app is open.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }

    val progress = loaded ?: run {
        Box(Modifier.fillMaxSize().papyrus())
        return
    }
    val settings = savedSettings ?: run {
        Box(Modifier.fillMaxSize().papyrus())
        return
    }
    val knowledge = remember(progress, now) { Knowledge(course, progress, now) }

    // Sections after the first stay sealed until everything before them is done; their contents
    // are held back everywhere. Testers who may open any lesson see everything.
    val revealAll = settings.tester && settings.openAnyLesson
    val hidden = remember(progress, revealAll) { if (revealAll) emptySet() else course.sealedIds(progress) }
    // A section whose seal has broken opens with its own moment, once: whether it was just earned
    // or arrived in an update after everything before it was done.
    var revealedNow by remember { mutableStateOf(emptySet<String>()) }
    val toReveal = course.sections.drop(1).firstOrNull {
        it.id !in progress.revealed && it.id !in revealedNow && !course.isSealed(it, progress)
    }

    // Anyone can report a problem with the flag on a page. The report is kept on the phone and sent
    // at once; if the server cannot be reached it waits, and goes out the next time the app starts
    // or another report is sent.
    // The release version, its code and the commit it was built from: a test build between releases
    // carries the last release's version, and its reports must still say which build they came from.
    val build = "${BuildConfig.VERSION_NAME} (" + listOfNotNull(
        BuildConfig.VERSION_CODE.toString(),
        BuildConfig.BUILD_COMMIT.ifEmpty { null },
        "debug".takeIf { BuildConfig.DEBUG },
    ).joinToString(", ") + ")"
    val uploader = remember { ReportUploader(BuildConfig.REPORTS_URL, BuildConfig.REPORTS_APP, build) }
    var reportCount by remember { mutableIntStateOf(0) }
    var unsentCount by remember { mutableIntStateOf(0) }
    var sending by remember { mutableStateOf(false) }
    var sendResult by remember { mutableStateOf<String?>(null) }

    /**
     * Sends every report the server does not have yet, including any saved while sending. Returns
     * the last outcome, or null if another send was already running (it will pick these up).
     */
    suspend fun sendPending(): ReportUploader.Outcome? {
        if (sending) return null
        sending = true
        var last: ReportUploader.Outcome? = null
        try {
            while (true) {
                val pending = reports.unsent()
                if (pending.isEmpty()) break
                val outcome = uploader.upload(pending)
                last = outcome
                if (outcome is ReportUploader.Outcome.Sent) reports.markSent(outcome.stored)
                // Stop on failure, or when nothing more was taken (reports the server rejects).
                if (outcome !is ReportUploader.Outcome.Sent || outcome.stored.isEmpty()) break
            }
        } finally {
            unsentCount = reports.unsent().size
            reportCount = reports.all().size
            sending = false
        }
        return last
    }

    val reporter = remember {
        Reporter { category, note, ctx ->
            scope.launch {
                reports.add(Report(System.currentTimeMillis(), category, note, build, ctx, UUID.randomUUID().toString()))
                val message = when (sendPending()) {
                    is ReportUploader.Outcome.Sent -> "Report sent. Thank you!"
                    is ReportUploader.Outcome.Failed -> "Report saved. It will be sent once the app can reach the internet."
                    null -> "Report saved. It will be sent in a moment."
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }
    // Reports that could not go out last time.
    LaunchedEffect(Unit) { sendPending() }
    // Progress an earlier version could not read, if this one can.
    LaunchedEffect(Unit) { store.recover() }

    // Settings → Your progress: the learner picks where the file goes, and which file to read, in
    // Android's own file picker, so the app needs no permission and sees no other file.
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PROGRESS_TYPE)) { uri ->
        if (uri != null) scope.launch {
            val file = ProgressFile.of(store.progress.first(), BuildConfig.VERSION_NAME, System.currentTimeMillis())
            overlay = Overlay.Message(
                if (writeProgress(context, uri, file)) {
                    "Your progress is saved. To carry on another device, open Per Ankh there, then Settings, " +
                        "and choose “Restore from a file”."
                } else {
                    "Your progress could not be saved there. Please try another folder."
                },
            )
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            overlay = when (val read = readProgress(context, uri)) {
                is ProgressFile.Read.Found -> Overlay.Restore(read.file)
                ProgressFile.Read.TooNew -> Overlay.Message(
                    "This file was saved by a newer version of Per Ankh. Update Per Ankh on this device, then try again.",
                )
                ProgressFile.Read.NotProgress -> Overlay.Message(
                    "This is not a Per Ankh progress file, or it is damaged. Its name starts with “per-ankh-progress”.",
                )
                null -> Overlay.Message("The file could not be opened.")
            }
        }
    }
    fun launchPicker(launch: () -> Unit) = try {
        launch()
    } catch (e: ActivityNotFoundException) {
        overlay = Overlay.Message("This device has no app for choosing files.")
    }

    // Settings → About looks up the newest release: on GitHub, or on the Per Ankh server when
    // GitHub cannot be reached. Once found, it is kept until the app closes.
    val releaseCheck = remember {
        ReleaseCheck(
            listOf(BuildConfig.LATEST_RELEASE_API, BuildConfig.LATEST_RELEASE_MIRROR),
            testSource = BuildConfig.ALL_RELEASES_API,
            pages = "${BuildConfig.PROJECT_URL}/releases",
            // The app's name and version, and nothing else (PRIVACY.md).
            userAgent = "PerAnkh/${BuildConfig.VERSION_NAME}",
        )
    }
    var latestRelease by remember { mutableStateOf<LatestRelease>(LatestRelease.NotChecked) }

    // "Tell me when a new version is out" (GitHub build): Android 13 and later ask first; a refusal
    // leaves it off. The daily look follows the setting, and is scheduled once, not on every start.
    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scope.launch { store.setUpdateNotices(granted) }
        if (!granted) overlay = Overlay.Message("Notifications for Per Ankh are turned off in Android's settings, so it cannot tell you about new versions.")
    }
    // The setting is followed at every start, so if Android will not schedule the look, the setting
    // goes off and the learner is told: a setting that cannot be followed must never keep the app
    // from opening (as it did in 0.6.0).
    LaunchedEffect(settings.updateNotices) {
        if (!UpdateNotices.set(context, settings.updateNotices)) {
            overlay = Overlay.Message(
                "Android would not let Per Ankh look for new versions once a day, so “Tell me when a " +
                    "new version is out” is off. The About page in Settings still shows the newest version.",
            )
            try {
                store.setUpdateNotices(false)
            } catch (e: IOException) {
                // Not saved: the next start finds it on, and turns it off again.
            }
        }
    }

    fun openPage(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            overlay = Overlay.Message("No app on this device can open web pages. The page is $url")
        }
    }

    LaunchedEffect(overlay is Overlay.SettingsSheet) {
        if (overlay is Overlay.SettingsSheet) {
            reportCount = reports.all().size
            unsentCount = reports.unsent().size
        } else {
            sendResult = null
        }
    }

    fun record(result: SessionResult, lesson: Lesson?, mode: ReviewMode, show: Boolean) {
        scope.launch {
            var awards = emptyList<Award>()
            var after: Progress? = null
            store.update { current ->
                val rec = Recording.apply(course, current, result)
                awards = rec.newAwards
                after = rec.progress
                rec.progress
            }
            now = System.currentTimeMillis()
            if (!show) {
                screen = Screen.Home
                return@launch
            }
            val introduced = result.introduced.toSet()
            val finished = lesson != null && after?.isCompleted(lesson.id) == true
            val remaining = lesson?.teach?.count { after?.isIntroduced(it) != true } ?: 0
            screen = Screen.Done(
                Summary(
                    heading = when {
                        mode != ReviewMode.MIXED -> "Hard review done"
                        lesson == null -> "Review done"
                        finished -> "Lesson complete"
                        else -> "Part done"
                    },
                    subtitle = when {
                        lesson == null -> null
                        finished -> lesson.title
                        else -> "${lesson.title} · $remaining more to learn next time"
                    },
                    keySign = lesson?.keySign ?: "H6",
                    result = result,
                    learned = result.introduced.mapNotNull { course[it] },
                    refreshed = result.attempts.map { it.itemId }.filter { it !in introduced }.toSet().size,
                    awards = awards,
                    text = result.textRead?.let(course::text),
                ),
            )
        }
    }

    fun startLesson(lesson: Lesson) {
        overlay = null
        val stamp = System.currentTimeMillis()
        screen = Screen.Playing(Session.forLesson(course, progress, lesson, stamp), lesson)
    }

    fun startReview(mode: ReviewMode = ReviewMode.MIXED) {
        overlay = null
        val stamp = System.currentTimeMillis()
        val session = if (mode == ReviewMode.MIXED) Session.forReview(course, progress, stamp)
        else Session.forHardReview(course, progress, mode, stamp)
        if (session == null) {
            overlay = Overlay.Message("Learn a few signs first — then there will be something to review.")
        } else {
            screen = Screen.Playing(session, null)
        }
    }

    CompositionLocalProvider(LocalReporter provides reporter) {
        when (val s = screen) {
            is Screen.Playing -> {
                LessonScreen(
                    session = s.session,
                    soundEffects = settings.sounds,
                    autoplay = settings.autoplay,
                    onLeave = { result -> record(result, s.lesson, s.session.mode, show = false) },
                    onFinish = { result -> record(result, s.lesson, s.session.mode, show = true) },
                    debugSolve = settings.tester && settings.answerButton,
                )
                return@CompositionLocalProvider
            }
            is Screen.Done -> {
                BackHandler { screen = Screen.Home }
                SummaryScreen(s.summary, course, settings.sounds) { screen = Screen.Home }
                return@CompositionLocalProvider
            }
            is Screen.Reading -> {
                BackHandler { screen = Screen.Home }
                Box(Modifier.fillMaxSize().papyrus()) {
                    // Each text keeps its place too, for when it is opened again.
                    holder.SaveableStateProvider("reader:${s.text.id}") {
                        ReaderScreen(
                            knowledge, s.text, voice,
                            onBack = { screen = Screen.Home },
                            onPhrase = { overlay = Overlay.PhraseInfo(it) },
                        )
                    }
                    val card = overlay as? Overlay.PhraseInfo
                    BottomSheet(open = card != null, onClose = { overlay = null }) {
                        card?.let { PhraseDetail(knowledge, it.phrase, voice) }
                    }
                }
                return@CompositionLocalProvider
            }
            is Screen.RevealPreview -> {
                BackHandler { screen = Screen.Home }
                RevealScreen(course, s.section, settings.sounds) { screen = Screen.Home }
                return@CompositionLocalProvider
            }
            Screen.Home -> if (toReveal != null) {
                fun revealed() {
                    revealedNow = revealedNow + toReveal.id
                    scope.launch { store.update { it.copy(revealed = it.revealed + toReveal.id) } }
                    history = Tab.PATH.name
                }
                // Back ends the moment early, as its own button does, rather than leaving the app.
                BackHandler { revealed() }
                RevealScreen(course, toReveal, settings.sounds) { revealed() }
                return@CompositionLocalProvider
            }
        }

        Box(Modifier.fillMaxSize().papyrus()) {
            // Back steps back through the tabs. A sheet, the codex's panel or a lesson, all opened
            // after this, take the button first.
            BackHandler(enabled = visited.size > 1) {
                history = visited.dropLast(1).joinToString(",") { it.name }
            }
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    holder.SaveableStateProvider(tab.name) {
                        when (tab) {
                            Tab.PATH -> PathScreen(
                                course, progress, now,
                                onOpenLesson = {
                                    overlay = Overlay.Preview(it)
                                    scope.launch { store.setPathLesson(it.id) }
                                },
                                onReview = { startReview() },
                                onHardReview = { overlay = Overlay.HardReview },
                                onSettings = { overlay = Overlay.SettingsSheet },
                                revealAll = revealAll,
                                focusLesson = settings.pathLesson,
                            )
                            Tab.CODEX -> CodexScreen(
                                knowledge,
                                onSign = { overlay = Overlay.SignInfo(it) },
                                onWord = { overlay = Overlay.WordInfo(it) },
                                onConcept = { overlay = Overlay.ConceptInfo(it) },
                                hidden = hidden,
                                openUnmet = settings.tester,
                            )
                            Tab.LIBRARY -> LibraryScreen(knowledge, onOpen = { screen = Screen.Reading(it) }, hidden = hidden)
                            Tab.TREASURY -> TreasuryScreen(knowledge, onAward = { overlay = Overlay.AwardInfo(it) }, hidden = hidden)
                        }
                    }
                }
                TabBar(tab, ::selectTab)
            }

            val current = overlay
            BottomSheet(open = current != null, onClose = { overlay = null }) {
                when (current) {
                    is Overlay.Preview -> LessonSheet(
                        course, progress, current.lesson,
                        onStart = { startLesson(current.lesson) },
                        allowLocked = settings.tester && settings.openAnyLesson,
                    )
                    is Overlay.SignInfo -> SignDetail(knowledge, current.sign, voice)
                    is Overlay.WordInfo -> WordDetail(knowledge, current.word, voice)
                    is Overlay.ConceptInfo -> ConceptDetail(knowledge, current.concept, voice)
                    is Overlay.PhraseInfo -> PhraseDetail(knowledge, current.phrase, voice)
                    is Overlay.HardReview -> HardReviewSheet(knowledge, onStart = ::startReview)
                    is Overlay.AwardInfo -> AwardDetail(knowledge, current.award)
                    is Overlay.SettingsSheet -> SettingsSheet(
                        settings,
                        onSounds = { scope.launch { store.setSounds(it) } },
                        onAutoplay = { scope.launch { store.setAutoplay(it) } },
                        onHighContrast = { scope.launch { store.setHighContrast(it) } },
                        onTextScale = { scope.launch { store.setTextScale(it) } },
                        onGlyphColours = { scope.launch { store.setGlyphColours(it) } },
                        onReset = {
                            scope.launch { store.reset() }
                            overlay = null
                        },
                        file = ProgressFileOptions(
                            canSave = progress.hasContent(),
                            onSave = { launchPicker { saveFile.launch("per-ankh-progress-${LocalDate.now()}.json") } },
                            // Any type: file managers disagree on what a .json file is.
                            onRestore = { launchPicker { openFile.launch(arrayOf("*/*")) } },
                        ),
                        reports = ReportOptions(
                            saved = reportCount,
                            unsent = unsentCount,
                            sending = sending,
                            sendResult = sendResult,
                            path = reports.path,
                            onSend = {
                                scope.launch {
                                    sendResult = when (val outcome = sendPending()) {
                                        is ReportUploader.Outcome.Sent -> {
                                            val n = outcome.stored.size
                                            "Sent $n ${if (n == 1) "report" else "reports"}. Thank you." +
                                                if (outcome.rejected > 0) " ${outcome.rejected} could not be accepted." else ""
                                        }
                                        is ReportUploader.Outcome.Failed -> outcome.reason
                                        null -> null
                                    }
                                }
                            },
                            onShare = {
                                scope.launch {
                                    val text = reports.export()
                                    if (text.isBlank()) return@launch
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Per Ankh tester reports")
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share reports"))
                                }
                            },
                            onClear = {
                                scope.launch {
                                    reports.clear()
                                    reportCount = 0
                                    unsentCount = 0
                                }
                            },
                        ),
                        tester = TesterOptions(
                            onTester = { scope.launch { store.setTester(it) } },
                            onOpenAnyLesson = { scope.launch { store.setOpenAnyLesson(it) } },
                            onAnswerButton = { scope.launch { store.setAnswerButton(it) } },
                            onPreviewReveal = course.sections.getOrNull(1)?.let { section ->
                                {
                                    overlay = null
                                    screen = Screen.RevealPreview(section)
                                }
                            },
                        ),
                        about = AboutOptions(
                            version = BuildConfig.VERSION_NAME,
                            buildCommit = BuildConfig.BUILD_COMMIT.takeIf { settings.tester }.orEmpty(),
                            buildDay = BuildConfig.BUILD_DAY,
                            notices = settings.updateNotices.takeIf { UpdateNotices.AVAILABLE },
                            onNotices = { on ->
                                if (on && Build.VERSION.SDK_INT >= 33 && !UpdateNotices.allowed(context)) {
                                    askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    scope.launch { store.setUpdateNotices(on) }
                                }
                            },
                            latest = latestRelease,
                            onCheck = {
                                if (latestRelease !is LatestRelease.Checking) {
                                    latestRelease = LatestRelease.Checking
                                    scope.launch {
                                        latestRelease = releaseCheck.latest(BuildConfig.VERSION_NAME)?.let(LatestRelease::Found)
                                            ?: LatestRelease.Unreachable
                                    }
                                }
                            },
                            onOpen = ::openPage,
                            latestUrl = "${BuildConfig.PROJECT_URL}/releases/latest",
                            projectUrl = BuildConfig.PROJECT_URL,
                            privacyUrl = BuildConfig.PRIVACY_URL,
                            storeUrl = BuildConfig.STORE_URL,
                            sponsorUrl = BuildConfig.SPONSOR_URL,
                        ),
                    )
                    is Overlay.Restore -> RestoreSheet(
                        current.file, progress,
                        onRestore = {
                            scope.launch {
                                store.update { it.mergedWith(current.file.progress) }
                                now = System.currentTimeMillis()
                                overlay = Overlay.Message("Your progress is restored.")
                            }
                        },
                        onCancel = { overlay = null },
                    )
                    is Overlay.Message -> MessageSheet(current.text)
                    null -> Unit
                }
            }
        }
    }
}

private const val PROGRESS_TYPE = "application/json"

/** Writes [file] where the learner chose; false if it could not be written there. */
private suspend fun writeProgress(context: Context, uri: Uri, file: ProgressFile): Boolean = withContext(Dispatchers.IO) {
    try {
        // "wt": when an older file is written over, nothing of it is left behind.
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(file.encode().toByteArray()) } != null
    } catch (e: IOException) {
        false
    } catch (e: SecurityException) {
        false
    }
}

/** Reads the file the learner chose; null if it cannot be opened. */
private suspend fun readProgress(context: Context, uri: Uri): ProgressFile.Read? = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            // Someone may pick a film by mistake: that is given up on well before it fills the memory.
            input.readAtMost(ProgressFile.MAX_BYTES)?.let { ProgressFile.read(it.decodeToString()) } ?: ProgressFile.Read.NotProgress
        }
    } catch (e: IOException) {
        null
    } catch (e: SecurityException) {
        null
    }
}

/** Everything in the stream, or null if that is more than [limit] bytes. */
private fun InputStream.readAtMost(limit: Int): ByteArray? {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    var n = read(buffer)
    while (n >= 0) {
        bytes.write(buffer, 0, n)
        if (bytes.size() > limit) return null
        n = read(buffer)
    }
    return bytes.toByteArray()
}

/**
 * A sheet over the page: the page dims behind it, and back or a tap beside it closes it. On a
 * tablet it is as wide as the page, not the whole screen.
 */
@Composable
private fun BoxScope.BottomSheet(open: Boolean, onClose: () -> Unit, content: @Composable () -> Unit) {
    if (open) {
        BackHandler(onBack = onClose)
        Scrim(onClose)
    }
    AnimatedVisibility(
        visible = open,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = PageWidth),
    ) { content() }
}

@Composable
private fun TabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    // The bar runs the width of the screen; on a tablet its tabs keep to the page's column.
    Box(
        Modifier
            .fillMaxWidth()
            .background(Palette.sheetLight)
            .border(1.dp, Palette.edge.copy(alpha = 0.5f))
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(
            Modifier.page().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            for (tab in Tab.entries) {
                val on = tab == selected
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (on) Palette.lapis.copy(alpha = 0.12f) else Palette.sheetLight)
                        .clickable(role = Role.Tab) { onSelect(tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // A fixed slot: lone signs are scaled as specimens, so their boxes differ in height.
                    Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
                        Glyphs(tab.sign, quadrat = 30.dp, color = { if (on) Palette.lapis else Palette.inkFaint })
                    }
                    Text(tab.label, style = Type.small.copy(color = if (on) Palette.lapisDeep else Palette.inkSoft))
                }
            }
        }
    }
}

@Composable
private fun MessageSheet(text: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(Palette.sheetLight)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Text(text, style = Type.body)
    }
}
