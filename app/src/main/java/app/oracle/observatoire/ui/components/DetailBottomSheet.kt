package app.oracle.observatoire.ui.components

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.oracle.observatoire.data.model.OracleDateLogic
import app.oracle.observatoire.data.model.SourceDto
import app.oracle.observatoire.data.model.TemporalStatus
import app.oracle.observatoire.ui.theme.OracleColors
import app.oracle.observatoire.ui.theme.parseHexColor
import java.time.Instant
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PredictionDetailBottomSheet(
    item: DeckCardItem,
    source: SourceDto?,
    relaySource: SourceDto?,
    onFilterBySpeaker: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val isPast = item.horizon.status == TemporalStatus.PAST
    val bannerColor = when {
        isPast && isDark -> OracleColors.PastCardSurfaceDark
        isPast -> OracleColors.PastCardSurfaceLight
        else -> parseHexColor(item.category?.colorHex)
    }
    val bannerInk = if (isPast && isDark) OracleColors.DarkInk else OracleColors.CardInk
    var sourceExpanded by remember(item.prediction.id) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp)
            ) {
                // 1. Bannière en couleur (grise si passée) : catégorie, statut, titre court
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(bannerColor)
                        .padding(20.dp)
                ) {
                    Column {
                        Text(
                            text = "${item.category?.label ?: "Observatoire"} · ${item.horizon.statusBadge}",
                            style = MaterialTheme.typography.labelLarge,
                            color = bannerInk.copy(alpha = 0.8f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.prediction.shortTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = bannerInk
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.horizon.countdownText,
                            style = MaterialTheme.typography.titleLarge,
                            color = bannerInk.copy(alpha = 0.9f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 2. Date ou fenêtre, précision, sous-catégorie (+ cote Polymarket si présente)
                val metaParts = buildList {
                    add(item.prediction.dateLabel)
                    add(OracleDateLogic.precisionLabel(item.prediction.dateType))
                    if (item.prediction.subCategory.isNotBlank()) add(item.prediction.subCategory)
                }
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                item.prediction.polymarket?.let { poly ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            val probText = if (poly.currentProbability != null) {
                                "${poly.leadingOutcome ?: poly.marketLabel ?: "Issue principale"} : ${poly.currentProbability} %"
                            } else {
                                "Cote actualisée automatiquement par le workflow Polymarket"
                            }
                            Text(
                                text = probText,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val ageLabel = formatRelativeHours(poly.updatedAt)
                            Text(
                                text = if (ageLabel != null) {
                                    "Cote relevée $ageLabel · Informatif, sans incitation à parier"
                                } else {
                                    "Donnée informative issue de l’API publique Polymarket"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 3. Titre complet et résumé
                Text(
                    text = item.prediction.fullTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = item.prediction.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                )

                // 4. Extrait & formulation d’origine en italique
                if (item.prediction.originalExcerpt.isNotBlank()) {
                    Spacer(modifier = Modifier.height(22.dp))
                    SectionTitle("Extrait & formulation d’origine")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.prediction.originalExcerpt,
                        style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 5. Conditions & nuances (si applicable)
                if (!item.prediction.conditions.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(22.dp))
                    SectionTitle("Conditions & nuances")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.prediction.conditions,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Historique des révisions (si applicable)
                if (item.prediction.revisions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    SectionTitle("Historique des révisions")
                    Spacer(modifier = Modifier.height(6.dp))
                    item.prediction.revisions.forEach { rev ->
                        Text(
                            text = "${rev.date} — ${rev.note}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }

                // 6. Référence & document source
                Spacer(modifier = Modifier.height(22.dp))
                SectionTitle("Référence & document source")
                Spacer(modifier = Modifier.height(8.dp))
                val ref = item.prediction.sourceReference
                Text(
                    text = ref.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val refMeta = listOf(ref.mediaType, ref.publishedDate, ref.chapterOrTimestamp)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (refMeta.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = refMeta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { openInCustomTab(context, ref.url) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Consulter la source d’origine")
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // 7. À propos de la source (replié par défaut)
                if (source != null) {
                    Spacer(modifier = Modifier.height(22.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { sourceExpanded = !sourceExpanded }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = source.initials,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "À propos de la source",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${source.name} · ${source.type}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Icon(
                            imageVector = if (sourceExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (sourceExpanded) "Replier" else "Déplier"
                        )
                    }

                    AnimatedVisibility(visible = sourceExpanded) {
                        Column(modifier = Modifier.padding(bottom = 14.dp)) {
                            Text(
                                text = "Langue : ${source.language} · Dernière veille : ${source.lastWatchedDate}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = source.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (source.domains.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Domaines : ${source.domains.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (source.lastWatchedSummary.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Dernière veille analysée : ${source.lastWatchedSummary}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (source.links.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    source.links.forEach { link ->
                                        OutlinedButton(
                                            onClick = { openInCustomTab(context, link.url) },
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text(link.label)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 8. Diffusé sur la chaîne relais (si applicable)
                if (relaySource != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(
                                text = "Diffusé sur la chaîne relais",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = relaySource.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Prédiction attribuée à ${item.prediction.speakerName} ; ${relaySource.name} agit comme média d’accueil.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Pied fixe : Cartes de [Intervenant] + Fermer
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        onFilterBySpeaker(item.prediction.sourceId)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = "Cartes de ${item.prediction.speakerName}",
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Fermer")
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface
    )
}

fun openInCustomTab(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        val intent = CustomTabsIntent.Builder().setShowTitle(true).build()
        intent.launchUrl(context, Uri.parse(url))
    }
}

private fun formatRelativeHours(isoString: String?): String? {
    if (isoString.isNullOrBlank()) return null
    return runCatching {
        val instant = Instant.parse(isoString)
        val hours = ChronoUnit.HOURS.between(instant, Instant.now()).coerceAtLeast(0)
        when {
            hours < 1L -> "il y a moins d’1 h"
            else -> "il y a $hours h"
        }
    }.getOrNull()
}
