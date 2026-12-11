package com.example.ictopms.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ictopms.util.SignatureCodec

@Composable
fun SignaturePad(
    onSignatureCaptured: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(600, 200)) }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                .background(Color.White)
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            currentStroke = listOf(offset)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            currentStroke = currentStroke + change.position
                        },
                        onDragEnd = {
                            if (currentStroke.isNotEmpty()) {
                                strokes.add(currentStroke)
                            }
                            currentStroke = emptyList()
                        },
                        onDragCancel = {
                            currentStroke = emptyList()
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeStyle = Stroke(
                    width = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                strokes.forEach { points ->
                    drawStrokePoints(points, strokeStyle)
                }
                if (currentStroke.isNotEmpty()) {
                    drawStrokePoints(currentStroke, strokeStyle)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    strokes.clear()
                    currentStroke = emptyList()
                    onClear()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear")
            }
            Button(
                onClick = {
                    val allStrokes = if (currentStroke.isNotEmpty()) {
                        strokes.toList() + listOf(currentStroke)
                    } else {
                        strokes.toList()
                    }
                    if (allStrokes.isNotEmpty()) {
                        val pairs = allStrokes.map { stroke -> stroke.map { it.x to it.y } }
                        val base64Png = SignatureCodec.encodeStrokesToBase64Png(
                            strokes = pairs,
                            width = canvasSize.width,
                            height = canvasSize.height
                        )
                        onSignatureCaptured(base64Png)
                    }
                },
                modifier = Modifier.weight(1f),
                enabled = strokes.isNotEmpty() || currentStroke.isNotEmpty()
            ) {
                Text("Confirm Signature")
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStrokePoints(
    points: List<Offset>,
    style: Stroke
) {
    if (points.isEmpty()) return
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        if (points.size == 1) {
            lineTo(points.first().x + 0.5f, points.first().y + 0.5f)
        } else {
            for (i in 1 until points.size) {
                lineTo(points[i].x, points[i].y)
            }
        }
    }
    drawPath(path = path, color = Color.Black, style = style)
}
