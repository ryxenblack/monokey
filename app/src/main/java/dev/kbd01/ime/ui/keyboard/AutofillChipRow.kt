package dev.kbd01.ime.ui.keyboard

import android.util.Size
import android.view.View
import android.view.inputmethod.InlineSuggestion
import android.widget.LinearLayout
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Renders system-provided InlineSuggestion views (password managers, SMS OTPs)
 * inside the Monokey top suggestion strip.
 */
@Composable
fun AutofillChipRow(
    suggestions: List<InlineSuggestion>,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val chipHeightPx = with(density) { 30.dp.roundToPx() }

    Row(
        modifier = modifier
            .height(34.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        suggestions.forEach { suggestion ->
            AndroidView(
                factory = { ctx ->
                    LinearLayout(ctx).apply {
                        val size = Size(LinearLayout.LayoutParams.WRAP_CONTENT, chipHeightPx)
                        runCatching {
                            suggestion.inflate(ctx, size, ctx.mainExecutor) { view: View? ->
                                removeAllViews()
                                if (view != null) addView(view)
                            }
                        }
                    }
                },
                update = { container ->
                    if (container.childCount == 0) {
                        val size = Size(LinearLayout.LayoutParams.WRAP_CONTENT, chipHeightPx)
                        runCatching {
                            suggestion.inflate(container.context, size, container.context.mainExecutor) { view: View? ->
                                container.removeAllViews()
                                if (view != null) container.addView(view)
                            }
                        }
                    }
                },
            )
        }
    }
}
