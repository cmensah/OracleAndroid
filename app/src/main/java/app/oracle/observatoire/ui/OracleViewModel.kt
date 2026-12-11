package app.oracle.observatoire.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.oracle.observatoire.BuildConfig
import app.oracle.observatoire.data.local.OracleDatabase
import app.oracle.observatoire.data.local.UserPreferencesState
import app.oracle.observatoire.data.local.UserPrefsStore
import app.oracle.observatoire.data.model.CategoryDto
import app.oracle.observatoire.data.model.OracleDateLogic
import app.oracle.observatoire.data.model.PredictionDto
import app.oracle.observatoire.data.model.SourceDto
import app.oracle.observatoire.data.model.TemporalStatus
import app.oracle.observatoire.data.model.TimeFilter
import app.oracle.observatoire.data.sync.ContentSyncManager
import app.oracle.observatoire.data.sync.SyncOutcome
import app.oracle.observatoire.ui.components.DeckCardItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OracleUiState(
    val cards: List<DeckCardItem> = emptyList(),
    val currentIndex: Int = 0,
    val timeFilter: TimeFilter = TimeFilter.ALL,
    val selectedCategoryId: String? = null,
    val selectedSpeakerSourceId: String? = null,
    val searchQuery: String = "",
    val categories: List<CategoryDto> = emptyList(),
    val categoryCounts: Map<String, Int> = emptyMap(),
    val sourcesById: Map<String, SourceDto> = emptyMap(),
    val activeFilterCount: Int = 0,
    val showSwipeHint: Boolean = false,
    val newPredictionsBannerCount: Int = 0,
    val updateBannerApkUrl: String? = null,
    val schemaUpgradeRequired: Boolean = false,
    val lastSyncEpochMs: Long = 0L,
    val isSyncing: Boolean = false
)

private data class FilterQuery(
    val timeFilter: TimeFilter = TimeFilter.ALL,
    val categoryId: String? = null,
    val speakerSourceId: String? = null,
    val search: String = "",
    val currentIndex: Int = 0
)

class OracleViewModel(application: Application) : AndroidViewModel(application) {
    private val database = OracleDatabase.getInstance(application)
    private val prefsStore = UserPrefsStore(application)
    private val syncManager = ContentSyncManager(application, database, prefsStore)

    private val filterFlow = MutableStateFlow(FilterQuery())
    private val syncingFlow = MutableStateFlow(false)
    private val recentNewCountFlow = MutableStateFlow(0)

    private val categoriesFlow = database.oracleDao().observeCategories().map { entities ->
        entities.mapNotNull { runCatching { syncManager.decodeCategory(it.payloadJson) }.getOrNull() }
    }

    private val sourcesFlow = database.oracleDao().observeSources().map { entities ->
        entities.mapNotNull { runCatching { syncManager.decodeSource(it.payloadJson) }.getOrNull() }
    }

    private val predictionsFlow = database.oracleDao().observePredictions().map { entities ->
        entities.mapNotNull { runCatching { syncManager.decodePrediction(it.payloadJson) }.getOrNull() }
    }

    private val contentFlow = combine(categoriesFlow, sourcesFlow, predictionsFlow) { cats, srcs, preds ->
        Triple(cats, srcs, preds)
    }

    private val metaFlow = combine(prefsStore.stateFlow, syncingFlow, recentNewCountFlow) { prefs, syncing, recentNew ->
        Triple(prefs, syncing, recentNew)
    }

    val uiState: StateFlow<OracleUiState> = combine(
        contentFlow,
        filterFlow,
        metaFlow
    ) { (categories, sources, predictions), query, (prefs, isSyncing, recentNewCount) ->
        buildUiState(categories, sources, predictions, query, prefs, isSyncing, recentNewCount)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OracleUiState()
    )

    init {
        viewModelScope.launch {
            syncManager.ensureBundledSeed()
            triggerSync(force = false)
        }
    }

    fun triggerSync(force: Boolean) {
        if (syncingFlow.value) return
        viewModelScope.launch {
            syncingFlow.value = true
            try {
                when (val result = syncManager.syncFromRemote(force = force)) {
                    is SyncOutcome.Updated -> {
                        if (result.newPredictionsCount > 0) {
                            recentNewCountFlow.value = result.newPredictionsCount
                        }
                    }

                    else -> Unit
                }
            } finally {
                syncingFlow.value = false
            }
        }
    }

    fun selectTimeFilter(filter: TimeFilter) {
        filterFlow.value = filterFlow.value.copy(timeFilter = filter, currentIndex = 0)
    }

    fun selectCategory(categoryId: String?) {
        filterFlow.value = filterFlow.value.copy(categoryId = categoryId, currentIndex = 0)
    }

