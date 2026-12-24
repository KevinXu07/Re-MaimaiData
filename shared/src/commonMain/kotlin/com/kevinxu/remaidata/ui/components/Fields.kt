package com.kevinxu.remaidata.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Text

/** Numeric input set in the numeral face on a rule, so what you type already looks like the result. */
@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 34.sp,
    decimal: Boolean = false,
) {
    val p = Mai.palette
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val rule by animateColorAsState(if (focused) p.ink else p.fill, label = "fieldRule")
    Column(modifier) {
        Text(label, fontSize = 14.sp, color = p.sub)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = Mai.numerals(size),
            cursorBrush = SolidColor(p.ink),
            keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
            interactionSource = interaction,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { input ->
                Box(Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Num(placeholder, size, color = p.faint)
                    input()
                }
            },
        )
        Box(Modifier.fillMaxWidth().height(2.dp).background(rule))
    }
}

/** Compact numeric cell for input grids. */
@Composable
fun NumberCell(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    val p = Mai.palette
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = Mai.numerals(18.sp).copy(textAlign = TextAlign.Center),
        cursorBrush = SolidColor(p.ink),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.semantics { contentDescription = label },
        decorationBox = { input ->
            Box(
                Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(6.dp)).background(p.fill).padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (value.isEmpty()) Num("0", 18.sp, color = p.faint)
                input()
            }
        },
    )
}

/** Plain text input on a filled row. */
@Composable
fun TextInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    interactionSource: MutableInteractionSource? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val p = Mai.palette
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = p.ink, fontSize = 16.sp),
        cursorBrush = SolidColor(p.ink),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        modifier = modifier,
        decorationBox = { input ->
            Row(
                Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(8.dp)).background(p.fill).padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, fontSize = 16.sp, color = p.sub, maxLines = 1)
                    input()
                }
                trailing?.invoke()
            }
        },
    )
}
