package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NotificationEntity
import com.example.data.model.MarketQuote
import com.example.data.model.PairSymbol
import com.example.ui.theme.ApexGold
import com.example.ui.theme.ApexGoldDim
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import java.util.Locale

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = GlassBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = GlassSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun ApexTopHeader(
    licenseBadge: String,
    tradingMode: String,
    unreadCount: Int,
    onNotificationsClick: () -> Unit,
    onKillSwitchClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianElevated)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "APEX-7 PRO",
                        style = MaterialTheme.typography.titleLarge,
                        color = ApexGold
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (tradingMode == "LIVE") CrimsonRed.copy(alpha = 0.2f) else ApexGoldDim,
                        border = BorderStroke(1.dp, if (tradingMode == "LIVE") CrimsonRed else ApexGold)
                    ) {
                        Text(
                            text = tradingMode,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (tradingMode == "LIVE") CrimsonRed else ApexGold
                        )
                    }
                }
                Text(
                    text = licenseBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("notifications_bell_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadCount > 0) {
                                Badge(containerColor = CrimsonRed) {
                                    Text(unreadCount.toString(), color = TextPrimary, fontSize = 10.sp)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notification Center",
                            tint = TextPrimary
                        )
                    }
                }

                Spacer(Modifier.width(4.dp))

                Button(
                    onClick = onKillSwitchClick,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("kill_switch_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = TextPrimary
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "STOP ALL",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun LiveTickerStrip(quotes: Map<PairSymbol, MarketQuote>) {
    val tickerPairs = listOf(PairSymbol.EUR_USD, PairSymbol.GBP_USD, PairSymbol.XAU_USD, PairSymbol.USD_JPY)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianBg)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        tickerPairs.forEach { pair ->
            val q = quotes[pair]
            val priceText = if (q != null) {
                val dec = when (pair) {
                    PairSymbol.USD_JPY -> 3
                    PairSymbol.XAU_USD -> 2
                    else -> 5
                }
                "%.${dec}f".format(Locale.US, q.mid)
            } else "--"
            val spreadText = if (q != null) "${q.spreadPoints}pt • $${q.commissionPerLot.toInt()}" else "Wait"
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianElevated,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(pair.display, style = MaterialTheme.typography.labelMedium, color = ApexGold)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        priceText,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonGreen
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(spreadText, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
fun DrawdownGaugeCanvas(drawdownPct: Double, modifier: Modifier = Modifier) {
    val gaugeColor = when {
        drawdownPct < 2.0 -> NeonGreen
        drawdownPct <= 4.0 -> WarningAmber
        else -> CrimsonRed
    }
    val sweep = ((drawdownPct.coerceIn(0.0, 6.0) / 6.0) * 180.0).toFloat()

    Box(modifier = modifier.size(132.dp, 82.dp), contentAlignment = Alignment.BottomCenter) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val arcSize = Size(size.width - stroke, (size.width - stroke))
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            drawArc(
                color = GlassBorder,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = gaugeColor,
                startAngle = 180f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${"%.2f".format(Locale.US, drawdownPct)}%",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = gaugeColor
            )
            Text("Drawdown", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
fun EquityCurveCanvas(points: List<Double>, modifier: Modifier = Modifier) {
    val safePoints = if (points.size >= 2) points else listOf(10000.0, 10000.0)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg.copy(alpha = 0.6f))
            .padding(8.dp)
    ) {
        val minVal = safePoints.minOrNull() ?: 0.0
        val maxVal = safePoints.maxOrNull() ?: 1.0
        val range = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
        val stepX = size.width / (safePoints.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        safePoints.forEachIndexed { idx, value ->
            val x = idx * stepX
            val y = size.height - (((value - minVal) / range).toFloat() * size.height)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (idx == safePoints.lastIndex) {
                fillPath.lineTo(x, size.height)
                fillPath.close()
            }
        }
        val lineColor = if (safePoints.last() >= safePoints.first()) NeonGreen else CrimsonRed
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.28f), Color.Transparent))
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun SignalToastBanner(notification: NotificationEntity?) {
    AnimatedVisibility(
        visible = notification != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut()
    ) {
        if (notification != null) {
            val accent = when (notification.type) {
                "SIGNAL" -> NeonGreen
                "REJECTED", "RISK WARNING", "LICENSE WARNING" -> CrimsonRed
                else -> ApexGold
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = ObsidianElevated,
                border = BorderStroke(1.dp, accent),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${notification.type} • ${notification.pair}", style = MaterialTheme.typography.labelMedium, color = accent)
                        Text(notification.message, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(notification.timeGmt, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
fun BeforeAfterImageSlider(
    original: Bitmap,
    enhanced: Bitmap,
    modifier: Modifier = Modifier
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    val origImg = remember(original) { original.asImageBitmap() }
    val enhImg = remember(enhanced) { enhanced.asImageBitmap() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    splitFraction = (change.position.x / size.width).coerceIn(0.05f, 0.95f)
                }
            }
    ) {
        Image(
            bitmap = enhImg,
            contentDescription = "Enhanced Chart Image",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(splitFraction)
                .fillMaxHeight()
                .clipToBounds()
        ) {
            Image(
                bitmap = origImg,
                contentDescription = "Original Chart Image",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = 0.dp)
                .align(Alignment.CenterStart)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(color = ObsidianBg.copy(alpha = 0.78f), shape = RoundedCornerShape(6.dp)) {
                Text("BEFORE (${(splitFraction * 100).toInt()}%)", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Surface(color = ObsidianBg.copy(alpha = 0.78f), shape = RoundedCornerShape(6.dp)) {
                Text("AFTER 2x ENHANCED", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = NeonGreen)
            }
        }
    }
}
