package app.oracle.observatoire.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.oracle.observatoire.data.model.CategoryDto
import app.oracle.observatoire.data.model.ComputedHorizon
import app.oracle.observatoire.data.model.PredictionDto
import app.oracle.observatoire.data.model.TemporalStatus
import app.oracle.observatoire.ui.theme.LocalOracleMotion
import app.oracle.observatoire.ui.theme.OracleColors
import app.oracle.observatoire.ui.theme.parseHexColor
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.abs

data class DeckCardItem(
    val prediction: PredictionDto,
    val horizon: ComputedHorizon,
    val category: CategoryDto?,
    val isNew: Boolean
)

@Composable
fun PredictionCardStack(
    cards: List<DeckCardItem>,
    currentIndex: Int,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCardClick: (DeckCardItem) -> Unit,
    onFirstInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (cards.isEmpty()) return

    val safeIndex = currentIndex.coerceIn(0, cards.lastIndex)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalOracleMotion.current.reducedMotion
    val dragX = remember { Animatable(0f) }
    var thresholdReached by remember { mutableStateOf(false) }

    LaunchedEffect(safeIndex) {
        dragX.snapTo(0f)
        thresholdReached = false
    }

    val swipeThresholdPx = 220f

    Box(
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        // 2 cartes visibles derrière, décalées et réduites
        val peekOffsets = listOf(2, 1)
        peekOffsets.forEach { delta ->
            val idx = safeIndex + delta
            if (idx <= cards.lastIndex) {
                val peekCard = cards[idx]
                val progress = (abs(dragX.value) / swipeThresholdPx).coerceIn(0f, 1f)
                val scale = if (delta == 1) 0.94f + 0.04f * progress else 0.88f + 0.04f * progress
                val offsetY = if (delta == 1) 24f - 10f * progress else 46f - 12f * progress
                val alpha = if (delta == 1) 0.88f else 0.62f

                PredictionCardFace(
                    item = peekCard,
                    positionLabel = "${idx + 1} / ${cards.size}",
                    onClick = {},
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationY = offsetY * density
                            this.alpha = alpha
                        }
                )
            }
        }

        // Carte active interactive
        val activeCard = cards[safeIndex]
        val hasNext = safeIndex < cards.lastIndex
        val hasPrevious = safeIndex > 0

        PredictionCardFace(
            item = activeCard,
            positionLabel = "${safeIndex + 1} / ${cards.size}",
            onClick = {
                onFirstInteraction()
                onCardClick(activeCard)
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = dragX.value
                    rotationZ = if (reducedMotion) 0f else (dragX.value / 42f).coerceIn(-10f, 10f)
                }
                .pointerInput(safeIndex, cards.size) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val current = dragX.value
                            scope.launch {
                                when {
                                    current <= -swipeThresholdPx && hasNext -> {
                                        onFirstInteraction()
                                        if (!reducedMotion) {
                                            dragX.animateTo(-950f, tween(170))
                                        }
                                        onNext()
                                        dragX.snapTo(0f)
                                    }

                                    current >= swipeThresholdPx && hasPrevious -> {
                                        onFirstInteraction()
                                        if (!reducedMotion) {
                                            dragX.animateTo(950f, tween(170))
                                        }
                                        onPrevious()
                                        dragX.snapTo(0f)
                                    }

                                    else -> {
                                        if (reducedMotion) {
                                            dragX.snapTo(0f)
                                        } else {
                                            dragX.animateTo(
                                                0f,
                                                spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            )
                                        }
                                    }
                                }
                                thresholdReached = false
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                dragX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                thresholdReached = false
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            scope.launch {
                                val nextVal = dragX.value + dragAmount
                                // Légère résistance aux extrémités
                                val damped = when {
                                    nextVal < 0 && !hasNext -> nextVal * 0.35f
                                    nextVal > 0 && !hasPrevious -> nextVal * 0.35f
                                    else -> nextVal
                                }
                                dragX.snapTo(damped)
                                val crossed = abs(damped) >= swipeThresholdPx &&
                                    ((damped < 0 && hasNext) || (damped > 0 && hasPrevious))
                                if (crossed && !thresholdReached) {
                                    thresholdReached = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (!crossed) {
                                    thresholdReached = false
                                }
                            }
                        }
                    )
                }
        )
    }
}

@Composable
private fun PredictionCardFace(
    item: DeckCardItem,
    positionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPast = item.horizon.status == TemporalStatus.PAST
    val isDark = isSystemInDarkTheme()
    val cardBg = when {
        isPast && isDark -> OracleColors.PastCardSurfaceDark
        isPast -> OracleColors.PastCardSurfaceLight
        else -> parseHexColor(item.category?.colorHex)
    }
    val inkColor = if (isPast && isDark) OracleColors.DarkInk else OracleColors.CardInk
    val secondaryInk = inkColor.copy(alpha = 0.72f)
    val universeLabel = item.category?.label ?: "Observatoire"

    Surface(
        modifier = modifier
            .semantics {
                contentDescription =
                    "$universeLabel. ${item.horizon.countdownText}. ${item.prediction.shortTitle}. " +
                        "${item.prediction.fullTitle}. Par ${item.prediction.speakerName}. Carte $positionLabel."
            }
            .clip(RoundedCornerShape(34.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(34.dp),
        color = cardBg,
        shadowElevation = 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Image distante optionnelle (Coil) ou illustration vectorielle intégrée
            if (!item.prediction.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.prediction.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (isPast) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 56.dp, end = 20.dp)
                        .size(164.dp)
                        .clip(RoundedCornerShape(24.dp))
                )
            } else {
                UniverseIllustration(
                    illustrationKey = item.category?.illustrationKey ?: "default",
                    tint = inkColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 52.dp, end = 12.dp)
                        .size(190.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 26.dp, vertical = 26.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // En-tête : univers + badges discrets Nouveau / Passée
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = universeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = inkColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (item.isNew) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(inkColor)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Nouveau",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cardBg
                                )
                            }
                        }
                        if (isPast) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(inkColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Passée",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = inkColor
                                )
                            }
                        }
                    }
                }

                // Élément signature : compte à rebours en très grand
                Column(modifier = Modifier.padding(top = 20.dp)) {
                    Text(
                        text = item.horizon.countdownText,
                        style = MaterialTheme.typography.displayLarge,
                        color = inkColor,
                        maxLines = 2
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.prediction.dateLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = secondaryInk
                    )
                }

                // Corps : titre court + titre complet (3 lignes max) + intervenant & compteur
                Column {
                    Text(
                        text = item.prediction.shortTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = inkColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = item.prediction.fullTitle,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = inkColor.copy(alpha = 0.9f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.prediction.speakerName,
                            style = MaterialTheme.typography.labelLarge,
                            color = inkColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = positionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = secondaryInk
                        )
                    }
                }
            }
        }
    }
}
