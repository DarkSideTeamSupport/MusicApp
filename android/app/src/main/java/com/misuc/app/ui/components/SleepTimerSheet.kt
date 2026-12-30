package com.misuc.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.ui.theme.MisucColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    active: Boolean,
    remainingMs: Long,
    endOfTrack: Boolean,
    onEndOfTrack: (Boolean) -> Unit,
    onStart: (Int) -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    var minutes by remember { mutableIntStateOf(30) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MisucColors.Ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Таймер сна", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 28.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 22.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Конец трека или выпуска",
                    color = MisucColors.Text,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = endOfTrack,
                    onCheckedChange = onEndOfTrack,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MisucColors.Ink,
                        checkedTrackColor = MisucColors.Gold,
                        uncheckedThumbColor = MisucColors.Muted,
                        uncheckedTrackColor = MisucColors.Field,
                    ),
                )
            }
            SleepDial(
                minutes = minutes,
                enabled = !endOfTrack,
                onMinutes = { minutes = it },
            )
            if (active) {
                Text(
                    text = "Осталось ${formatSleep(remainingMs)}",
                    color = MisucColors.Gold,
                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                )
            }
            MisucPrimaryButton(
                text = if (active) "Остановить" else "Запустить",
                onClick = {
                    if (active) onStop() else onStart(minutes)
                    onDismiss()
                },
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun SleepDial(
    minutes: Int,
    enabled: Boolean,
    onMinutes: (Int) -> Unit,
) {
    val labels = listOf(0, 5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55)
    Box(
        modifier = Modifier
            .padding(top = 8.dp)
            .size(280.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    onMinutes(minutesFromOffset(offset, size.width.toFloat(), size.height.toFloat()))
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures { change, _ ->
                    change.consume()
                    onMinutes(minutesFromOffset(change.position, size.width.toFloat(), size.height.toFloat()))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(280.dp)) {
            val stroke = 10.dp.toPx()
            val radius = size.minDimension / 2f - 28.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = MisucColors.Card,
                radius = radius,
                center = center,
                style = Stroke(width = stroke),
            )
            val sweep = minutes.coerceIn(1, 60) / 60f * 360f
            drawArc(
                color = if (enabled) MisucColors.Text else MisucColors.Muted,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            val angle = Math.toRadians((-90f + sweep).toDouble())
            val knob = Offset(
                center.x + radius * cos(angle).toFloat(),
                center.y + radius * sin(angle).toFloat(),
            )
            drawCircle(color = MisucColors.Text, radius = 11.dp.toPx(), center = knob)
        }
        labels.forEach { label ->
            val angle = Math.toRadians((-90.0 + label / 60.0 * 360.0))
            val dx = (118 * cos(angle)).dp
            val dy = (118 * sin(angle)).dp
            Text(
                text = label.toString(),
                color = MisucColors.Muted,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.Center).offset(dx, dy),
            )
        }
        Text(
            text = "%d:00".format(minutes.coerceIn(1, 60)),
            color = MisucColors.Text,
            fontWeight = FontWeight.Bold,
            fontSize = 42.sp,
        )
    }
}

private fun minutesFromOffset(offset: Offset, width: Float, height: Float): Int {
    val dx = offset.x - width / 2f
    val dy = offset.y - height / 2f
    var degrees = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0
    if (degrees < 0) degrees += 360.0
    val minutes = (degrees / 360.0 * 60.0).roundToInt().coerceIn(1, 60)
    return minutes
}

private fun formatSleep(ms: Long): String {
    val total = (ms / 1000).toInt().coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
