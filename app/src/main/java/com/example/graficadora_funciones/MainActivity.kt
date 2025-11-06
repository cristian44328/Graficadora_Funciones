package com.example.graficadora_funciones

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.graficadora_funciones.ui.theme.Graficadora_FuncionesTheme
import kotlin.math.abs
import org.mariuszgromada.math.mxparser.*
import androidx.compose.material3.ExperimentalMaterial3Api

/** --- CONFIGURACIÓN DEL GRÁFICO --- */
const val INITIAL_SCALE = 50f
const val MIN_SCALE = 10f
const val MAX_SCALE = 200f
val LINE_COLOR = Color(0xFF4CAF50)

/** --- EVALUADOR DE FUNCIONES CON mXparser --- */
class FunctionEvaluatorMX(expression: String) {
    private val function = Function("f(x) = $expression")
    fun evaluate(x: Double): Double {
        val result = function.calculate(x)
        return if (result.isNaN() || result.isInfinite()) Double.NaN else result
    }
}

/** --- DATOS DE PUNTO PARA GRAFICAR --- */
private data class PlotPoint(val x: Double, val y: Double, val isDefined: Boolean)

/** --- ACTIVIDAD PRINCIPAL --- */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Graficadora_FuncionesTheme {
                App()
            }
        }
    }
}

/** --- INTERFAZ PRINCIPAL --- */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    var functionText by remember { mutableStateOf("x^2 - 4") }
    var message by remember { mutableStateOf("Ingresa una función y ajusta el gráfico.") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calculadora Graficadora de Funciones") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = functionText,
                onValueChange = { functionText = it },
                label = { Text("Función f(x)") },
                placeholder = { Text("ej: x^2 - 4, sin(x), 1/x") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = message,
                color = if (message.contains("Error")) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            GraphView(
                functionText = functionText,
                onMessageChange = { message = it }
            )
        }
    }
}

/** --- GRAFICAR FUNCIÓN CON ZOOM Y PAN --- */
@Composable
fun GraphView(functionText: String, onMessageChange: (String) -> Unit) {
    var scale by remember { mutableFloatStateOf(INITIAL_SCALE) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val evaluator = remember(functionText) { FunctionEvaluatorMX(functionText) }

    val points = remember(functionText, scale, panOffset) {
        runCatching {
            calculateFunctionPoints(evaluator, scale, panOffset)
        }.getOrElse {
            onMessageChange("Error: Sintaxis de función inválida.")
            emptyList()
        }
    }

    LaunchedEffect(points.size, scale) {
        if (points.isNotEmpty()) {
            val zoomFactor = scale / INITIAL_SCALE
            onMessageChange("Gráfico actualizado. Zoom: ${"%.1f".format(zoomFactor)}x")
        } else {
            onMessageChange("Error: Función inválida o fuera de rango.")
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxSize()
            .padding(top = 8.dp, bottom = 16.dp)
            .pointerInput(Unit) {
                detectTransformGestures { _, panDelta, zoom, _ ->
                    scale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                    panOffset += Offset(panDelta.x, -panDelta.y)
                }
            }
    ) {
        val width = size.width
        val height = size.height

        fun toCanvas(x: Double, y: Double): Offset {
            val canvasX = width / 2 + (x * scale) + panOffset.x
            val canvasY = height / 2 - (y * scale) + panOffset.y
            return Offset(canvasX.toFloat(), canvasY.toFloat())
        }
        // --- CUADRÍCULA ---
        val gridColor = Color(0xFFCCCCCC)
        val unit = scale
        val startX = width / 2 + panOffset.x
        val startY = height / 2 - panOffset.y

        var gx = startX
        while (gx > 0) {
            drawLine(
                color = gridColor,
                start = Offset(gx, 0f),
                end = Offset(gx, height),
                strokeWidth = 0.5f
            )
            gx -= unit
        }
        gx = startX + unit
        while (gx < width) {
            drawLine(
                color = gridColor,
                start = Offset(gx, 0f),
                end = Offset(gx, height),
                strokeWidth = 0.5f
            )
            gx += unit
        }

        var gy = startY
        while (gy > 0) {
            drawLine(
                color = gridColor,
                start = Offset(0f, gy),
                end = Offset(width, gy),
                strokeWidth = 0.5f
            )
            gy -= unit
        }
        gy = startY + unit
        while (gy < height) {
            drawLine(
                color = gridColor,
                start = Offset(0f, gy),
                end = Offset(width, gy),
                strokeWidth = 0.5f
            )
            gy += unit
        }

// --- EJES ---
        drawLine(
            color = Color.Black,
            start = Offset(0f, startY.coerceIn(0f, height)),
            end = Offset(width, startY.coerceIn(0f, height)),
            strokeWidth = 2f
        )
        drawLine(
            color = Color.Black,
            start = Offset(startX.coerceIn(0f, width), 0f),
            end = Offset(startX.coerceIn(0f, width), height),
            strokeWidth = 2f
        )

        // --- FUNCIÓN ---
        if (points.isNotEmpty()) {
            val path = Path()
            val startOffset = toCanvas(points.first().x, points.first().y)
            path.moveTo(startOffset.x, startOffset.y)
            var isDrawing = true
            points.drop(1).forEach { p ->
                val current = toCanvas(p.x, p.y)
                if (p.isDefined) {
                    if (isDrawing) path.lineTo(current.x, current.y)
                    else { path.moveTo(current.x, current.y); isDrawing = true }
                } else { isDrawing = false }
            }
            drawPath(path, LINE_COLOR, style = Stroke(4f))
        }
    }
}

/** --- CALCULAR PUNTOS DE LA FUNCIÓN --- */
private fun calculateFunctionPoints(
    evaluator: FunctionEvaluatorMX,
    scale: Float,
    panOffset: Offset
): List<PlotPoint> {
    val points = mutableListOf<PlotPoint>()
    val steps = 500
    val viewRangeX = steps / scale
    val stepSize = viewRangeX / steps.toDouble()
    val startX = (-steps / 2f / scale) - (panOffset.x / scale)

    var lastY = Double.NaN
    for (i in 0..steps) {
        val x = startX + i * stepSize
        val y = evaluator.evaluate(x)
        val isDefined = !y.isNaN() && y.isFinite()
        val isDiscontinuous = if (isDefined && !lastY.isNaN() && lastY.isFinite()) {
            abs(y - lastY) > (10 * (1 / scale))
        } else false
        points.add(PlotPoint(x, y, isDefined && !isDiscontinuous))
        if (isDefined) lastY = y
    }
    return points
}

/** --- PREVIEW --- */
@Preview(showBackground = true)
@Composable
fun GraphingCalculatorPreview() {
    Graficadora_FuncionesTheme {
        App()
    }
}