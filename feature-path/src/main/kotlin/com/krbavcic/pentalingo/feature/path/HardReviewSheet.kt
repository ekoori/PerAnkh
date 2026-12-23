package com.krbavcic.pentalingo.feature.path

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.krbavcic.pentalingo.core.ui.Palette
import com.krbavcic.pentalingo.core.ui.Type
import com.krbavcic.pentalingo.engine.Knowledge
import com.krbavcic.pentalingo.engine.ReviewMode
import com.krbavcic.pentalingo.model.PhraseItem

/** The two hard reviews, with what each asks and what it leaves out. */
@Composable
fun HardReviewSheet(knowledge: Knowledge, onStart: (ReviewMode) -> Unit, modifier: Modifier = Modifier) {
    val learned = remember(knowledge) { knowledge.reviewable(ReviewMode.ENGLISH) }
    val sentences = learned.count { it is PhraseItem }
    val words = learned.size - sentences
    fun count(n: Int, thing: String) = "$n $thing${if (n == 1) "" else "s"}"
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(Palette.sheetLight)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Hard review", style = Type.display)
        Text(
            "Twelve questions from everything you have learned, what you remember least first. " +
                "Half show you hieroglyphs and half ask for them, with less to go on.",
            style = Type.bodySoft,
        )
        Option(
            "Hieroglyphs and English",
            count(words, "word") + (if (sentences > 0) " and ${count(sentences, "sentence")}" else "") +
                ". No transliteration, and no sound until you have answered.",
        ) { onStart(ReviewMode.ENGLISH) }
        Option(
            "Hieroglyphs and transliteration",
            "${count(words, "word")}. No English until you have answered.",
        ) { onStart(ReviewMode.TRANSLITERATION) }
    }
}

@Composable
private fun Option(title: String, about: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Palette.lapis.copy(alpha = 0.1f))
            .border(2.dp, Palette.lapis, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = Type.heading.copy(color = Palette.lapisDeep))
        Text(about, style = Type.bodySoft)
    }
}
