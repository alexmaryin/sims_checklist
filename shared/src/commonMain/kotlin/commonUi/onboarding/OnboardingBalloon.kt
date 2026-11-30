package commonUi.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.svenjacobs.reveal.RevealOverlayScope
import com.svenjacobs.reveal.shapes.balloon.Balloon

private const val BALLOON_MAX_WIDTH_DP = 280

/**
 * Shared hint balloon: optional title, text, step indicator, and skip/advance controls.
 *
 * Must be called from [RevealOverlayScope] so the balloon can be aligned next to the highlighted
 * target.
 */
@Composable
internal fun RevealOverlayScope.OnboardingBalloon(
    hint: OnboardingHint,
    step: Int,
    total: Int,
    isLast: Boolean,
    onAdvance: () -> Unit,
    onSkip: () -> Unit,
) {
    val placement = hint.placement
    val balloonModifier = when (val horizontal = placement.horizontalArrangement()) {
        null -> Modifier.align(placement.verticalArrangement()!!)
        else -> Modifier.align(horizontal)
    }.padding(8.dp)
    // Match the aircraft cards so the balloon belongs to the same surface hierarchy, and set the
    // content color explicitly because overlay content is composed outside a Material surface.
    val containerColors = CardDefaults.cardColors()
    Balloon(
        arrow = placement.arrow(),
        backgroundColor = containerColors.containerColor,
        modifier = balloonModifier,
    ) {
        CompositionLocalProvider(LocalContentColor provides containerColors.contentColor) {
            Column(
                modifier = Modifier
                    .widthIn(max = BALLOON_MAX_WIDTH_DP.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                hint.title?.let {
                    Text(text = it, style = MaterialTheme.typography.titleMedium)
                }
                Text(text = hint.text, style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$step / $total",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = onSkip) {
                        Text("Skip")
                    }
                    TextButton(onClick = onAdvance) {
                        Text(if (isLast) "Done" else "Next")
                    }
                }
            }
        }
    }
}
