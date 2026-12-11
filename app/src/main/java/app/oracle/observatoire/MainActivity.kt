package app.oracle.observatoire

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.oracle.observatoire.data.model.TimeFilter
import app.oracle.observatoire.ui.OracleUiState
import app.oracle.observatoire.ui.OracleViewModel
import app.oracle.observatoire.ui.components.DeckCardItem
import app.oracle.observatoire.ui.components.FilterBottomSheet
import app.oracle.observatoire.ui.components.PredictionCardStack
import app.oracle.observatoire.ui.components.PredictionDetailBottomSheet
import app.oracle.observatoire.ui.components.openInCustomTab
import app.oracle.observatoire.ui.theme.OracleTheme

class MainActivity : ComponentActivity() {
    private val viewModel: OracleViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Vérification silencieuse au retour au premier plan
        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.triggerSync(force = false)
                }
            }
        )

        setContent {
            OracleTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                OracleMainScreen(
                    state = state,
                    onResetAll = viewModel::resetAllFilters,
                    onSelectTimeFilter = viewModel::selectTimeFilter,
                    onNext = viewModel::nextCard,
                    onPrevious = viewModel::previousCard,
                    onCardOpened = viewModel::markCardOpened,
                    onDismissSwipeHint = viewModel::dismissSwipeHint,
                    onDismissNewBanner = viewModel::dismissNewBanner,
                    onSearchChange = viewModel::updateSearch,
                    onSelectCategory = viewModel::selectCategory,
                    onFilterBySpeaker = viewModel::filterBySpeaker,
                    onRefreshNow = { viewModel.triggerSync(force = true) }
                )
            }
        }
    }
}

@Composable
private fun OracleMainScreen(
    state: OracleUiState,
    onResetAll: () -> Unit,
    onSelectTimeFilter: (TimeFilter) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCardOpened: (String) -> Unit,
    onDismissSwipeHint: () -> Unit,
    onDismissNewBanner: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onFilterBySpeaker: (String?) -> Unit,
    onRefreshNow: () -> Unit
) {
    val context = LocalContext.current
    var showFilters by remember { mutableStateOf(false) }
    var selectedDetailCard by remember { mutableStateOf<DeckCardItem?>(null) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Barre supérieure : ORACLE à gauche (réinitialise) + Filtres à droite
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onResetAll)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "ORACLE",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { showFilters = true }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.activeFilterCount > 0) "Filtres (${state.activeFilterCount})" else "Filtres",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Sélecteur segmenté : Toutes, À venir, Sans date, Passées
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TimeFilter.entries.forEach { filter ->
                    val selected = state.timeFilter == filter
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable { onSelectTimeFilter(filter) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Bandeau discret : nouvelle version APK disponible
            state.updateBannerApkUrl?.let { apkUrl ->
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { openInCustomTab(context, apkUrl) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.schemaUpgradeRequired) {
                            "Mise à jour ORACLE requise pour le nouveau format"
                        } else {
                            "Nouvelle version disponible"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Télécharger",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Pastille : X nouvelles prédictions après synchronisation
            if (state.newPredictionsBannerCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onDismissNewBanner)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val count = state.newPredictionsBannerCount
                    Text(
                        text = if (count == 1) "1 nouvelle prédiction" else "$count nouvelles prédictions",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            // Scène centrale : grande carte active + 2 cartes visibles derrière
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 26.dp),
                contentAlignment = Alignment.Center
            ) {
                if (state.cards.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = "Aucune prédiction pour ces critères",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onResetAll,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Réinitialiser les filtres")
                        }
                    }
                } else {
                    PredictionCardStack(
                        cards = state.cards,
                        currentIndex = state.currentIndex,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onCardClick = { card ->
                            onCardOpened(card.prediction.id)
                            selectedDetailCard = card
                        },
                        onFirstInteraction = onDismissSwipeHint,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Indication unique du geste au premier lancement + boutons discrets Précédent / Suivant
            if (state.showSwipeHint) {
                Text(
                    text = "Glissez la carte à gauche ou à droite · Touchez pour lire",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (state.cards.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            onDismissSwipeHint()
                            onPrevious()
                        },
                        enabled = state.currentIndex > 0,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Prédiction précédente"
                        )
                    }

                    if (state.selectedSpeakerSourceId != null) {
                        val speakerName = state.sourcesById[state.selectedSpeakerSourceId]?.name ?: "Intervenant"
                        TextButton(onClick = { onFilterBySpeaker(null) }) {
                            Text("$speakerName ×", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    IconButton(
                        onClick = {
                            onDismissSwipeHint()
                            onNext()
                        },
                        enabled = state.currentIndex < state.cards.lastIndex,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Prédiction suivante"
                        )
                    }
                }
            }
        }
    }

    if (showFilters) {
        FilterBottomSheet(
            searchQuery = state.searchQuery,
            selectedCategoryId = state.selectedCategoryId,
            selectedSpeakerName = state.selectedSpeakerSourceId?.let { state.sourcesById[it]?.name },
            categories = state.categories,
            categoryCounts = state.categoryCounts,
            lastSyncEpochMs = state.lastSyncEpochMs,
            isSyncing = state.isSyncing,
            sourceCount = state.sourcesById.size,
            onSearchChange = onSearchChange,
            onSelectCategory = onSelectCategory,
            onResetAll = onResetAll,
            onRefreshNow = onRefreshNow,
            onDismiss = { showFilters = false }
        )
    }

    selectedDetailCard?.let { card ->
        PredictionDetailBottomSheet(
            item = card,
            source = state.sourcesById[card.prediction.sourceId],
            relaySource = card.prediction.platformSourceId?.let { state.sourcesById[it] },
            onFilterBySpeaker = { sourceId -> onFilterBySpeaker(sourceId) },
            onDismiss = { selectedDetailCard = null }
        )
    }
}
