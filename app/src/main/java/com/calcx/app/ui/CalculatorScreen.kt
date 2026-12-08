package com.calcx.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.calcx.app.calc.CalcMode
import com.calcx.app.calc.CalcUiState
import com.calcx.app.calc.CalculatorEngine
import com.calcx.app.calc.CalculatorViewModel

@Composable
fun CalculatorScreen(
    modifier: Modifier = Modifier,
    viewModel: CalculatorViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        ModeToggle(state.mode, viewModel::switchMode)
        Spacer(Modifier.height(8.dp))
        DisplaySection(state)
        Spacer(Modifier.height(4.dp))
        if (state.mode == CalcMode.SCIENTIFIC) {
            ScientificKeypad(viewModel)
            Spacer(Modifier.height(4.dp))
        }
        BasicKeypad(viewModel)
        Spacer(Modifier.height(20.dp))
        HistoryPanel(history)
    }
}

@Composable
private fun ModeToggle(current: CalcMode, onSwitch: (CalcMode) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        val basicSelected = current == CalcMode.BASIC
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(
                    if (basicSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                    else MaterialTheme.colorScheme.surface
                )
                .clickable { onSwitch(CalcMode.BASIC) }
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                "Basic",
                fontSize = 13.sp,
                fontWeight = if (basicSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (basicSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        val sciSelected = current == CalcMode.SCIENTIFIC
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(
                    if (sciSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                    else MaterialTheme.colorScheme.surface
                )
                .clickable { onSwitch(CalcMode.SCIENTIFIC) }
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                "Scientific",
                fontSize = 13.sp,
                fontWeight = if (sciSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (sciSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DisplaySection(state: CalcUiState) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp)
    ) {
        Text(
            state.expression.ifBlank { " " },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 16.sp,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.End
        )
        Spacer(Modifier.height(4.dp))
        Text(
            state.display,
            fontSize = if (state.display.length > 12) 32.sp else 44.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.End
        )
        if (state.error != null) {
            Text(
                state.error,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun ScientificKeypad(viewModel: CalculatorViewModel) {
    val keys = listOf(
        "√" to { viewModel.inputSqrt() },
        "(" to { viewModel.inputParenthesis(true) },
        ")" to { viewModel.inputParenthesis(false) },
        "xʸ" to { viewModel.inputOperator(CalculatorEngine.OpKind.POW) },
        "±" to { viewModel.inputOperator(CalculatorEngine.OpKind.NEG) },
        "%" to { viewModel.inputOperator(CalculatorEngine.OpKind.PERCENT) },
        "C" to { viewModel.inputClear() },
        "⌫" to { viewModel.inputBackspace() }
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.chunked(4).forEach { rowKeys ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rowKeys.forEach { (label, action) ->
                    KeyButton(label, action, scientific = true)
                }
            }
        }
    }
}

@Composable
private fun BasicKeypad(viewModel: CalculatorViewModel) {
    val rows = listOf(
        listOf("C", "⌫", "%", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "=")
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { label ->
                    val weight = if (label == "0") 1.65f else 1f
                    Box(Modifier.weight(weight)) {
                        when (label) {
                            "C" -> KeyButton(label) { viewModel.inputClear() }
                            "⌫" -> KeyButton(label) { viewModel.inputBackspace() }
                            "%" -> KeyButton(label) { viewModel.inputOperator(CalculatorEngine.OpKind.PERCENT) }
                            "÷" -> KeyButton(label, operator = true) { viewModel.inputOperator(CalculatorEngine.OpKind.DIV) }
                            "×" -> KeyButton(label, operator = true) { viewModel.inputOperator(CalculatorEngine.OpKind.MUL) }
                            "−" -> KeyButton(label, operator = true) { viewModel.inputOperator(CalculatorEngine.OpKind.SUB) }
                            "+" -> KeyButton(label, operator = true) { viewModel.inputOperator(CalculatorEngine.OpKind.ADD) }
                            "=" -> KeyButton(label, equals = true) { viewModel.evaluate() }
                            "." -> KeyButton(label) { viewModel.inputDecimal() }
                            else -> KeyButton(label) { viewModel.inputDigit(label) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    label: String,
    onClick: () -> Unit,
    operator: Boolean = false,
    equals: Boolean = false,
    scientific: Boolean = false
) {
    val bg = when {
        equals -> Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))
        operator -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
            )
        )
        scientific -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
            )
        )
        else -> Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface))
    }
    val fg = when {
        equals -> Color.White
        operator -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(if (scientific) 56.dp else 64.dp)
            .clip(RoundedCornerShape(if (scientific) 12.dp else 20.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = if (scientific) 16.sp else 22.sp,
            fontWeight = if (operator || equals) FontWeight.Bold else FontWeight.Medium,
            color = fg
        )
    }
}

@Composable
private fun HistoryPanel(history: List<com.calcx.app.calc.CalcHistoryEntity>) {
    AnimatedVisibility(visible = history.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                "History",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier.height(140.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(history) { entry ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            entry.expression,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                        Text(
                            "= ${entry.result}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