    fun filterBySpeaker(sourceId: String?) {
        filterFlow.value = filterFlow.value.copy(speakerSourceId = sourceId, currentIndex = 0)
    }

    fun updateSearch(query: String) {
        filterFlow.value = filterFlow.value.copy(search = query, currentIndex = 0)
    }

    fun resetAllFilters() {
        filterFlow.value = FilterQuery()
    }

    fun nextCard() {
        val size = uiState.value.cards.size
        if (size == 0) return
        val next = (filterFlow.value.currentIndex + 1).coerceAtMost(size - 1)
        filterFlow.value = filterFlow.value.copy(currentIndex = next)
    }

    fun previousCard() {
        val prev = (filterFlow.value.currentIndex - 1).coerceAtLeast(0)
        filterFlow.value = filterFlow.value.copy(currentIndex = prev)
    }

    fun markCardOpened(predictionId: String) {
        viewModelScope.launch {
            prefsStore.markPredictionRead(predictionId)
        }
    }

    fun dismissSwipeHint() {
        viewModelScope.launch {
            prefsStore.markSwipeHintSeen()
        }
    }

    fun dismissNewBanner() {
        recentNewCountFlow.value = 0
    }

    private fun buildUiState(
        categories: List<CategoryDto>,
        sources: List<SourceDto>,
        predictions: List<PredictionDto>,
        query: FilterQuery,
        prefs: UserPreferencesState,
        isSyncing: Boolean,
        recentNewCount: Int
    ): OracleUiState {
        val categoriesById = categories.associateBy { it.id }
        val sourcesById = sources.associateBy { it.id }
        val sortedAll = OracleDateLogic.sortPredictions(predictions)

        fun matchesSearch(pred: PredictionDto): Boolean {
            val q = query.search.trim().lowercase()
            if (q.isEmpty()) return true
            val catLabel = categoriesById[pred.categoryId]?.label.orEmpty()
            val relayName = pred.platformSourceId?.let { sourcesById[it]?.name }.orEmpty()
            val haystack = listOf(
                pred.shortTitle,
                pred.fullTitle,
                pred.summary,
                pred.speakerName,
                relayName,
                pred.dateLabel,
                pred.subCategory,
                catLabel
            ).joinToString(" ").lowercase()
            return haystack.contains(q)
        }

        fun matchesTime(status: TemporalStatus): Boolean = when (query.timeFilter) {
            TimeFilter.ALL -> true
            TimeFilter.UPCOMING -> status == TemporalStatus.ONGOING || status == TemporalStatus.UPCOMING
            TimeFilter.UNDATED -> status == TemporalStatus.UNDATED
            TimeFilter.PAST -> status == TemporalStatus.PAST
        }

        val afterTimeSearchSpeaker = sortedAll.filter { (pred, horizon) ->
            matchesTime(horizon.status) &&
                matchesSearch(pred) &&
                (query.speakerSourceId == null || pred.sourceId == query.speakerSourceId)
        }

        val countsByCat = afterTimeSearchSpeaker.groupingBy { it.first.categoryId }.eachCount()

        val filtered = afterTimeSearchSpeaker
            .filter { (pred, _) -> query.categoryId == null || pred.categoryId == query.categoryId }
            .map { (pred, horizon) ->
                DeckCardItem(
                    prediction = pred,
                    horizon = horizon,
                    category = categoriesById[pred.categoryId],
                    isNew = pred.id in prefs.newIds && pred.id !in prefs.readIds
                )
            }

        val activeFilters = listOfNotNull(
            query.categoryId,
            query.speakerSourceId,
            query.search.trim().takeIf { it.isNotEmpty() }
        ).size

        val hasNewerApk = prefs.latestRemoteAppVersionCode > BuildConfig.VERSION_CODE || prefs.schemaUpgradeRequired
        val apkUrl = prefs.latestRemoteApkUrl.ifBlank { BuildConfig.APK_DOWNLOAD_URL }.takeIf { hasNewerApk && it.isNotBlank() }

        return OracleUiState(
            cards = filtered,
            currentIndex = query.currentIndex.coerceIn(0, (filtered.size - 1).coerceAtLeast(0)),
            timeFilter = query.timeFilter,
            selectedCategoryId = query.categoryId,
            selectedSpeakerSourceId = query.speakerSourceId,
            searchQuery = query.search,
            categories = categories,
            categoryCounts = countsByCat,
            sourcesById = sourcesById,
            activeFilterCount = activeFilters,
            showSwipeHint = !prefs.hasSeenSwipeHint && filtered.size > 1,
            newPredictionsBannerCount = recentNewCount,
            updateBannerApkUrl = apkUrl,
            schemaUpgradeRequired = prefs.schemaUpgradeRequired,
            lastSyncEpochMs = prefs.lastSyncEpochMs,
            isSyncing = isSyncing
        )
    }
}
