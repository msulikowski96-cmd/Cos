package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNexusColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class RadarAxisData(
    val label: String,
    val primaryValue: Float, // 0f..100f
    val secondaryValue: Float? = null // optional comparison 0f..100f
)

@Composable
fun RadarChartCanvas(
    axes: List<RadarAxisData>,
    primaryColor: Color = LocalNexusColors.current.blueSide,
    secondaryColor: Color = LocalNexusColors.current.redSide,
    modifier: Modifier = Modifier
) {
    if (axes.size < 3) return
    val gridColor = MaterialTheme.colorScheme.outline
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = minOf(cx, cy) * 0.88f
                val n = axes.size

                fun pointAt(idx: Int, ratio: Float): Offset {
                    val angle = -PI / 2.0 + 2.0 * PI * idx / n
                    return Offset(
                        x = cx + (radius * ratio * cos(angle)).toFloat(),
                        y = cy + (radius * ratio * sin(angle)).toFloat()
                    )
                }

                // Grid rings (25%, 50%, 75%, 100%)
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { ring ->
                    val path = Path()
                    for (i in 0 until n) {
                        val pt = pointAt(i, ring)
                        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    path.close()
                    drawPath(path, color = gridColor.copy(alpha = 0.55f), style = Stroke(width = 1.5f))
                }

                // Spokes
                for (i in 0 until n) {
                    val end = pointAt(i, 1f)
                    drawLine(gridColor.copy(alpha = 0.5f), Offset(cx, cy), end, strokeWidth = 1.2f)
                }

                // Secondary series (if present)
                if (axes.any { it.secondaryValue != null }) {
                    val secPath = Path()
                    axes.forEachIndexed { idx, ax ->
                        val ratio = ((ax.secondaryValue ?: 0f) / 100f).coerceIn(0.05f, 1f)
                        val pt = pointAt(idx, ratio)
                        if (idx == 0) secPath.moveTo(pt.x, pt.y) else secPath.lineTo(pt.x, pt.y)
                    }
                    secPath.close()
                    drawPath(secPath, color = secondaryColor.copy(alpha = 0.22f))
                    drawPath(secPath, color = secondaryColor, style = Stroke(width = 3f))
                }

                // Primary series
                val priPath = Path()
                axes.forEachIndexed { idx, ax ->
                    val ratio = (ax.primaryValue / 100f).coerceIn(0.05f, 1f)
                    val pt = pointAt(idx, ratio)
                    if (idx == 0) priPath.moveTo(pt.x, pt.y) else priPath.lineTo(pt.x, pt.y)
                }
                priPath.close()
                drawPath(priPath, color = primaryColor.copy(alpha = 0.28f))
                drawPath(priPath, color = primaryColor, style = Stroke(width = 3.5f))
            }
        }

        // Clean axis legend chips with numeric scores
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            axes.forEach { ax ->
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(ax.label, style = MaterialTheme.typography.labelSmall, color = labelColor)
                    val sec = ax.secondaryValue
                    val valueText = if (sec != null) "${ax.primaryValue.toInt()} vs ${sec.toInt()}" else "${ax.primaryValue.toInt()}"
                    Text(valueText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun PowerCurveChartCanvas(
    points: List<Triple<Int, Double, Double>>,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) return
    val colors = LocalNexusColors.current
    val gridColor = MaterialTheme.colorScheme.outline

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            val allVals = points.flatMap { listOf(it.second, it.third) }
            val minVal = (allVals.minOrNull() ?: 0.0) - 0.15
            val maxVal = (allVals.maxOrNull() ?: 3.0) + 0.15
            val span = (maxVal - minVal).coerceAtLeast(0.5)
            val w = size.width
            val h = size.height

            // Horizontal reference lines
            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                val y = h * frac
                drawLine(gridColor.copy(alpha = 0.45f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }

            fun xFor(idx: Int): Float = w * idx.toFloat() / (points.size - 1).coerceAtLeast(1)
            fun yFor(v: Double): Float = h - (((v - minVal) / span).toFloat() * h).coerceIn(0f, h)

            val bluePath = Path()
            val redPath = Path()
            points.forEachIndexed { idx, (_, b, r) ->
                val x = xFor(idx)
                val yb = yFor(b)
                val yr = yFor(r)
                if (idx == 0) {
                    bluePath.moveTo(x, yb)
                    redPath.moveTo(x, yr)
                } else {
                    bluePath.lineTo(x, yb)
                    redPath.lineTo(x, yr)
                }
            }

            drawPath(redPath, color = colors.redSide, style = Stroke(width = 5f, cap = StrokeCap.Round))
            drawPath(bluePath, color = colors.blueSide, style = Stroke(width = 5f, cap = StrokeCap.Round))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("0m", "10m", "20m", "30m", "40m").forEach { lbl ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun MarkdownArticleBody(body: String) {
    val lines = body.lines()
    var i = 0
    val colors = LocalNexusColors.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        while (i < lines.size) {
            val line = lines[i].trim()
            when {
                line.isEmpty() -> {
                    i++
                }
                line.startsWith("## ") -> {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = line.removePrefix("## "),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.goldBright
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    i++
                }
                line.startsWith("### ") -> {
                    Text(
                        text = line.removePrefix("### "),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    i++
                }
                line.startsWith("> ") -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.gold.copy(alpha = 0.1f))
                            .border(1.dp, colors.gold.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        InlineFormattedText(
                            text = line.removePrefix("> "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    i++
                }
                line.startsWith("|") -> {
                    val tableLines = mutableListOf<List<String>>()
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        val cells = lines[i].trim()
                            .trim('|')
                            .split("|")
                            .map { it.trim() }
                        val isSeparator = cells.all { cell -> cell.all { ch -> ch == '-' || ch == ':' || ch == ' ' } }
                        if (!isSeparator) {
                            tableLines += cells
                        }
                        i++
                    }
                    if (tableLines.isNotEmpty()) {
                        ArticleTable(rows = tableLines)
                    }
                }
                line.startsWith("- ") -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("•", color = colors.gold, style = MaterialTheme.typography.bodyLarge)
                        InlineFormattedText(
                            text = line.removePrefix("- "),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    i++
                }
                else -> {
                    InlineFormattedText(
                        text = line,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    i++
                }
            }
        }
    }
}

@Composable
private fun InlineFormattedText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color
) {
    // Strip markdown links [label](/route) to clean bold text, and parse **bold** spans
    val cleaned = text.replace(Regex("\\[([^\\]]+)\\]\\([^)]+\\)")) { match ->
        match.groupValues[1]
    }
    val parts = cleaned.split("**")
    val annotated = buildAnnotatedString {
        parts.forEachIndexed { idx, chunk ->
            if (idx % 2 == 1) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = LocalNexusColors.current.goldBright)) {
                    append(chunk)
                }
            } else {
                append(chunk)
            }
        }
    }
    Text(text = annotated, style = style, color = color)
}

@Composable
private fun ArticleTable(rows: List<List<String>>) {
    val header = rows.first()
    val bodyRows = rows.drop(1)
    val colCount = header.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            header.forEach { cell ->
                Text(
                    text = cell,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = LocalNexusColors.current.goldBright,
                    modifier = Modifier.widthIn(min = 68.dp, max = 140.dp)
                )
            }
        }
        bodyRows.forEachIndexed { rIdx, r ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .background(
                        if (rIdx % 2 == 0) MaterialTheme.colorScheme.surface
                        else MaterialTheme.colorScheme.surfaceContainerLow
                    )
                    .padding(vertical = 7.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (c in 0 until colCount) {
                    Text(
                        text = r.getOrElse(c) { "—" },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (c == 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.widthIn(min = 68.dp, max = 140.dp)
                    )
                }
            }
        }
    }
}
