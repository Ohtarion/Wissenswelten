package de.wissenswelten.app.ui.math

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.wissenswelten.app.domain.content.LessonVisualization
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private val Ink = Color(0xFF251D38)
private val Purple = Color(0xFF7856D8)
private val Teal = Color(0xFF168A78)
private val Orange = Color(0xFFE18C35)
private val Grid = Color(0xFFE9E5EF)

@Composable
fun LinearAlgebraVisualization(visualization: LessonVisualization?) {
    when (visualization) {
        LessonVisualization.VECTOR_ADDITION -> VectorAdditionVisualizer()
        LessonVisualization.LINEAR_TRANSFORMATION -> LinearTransformationVisualizer()
        LessonVisualization.DETERMINANT -> DeterminantVisualizer()
        LessonVisualization.EIGENVECTOR -> EigenvectorVisualizer()
        null -> Unit
    }
}

private data class Vector2(
    val label: String,
    val x: Float,
    val y: Float,
    val color: Color,
    val startX: Float = 0f,
    val startY: Float = 0f
)

private data class Matrix2(val a: Float, val b: Float, val c: Float, val d: Float) {
    fun apply(x: Float, y: Float) = Offset(a * x + b * y, c * x + d * y)
    val determinant: Float get() = a * d - b * c
}

