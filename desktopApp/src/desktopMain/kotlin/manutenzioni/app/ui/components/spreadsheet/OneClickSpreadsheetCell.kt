package manutenzioni.app.ui.components.spreadsheet

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryinex.kotlin.datatable.data.DataTableCellConfig
import com.ryinex.kotlin.datatable.data.DataTableCellLocation
import manutenzioni.app.ui.theme.ErrorRed
import manutenzioni.app.ui.theme.GridBorderColor
import manutenzioni.app.ui.theme.GridErrorBg
import manutenzioni.app.ui.theme.GridErrorBorder
import manutenzioni.app.ui.theme.LightSurface
import manutenzioni.app.ui.theme.PrimaryBlue
import manutenzioni.app.ui.theme.SlateBackground
import manutenzioni.app.ui.theme.TextPrimary
import manutenzioni.app.ui.theme.TextSecondary

/**
 * Cella editabile one-click per [SpreadsheetCreationDialog]: un singolo click su qualsiasi
 * punto della cella (anche vuota) attiva immediatamente il cursore in scrittura, mostra
 * [placeholder] a cella vuota e committa in modo sincrono su perdita focus, `Invio`, `Frecce Su/Giù`
 * o su azioni di barra/salvataggio.
 */
@Composable
internal fun OneClickSpreadsheetCell(
    rowKey: Any,
    colIndex: Int,
    committedText: String,
    placeholder: String,
    textStyle: TextStyle,
    inputTransformation: InputTransformation?,
    keyboardOptions: KeyboardOptions,
    activeEditController: ActiveCellEditController,
    focusManagerProvider: () -> FocusManager,
    onCommitText: (String) -> String
) {
    val cellId = remember(rowKey, colIndex) { rowKey to colIndex }
    val textFieldState = rememberTextFieldState(initialText = committedText)
    val cellFocusRequester = remember(rowKey, colIndex) { FocusRequester() }
    var isCellFocused by remember(rowKey, colIndex) { mutableStateOf(false) }
    var isEscaping by remember(rowKey, colIndex) { mutableStateOf(false) }
    var syncedCommittedText by remember(rowKey, colIndex) { mutableStateOf(committedText) }

    val latestOnCommitText = rememberUpdatedState(onCommitText)
    val latestFocusManager = rememberUpdatedState(focusManagerProvider)

    if (!isCellFocused && syncedCommittedText != committedText) {
        syncedCommittedText = committedText
        if (textFieldState.text.toString() != committedText) {
            textFieldState.setTextAndPlaceCursorAtEnd(committedText)
        }
    }

    fun commitEdit() {
        val raw = textFieldState.text.toString()
        val result = latestOnCommitText.value(raw)
        syncedCommittedText = result
        if (textFieldState.text.toString() != result) {
            textFieldState.setTextAndPlaceCursorAtEnd(result)
        }
    }

    DisposableEffect(cellId) {
        onDispose {
            activeEditController.unregisterIfActive(cellId)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 40.dp)
            .pointerInput(cellFocusRequester) {
                detectTapGestures(onTap = { cellFocusRequester.requestFocus() })
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            state = textFieldState,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(cellFocusRequester)
                .onFocusChanged { focusState ->
                    val nowFocused = focusState.isFocused
                    if (nowFocused && !isCellFocused) {
                        isEscaping = false
                        activeEditController.registerFocused(cellId) { commitEdit() }
                    } else if (!nowFocused && isCellFocused) {
                        activeEditController.unregisterIfActive(cellId)
                        if (isEscaping) {
                            isEscaping = false
                            textFieldState.setTextAndPlaceCursorAtEnd(syncedCommittedText)
                        } else {
                            commitEdit()
                        }
                    }
                    isCellFocused = nowFocused
                }
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.Escape -> {
                            isEscaping = true
                            textFieldState.setTextAndPlaceCursorAtEnd(syncedCommittedText)
                            activeEditController.unregisterIfActive(cellId)
                            latestFocusManager.value().clearFocus(force = true)
                            true
                        }
                        Key.DirectionUp -> {
                            commitEdit()
                            latestFocusManager.value().moveFocus(FocusDirection.Up)
                            true
                        }
                        Key.DirectionDown -> {
                            commitEdit()
                            latestFocusManager.value().moveFocus(FocusDirection.Down)
                            true
                        }
                        else -> false
                    }
                },
            textStyle = textStyle,
            inputTransformation = inputTransformation,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = KeyboardActionHandler {
                commitEdit()
                latestFocusManager.value().moveFocus(FocusDirection.Next)
            },
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(PrimaryBlue),
            decorator = TextFieldDecorator { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (textFieldState.text.isEmpty() && !isCellFocused && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = textStyle.copy(color = TextSecondary.copy(alpha = 0.65f)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}

/**
 * Configura lo stile uniforme (bordo, zebra striping, stato errore e tipografia)
 * delle celle editabili one-click ([SpreadsheetColumn.Text] e [SpreadsheetColumn.NumericInt]).
 */
internal fun editableCellPresentation(
    location: DataTableCellLocation,
    cellValue: SpreadsheetCellValue,
    cellCfg: DataTableCellConfig,
    fontWeight: FontWeight? = null
): DataTableCellConfig {
    val isEvenVisualRow = location.dataRelativeRowIndex % 2 == 0
    return cellCfg.copy(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .border(
                width = if (cellValue.isError) 1.dp else 0.5.dp,
                color = if (cellValue.isError) GridErrorBorder else GridBorderColor
            ),
        color = if (cellValue.isError) ErrorRed else TextPrimary,
        backgroundColor = when {
            cellValue.isError -> GridErrorBg
            isEvenVisualRow -> LightSurface
            else -> SlateBackground
        },
        padding = PaddingValues(0.dp),
        textStyle = TextStyle(
            fontSize = 12.sp,
            fontWeight = fontWeight,
            color = if (cellValue.isError) ErrorRed else TextPrimary
        ),
        alignment = Alignment.CenterStart,
        textAlign = TextAlign.Start
    )
}
