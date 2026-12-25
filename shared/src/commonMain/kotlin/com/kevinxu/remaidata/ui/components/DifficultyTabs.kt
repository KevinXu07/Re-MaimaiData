package com.kevinxu.remaidata.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.ui.theme.Mai

/** [level] is shown when the tabs belong to one song; without it the tabs only name the difficulty. */
@Immutable
data class DifficultyTab(val difficulty: Difficulty, val level: String? = null)

/**
 * Index tabs for difficulties. Each one is a colored edge; the selected tab stands up into a full block and
 * makes room for its name.
 */
@Composable
fun DifficultyTabs(tabs: List<DifficultyTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = PageMargin).height(44.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEachIndexed { index, tab ->
            val isSelected = index == selected
            Tab(
                tab,
                isSelected,
                Modifier.selectable(
                    selected = isSelected,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Tab,
                    onClick = { onSelect(index) },
                ),
                expands = tabs.size > 1,
            )
        }
    }
}

/** Like [DifficultyTabs], but any number of them can stand up. They stay the same width, so names are short. */
@Composable
fun DifficultyToggles(selected: Set<Difficulty>, onToggle: (Difficulty) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Difficulty.standard.forEach { difficulty ->
            val isSelected = difficulty in selected
            Tab(
                DifficultyTab(difficulty),
                isSelected,
                Modifier.toggleable(
                    value = isSelected,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Checkbox,
                    onValueChange = { onToggle(difficulty) },
                ),
                expands = false,
                name = difficulty.short,
            )
        }
    }
}

@Composable
private fun RowScope.Tab(
    tab: DifficultyTab,
    selected: Boolean,
    control: Modifier,
    expands: Boolean,
    name: String = tab.difficulty.label,
) {
    val tone = Mai.tone(tab.difficulty)
    val rise by animateFloatAsState(
        if (selected) 1f else 0f,
        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "tabRise",
    )
    Box(
        Modifier
            .weight(1f + if (expands) (rise * 1.7f).coerceAtLeast(0f) else 0f)
            .fillMaxHeight()
            .drawBehind {
                val height = lerp(4.dp, size.height.toDp(), rise.coerceIn(0f, 1f)).toPx()
                drawRoundRect(
                    tone.block,
                    topLeft = Offset(0f, size.height - height),
                    size = Size(size.width, height),
                    cornerRadius = CornerRadius(lerp(2.dp, 6.dp, rise.coerceIn(0f, 1f)).toPx()),
                )
            }
            .then(control)
            .clearAndSetSemantics { contentDescription = listOfNotNull(tab.difficulty.label, tab.level).joinToString(" ") },
        contentAlignment = Alignment.Center,
    ) {
        Num(
            tab.level ?: tab.difficulty.short,
            if (tab.level != null) 18.sp else 14.sp,
            Modifier.graphicsLayer { alpha = (1f - rise * 2f).coerceIn(0f, 1f) },
            color = tone.text,
        )
        Row(
            Modifier.wrapContentWidth(unbounded = true).graphicsLayer { alpha = (rise * 2f - 1f).coerceIn(0f, 1f) },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (tab.level != null) Num(tab.level, 22.sp, color = tone.onBlock)
            Num(name, if (tab.level != null) 13.sp else 16.sp, color = tone.onBlock)
        }
    }
}
