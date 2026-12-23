package com.krbavcic.pentalingo.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.krbavcic.pentalingo.model.Course
import com.krbavcic.pentalingo.model.PhraseItem
import com.krbavcic.pentalingo.model.SignTint
import com.krbavcic.pentalingo.script.Translit

/**
 * A phrase laid out interlinear: each word's signs, sounds and meaning stacked in a column, and
 * the word heard alone when tapped. On a phrase's card in its lesson, and opened from the library.
 *
 * @param tints for each word, what each of its signs does there (the engine's `grammarTints`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Interlinear(phrase: PhraseItem, course: Course, tints: List<List<SignTint>>, voice: Voice, modifier: Modifier = Modifier) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        phrase.tokens.forEachIndexed { i, token ->
            Column(
                Modifier
                    .widthIn(min = 64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (voice.tokenClip(token) != null) Modifier.clickable { voice.playToken(token) } else Modifier)
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Glyphs(token.mdc, quadrat = 46.dp, color = glyphPaint(course) { s -> tints.getOrNull(i)?.getOrNull(s.index) })
                Spacer(Modifier.height(4.dp))
                Text(Translit.display(token.translit), style = Type.translit.copy(fontSize = 17.sp))
                Text(token.gloss, style = Type.small, textAlign = TextAlign.Center)
            }
        }
    }
}
