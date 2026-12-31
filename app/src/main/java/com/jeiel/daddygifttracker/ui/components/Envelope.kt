package com.jeiel.daddygifttracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.domain.Kinds
import com.jeiel.daddygifttracker.domain.Tone
import com.jeiel.daddygifttracker.ui.theme.LocalInk
import com.jeiel.daddygifttracker.ui.theme.Serif

/** 목록에서 종류를 알려 주는 작은 봉투. 글자 하나로 경사인지 조사인지 보인다. */
@Composable
fun MiniEnvelope(kind: String, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    val letter = when (Kinds.of(kind).tone) {
        Tone.CELEBRATE -> "祝"
        Tone.MOURN -> "弔"
        Tone.PLAIN -> "禮"
    }
    Box(
        modifier.size(28.dp, 42.dp).clearAndSetSemantics { }
            .background(ink.envelope, RoundedCornerShape(2.dp))
            .border(1.dp, ink.envelopeLine, RoundedCornerShape(2.dp)),
        contentAlignment = Alignment.Center,
    ) { VerticalText(letter, 15.dp) }
}

/** 붓글씨를 세로로 쓴 글. 봉투 그림의 일부라 기기 글자 크기를 따라 커지지 않는다. */
@Composable
fun VerticalText(text: String, size: Dp, modifier: Modifier = Modifier, gap: Dp = 0.dp) {
    val ink = LocalInk.current
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(gap)) {
        text.forEach {
            Text(
                it.toString(),
                style = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = fontSize, lineHeight = fontSize * 1.18f, color = ink.envelopeInk),
            )
        }
    }
}

@Composable
private fun Paper(modifier: Modifier, description: String, content: @Composable () -> Unit) {
    val ink = LocalInk.current
    Box(
        modifier.aspectRatio(0.46f).clearAndSetSemantics { contentDescription = description }
            .shadow(6.dp, RoundedCornerShape(3.dp)).background(ink.envelope, RoundedCornerShape(3.dp)),
    ) { content() }
}

@Composable
fun EnvelopeFront(phrase: String, modifier: Modifier = Modifier) {
    Paper(modifier, "봉투 앞면 가운데에 세로로 $phrase") {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            VerticalText(phrase, if (phrase.length <= 2) 52.dp else 44.dp, gap = if (phrase.length <= 2) 14.dp else 6.dp)
        }
    }
}

@Composable
fun EnvelopeBack(name: String, group: String, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    Paper(modifier, "봉투 뒷면 왼쪽 아래에 세로로 이름 $name" + if (group.isBlank()) "" else ", 그 오른쪽 위에 소속 $group") {
        Box(
            Modifier.fillMaxSize().drawBehind {
                // 뒷면의 덮개와 가운데 이음새
                val flap = size.height * 0.11f
                drawLine(ink.envelopeLine, Offset(0f, flap), Offset(size.width, flap), 2f)
                drawLine(ink.envelopeLine, Offset(size.width * 0.62f, flap), Offset(size.width * 0.62f, size.height), 2f)
            },
            contentAlignment = Alignment.BottomStart,
        ) {
            Row(Modifier.padding(start = 14.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Top) {
                VerticalText(name.take(6), 21.dp)
                if (group.isNotBlank()) VerticalText(group.take(12), if (group.length > 8) 11.dp else 13.dp)
            }
        }
    }
}