@Composable
private fun VectorAdditionVisualizer() {
    var firstWeight by remember { mutableFloatStateOf(1f) }
    var secondWeight by remember { mutableFloatStateOf(1f) }
    val first = Offset(firstWeight, firstWeight)
    val second = Offset(secondWeight, -secondWeight)
    val sum = first + second

    VisualizationCard("Vektoren kombinieren", "Verändere die Gewichte. Der zweite Pfeil beginnt an der Spitze des ersten.") {
        WeightControl("a", firstWeight) { firstWeight = it }
        WeightControl("b", secondWeight) { secondWeight = it }
        VectorCanvas(
            listOf(
                Vector2("a·u", first.x, first.y, Teal),
                Vector2("b·v", second.x, second.y, Orange, first.x, first.y),
                Vector2("a·u+b·v", sum.x, sum.y, Purple)
            )
        )
        Text(
            "u=(1,1), v=(1,−1)  →  a·u+b·v=(${format(sum.x)}, ${format(sum.y)})",
            color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun WeightControl(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label = ${format(value)}", Modifier.size(width = 56.dp, height = 28.dp), color = Ink, fontSize = 12.sp)
        Slider(value = value, onValueChange = onValueChange, valueRange = -2f..2f, steps = 7, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun VectorCanvas(vectors: List<Vector2>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(210.dp)
                .background(Color(0xFFFAF9FC), RoundedCornerShape(14.dp))
        ) {
            val maxCoordinate = max(
                3f,
                vectors.maxOfOrNull {
                    max(max(abs(it.startX), abs(it.startY)), max(abs(it.startX + it.x), abs(it.startY + it.y)))
                } ?: 3f
            )
            val scale = min(size.width, size.height) / (2f * (maxCoordinate + 0.6f))
            val center = Offset(size.width / 2f, size.height / 2f)
            fun point(x: Float, y: Float) = Offset(center.x + x * scale, center.y - y * scale)
            drawPlane(center, scale, maxCoordinate)
            vectors.forEach { vector ->
                drawArrow(
                    point(vector.startX, vector.startY),
                    point(vector.startX + vector.x, vector.startY + vector.y),
                    vector.color,
                    3.dp.toPx()
                )
            }
        }
        vectors.forEach { vector ->
            Text(
                "${vector.label}: (${format(vector.x)}, ${format(vector.y)})",
                color = vector.color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun LinearTransformationVisualizer() {
    var matrix by remember { mutableStateOf(Matrix2(1f, 0.5f, 0f, 1f)) }
    VisualizationCard(
        "Transformation live verändern",
        "Die Matrixspalten sind die Bilder von e₁ und e₂. Die Gitterlinien folgen derselben Abbildung."
    ) {
        MatrixEditor(matrix) { matrix = it }
        LinearTransformationCanvas(matrix)
        Text(
            "x′ = ${format(matrix.a)}x + ${format(matrix.b)}y    y′ = ${format(matrix.c)}x + ${format(matrix.d)}y",
            color = Ink, fontSize = 12.sp
        )
    }
}

@Composable
private fun LinearTransformationCanvas(matrix: Matrix2) {
    Canvas(
        Modifier.fillMaxWidth().height(230.dp)
            .background(Color(0xFFFAF9FC), RoundedCornerShape(14.dp))
    ) {
        val rowExtent = max(abs(matrix.a) + abs(matrix.b), abs(matrix.c) + abs(matrix.d))
        val scale = min(size.width, size.height) / (6.6f * max(1f, rowExtent))
        val center = Offset(size.width / 2f, size.height / 2f)
        fun point(x: Float, y: Float) = Offset(center.x + x * scale, center.y - y * scale)
        drawPlane(center, scale, 3f)

        for (coordinate in -3..3) {
            val verticalStart = matrix.apply(coordinate.toFloat(), -3f)
            val verticalEnd = matrix.apply(coordinate.toFloat(), 3f)
            drawLine(Teal.copy(alpha = 0.58f), point(verticalStart.x, verticalStart.y), point(verticalEnd.x, verticalEnd.y), 1.2.dp.toPx())
            val horizontalStart = matrix.apply(-3f, coordinate.toFloat())
            val horizontalEnd = matrix.apply(3f, coordinate.toFloat())
            drawLine(Orange.copy(alpha = 0.52f), point(horizontalStart.x, horizontalStart.y), point(horizontalEnd.x, horizontalEnd.y), 1.2.dp.toPx())
        }
        val e1 = matrix.apply(1f, 0f)
        val e2 = matrix.apply(0f, 1f)
        drawArrow(center, point(e1.x, e1.y), Teal, 4.dp.toPx())
        drawArrow(center, point(e2.x, e2.y), Orange, 4.dp.toPx())
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("A(e₁)=(${format(matrix.a)}, ${format(matrix.c)})", color = Teal, fontSize = 11.sp)
        Text("A(e₂)=(${format(matrix.b)}, ${format(matrix.d)})", color = Orange, fontSize = 11.sp)
    }
}

@Composable
private fun DeterminantVisualizer() {
    var matrix by remember { mutableStateOf(Matrix2(1.5f, 0.5f, 0f, 1f)) }
    val determinant = matrix.determinant
    VisualizationCard(
        "Determinante als Flächenfaktor",
        "Das Einheitsquadrat links wird mit derselben Matrix auf das Parallelogramm rechts abgebildet."
    ) {
        MatrixEditor(matrix) { matrix = it }
        DeterminantCanvas(matrix)
        Text(
            "det(A) = ad−bc = ${format(determinant)}  ·  Flächenfaktor = ${format(abs(determinant))}",
            color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold
        )
        Text(
            when {
                abs(determinant) < 0.0001f -> "Die Fläche kollabiert auf eine Strecke oder einen Punkt."
                determinant < 0f -> "Die Fläche bleibt positiv; die Orientierung wird umgekehrt."
                else -> "Die Orientierung bleibt erhalten."
            },
            color = if (determinant < 0f) Orange else Teal, fontSize = 12.sp
        )
    }
}

@Composable
private fun DeterminantCanvas(matrix: Matrix2) {
    Canvas(
        Modifier.fillMaxWidth().height(225.dp)
            .background(Color(0xFFFAF9FC), RoundedCornerShape(14.dp))
    ) {
        val maxExtent = max(1f, max(abs(matrix.a) + abs(matrix.b), abs(matrix.c) + abs(matrix.d)))
        val panelWidth = size.width / 2f
        val scale = min(panelWidth / (maxExtent + 0.8f), size.height / (2f * (maxExtent + 0.8f)))
        val centers = listOf(Offset(panelWidth / 2f, size.height * 0.72f), Offset(panelWidth * 1.5f, size.height * 0.72f))
        val unit = listOf(Offset(0f, 0f), Offset(1f, 0f), Offset(1f, 1f), Offset(0f, 1f))
        val transformed = unit.map { matrix.apply(it.x, it.y) }
        val fillColor = when {
            abs(matrix.determinant) < 0.0001f -> Color(0xFFB9B2C5).copy(alpha = 0.45f)
            matrix.determinant < 0f -> Orange.copy(alpha = 0.32f)
            else -> Teal.copy(alpha = 0.3f)
        }
        listOf(unit, transformed).forEachIndexed { index, vertices ->
            val center = centers[index]
            fun screen(p: Offset) = Offset(center.x + p.x * scale - scale / 2f, center.y - p.y * scale)
            val path = Path().apply {
                val first = screen(vertices.first())
                moveTo(first.x, first.y)
                vertices.drop(1).forEach { vertex ->
                    val point = screen(vertex)
                    lineTo(point.x, point.y)
                }
                close()
            }
            if (index == 1) drawPath(path, fillColor)
            val outline = if (index == 0) Purple else if (matrix.determinant < 0f) Orange else Teal
            drawPath(path, outline, style = Stroke(width = 3.dp.toPx()))
        }
        drawLine(Grid, Offset(panelWidth, 12.dp.toPx()), Offset(panelWidth, size.height - 12.dp.toPx()), 1.dp.toPx())
        centers.forEach { center ->
            drawLine(Color(0xFFB7B0C2), Offset(center.x - 1.3f * scale, center.y), Offset(center.x + 1.8f * scale, center.y), 1.dp.toPx())
            drawLine(Color(0xFFB7B0C2), Offset(center.x - scale / 2f, center.y + 1.1f * scale), Offset(center.x - scale / 2f, center.y - 1.4f * scale), 1.dp.toPx())
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Text("Einheitsquadrat", color = Purple, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text("Bild der Fläche", color = Teal, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EigenvectorVisualizer() {
    val matrix = Matrix2(2f, 1f, 1f, 2f)
    val plusImage = matrix.apply(1f, 1f)
    val minusImage = matrix.apply(1f, -1f)
    val movedImage = matrix.apply(1f, 0f)
    VisualizationCard(
        "Eigenrichtungen erkennen",
        "Für A=[[2,1],[1,2]] bleiben zwei Richtungen erhalten. Der dritte Pfeil zeigt eine Richtung, die sich ändert."
    ) {
        VectorCanvas(
            listOf(
                Vector2("e₊", 1f, 1f, Color(0xFF5C48B8)),
                Vector2("A(e₊)=3e₊", plusImage.x, plusImage.y, Purple),
                Vector2("e₋", 1f, -1f, Color(0xFFB36618)),
                Vector2("A(e₋)=e₋", minusImage.x, minusImage.y, Orange),
                Vector2("A(1,0)", movedImage.x, movedImage.y, Teal)
            )
        )
        Text("Eigenwerte: λ₊=3 und λ₋=1. A(1,0)=(2,1) liegt dagegen nicht auf der ursprünglichen x-Richtung.", color = Ink, fontSize = 12.sp)
    }
}

@Composable
private fun MatrixEditor(matrix: Matrix2, onMatrixChange: (Matrix2) -> Unit) {
    var aText by remember { mutableStateOf(matrix.a.toString()) }
    var bText by remember { mutableStateOf(matrix.b.toString()) }
    var cText by remember { mutableStateOf(matrix.c.toString()) }
    var dText by remember { mutableStateOf(matrix.d.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MatrixCell("a", aText, Modifier.weight(1f)) { text ->
                aText = text
                parseMatrixValue(text)?.let { onMatrixChange(matrix.copy(a = it)) }
            }
            MatrixCell("b", bText, Modifier.weight(1f)) { text ->
                bText = text
                parseMatrixValue(text)?.let { onMatrixChange(matrix.copy(b = it)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MatrixCell("c", cText, Modifier.weight(1f)) { text ->
                cText = text
                parseMatrixValue(text)?.let { onMatrixChange(matrix.copy(c = it)) }
            }
            MatrixCell("d", dText, Modifier.weight(1f)) { text ->
                dText = text
                parseMatrixValue(text)?.let { onMatrixChange(matrix.copy(d = it)) }
            }
        }
    }
}

@Composable
private fun MatrixCell(label: String, value: String, modifier: Modifier, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
}

@Composable
private fun VisualizationCard(
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Purple.copy(alpha = 0.16f))
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("INTERAKTIVE VISUALISIERUNG", color = Purple, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(description, color = Color(0xFF625A6F), fontSize = 12.sp, lineHeight = 17.sp)
            content(this)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPlane(center: Offset, scale: Float, extent: Float) {
    val lastTick = floor(extent).toInt().coerceIn(1, 8)
    for (tick in -lastTick..lastTick) {
        val x = center.x + tick * scale
        val y = center.y - tick * scale
        drawLine(Grid, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        drawLine(Grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
    }
    drawLine(Color(0xFF8A8295), Offset(0f, center.y), Offset(size.width, center.y), 1.3.dp.toPx())
    drawLine(Color(0xFF8A8295), Offset(center.x, 0f), Offset(center.x, size.height), 1.3.dp.toPx())
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArrow(start: Offset, end: Offset, color: Color, strokeWidth: Float) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val length = sqrt(dx * dx + dy * dy)
    if (length < 1f) {
        drawCircle(color, radius = 4.dp.toPx(), center = end)
        return
    }
    drawLine(color, start, end, strokeWidth, cap = StrokeCap.Round)
    val angle = atan2(dy, dx)
    val headLength = 10.dp.toPx()
    val spread = 0.5f
    val left = Offset(end.x - headLength * cos(angle - spread), end.y - headLength * sin(angle - spread))
    val right = Offset(end.x - headLength * cos(angle + spread), end.y - headLength * sin(angle + spread))
    val path = Path().apply {
        moveTo(end.x, end.y)
        lineTo(left.x, left.y)
        lineTo(right.x, right.y)
        close()
    }
    drawPath(path, color)
}

private fun parseMatrixValue(text: String): Float? =
    text.replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() && abs(it) <= 8f }

private fun format(value: Float): String {
    val normalized = if (abs(value) < 0.0001f) 0f else value
    return if (normalized == normalized.toInt().toFloat()) normalized.toInt().toString()
    else String.format(java.util.Locale.GERMANY, "%.2f", normalized)
}

@Preview(name = "Vektoraddition")
@Composable
private fun VectorAdditionPreview() {
    MaterialTheme { VectorAdditionVisualizer() }
}

@Preview(name = "Lineare Transformation")
@Composable
private fun LinearTransformationPreview() {
    MaterialTheme { LinearTransformationVisualizer() }
}

@Preview(name = "Determinante")
@Composable
private fun DeterminantPreview() {
    MaterialTheme { DeterminantVisualizer() }
}

@Preview(name = "Eigenvektoren")
@Composable
private fun EigenvectorPreview() {
    MaterialTheme { EigenvectorVisualizer() }
}
