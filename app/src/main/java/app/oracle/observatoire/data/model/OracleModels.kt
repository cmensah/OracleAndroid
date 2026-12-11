package app.oracle.observatoire.data.model

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Serializable
data class CategoriesEnvelope(
    val schemaVersion: Int = 1,
    val categories: List<CategoryDto> = emptyList()
)

@Serializable
data class CategoryDto(
    val id: String,
    val label: String,
    val shortLabel: String = label,
    val colorHex: String = "#D9D6E0",
    val textColorHex: String = "#17151F",
    val illustrationKey: String = "default",
    val order: Int = 99
)

@Serializable
data class SourcesEnvelope(
    val schemaVersion: Int = 1,
    val sources: List<SourceDto> = emptyList()
)

@Serializable
data class SourceLinkDto(
    val label: String,
    val url: String
)

@Serializable
data class SourceDto(
    val id: String,
    val name: String,
    val initials: String = "OR",
    val type: String = "Source",
    val priority: String = "MEDIUM",
    val language: String = "Anglais",
    val lastWatchedDate: String = "",
    val lastWatchedSummary: String = "",
    val bio: String = "",
    val domains: List<String> = emptyList(),
    val links: List<SourceLinkDto> = emptyList()
)

@Serializable
data class SourceReferenceDto(
    val title: String,
    val mediaType: String = "Source",
    val publishedDate: String = "",
    val chapterOrTimestamp: String = "",
    val url: String
)

@Serializable
data class PolymarketHistoryPointDto(
    val recordedAt: String,
    val probability: Double,
    val leadingOutcome: String? = null
)

@Serializable
data class PolymarketInfoDto(
    val slug: String? = null,
    val searchQuery: String? = null,
    val marketLabel: String? = null,
    val currentProbability: Double? = null,
    val leadingOutcome: String? = null,
    val updatedAt: String? = null,
    val history: List<PolymarketHistoryPointDto> = emptyList()
)

@Serializable
data class RevisionDto(
    val date: String,
    val note: String
)

@Serializable
data class PredictionsEnvelope(
    val schemaVersion: Int = 1,
    val contentVersion: String = "",
    val totalCount: Int = 0,
    val predictions: List<PredictionDto> = emptyList()
)

@Serializable
data class PredictionDto(
    val id: String,
    val shortTitle: String,
    val fullTitle: String,
    val summary: String,
    val originalExcerpt: String = "",
    val conditions: String? = null,
    val speakerName: String,
    val sourceId: String,
    val platformSourceId: String? = null,
    val sourceReference: SourceReferenceDto,
    val categoryId: String,
    val subCategory: String = "",
    val dateType: String = "UNSPECIFIED",
    val targetDate: String? = null,
    val windowStart: String? = null,
    val windowEnd: String? = null,
    val dateLabel: String = "Horizon ouvert",
    val imageUrl: String? = null,
    val polymarket: PolymarketInfoDto? = null,
    val revisions: List<RevisionDto> = emptyList()
)

@Serializable
data class ManifestDto(
    val schemaVersion: Int = 1,
    val contentVersion: String,
    val files: Map<String, String> = emptyMap(),
    val latestAppVersionCode: Int = 1,
    val apkUrl: String = ""
)

enum class TemporalStatus {
    ONGOING,
    UPCOMING,
    UNDATED,
    PAST
}

enum class TimeFilter(val label: String) {
    ALL("Toutes"),
    UPCOMING("À venir"),
    UNDATED("Sans date"),
    PAST("Passées")
}

data class ComputedHorizon(
    val status: TemporalStatus,
    val countdownText: String,
    val statusBadge: String,
    val sortAnchorEpochDay: Long
)

object OracleDateLogic {
    private fun parseDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()
    }

    fun computeHorizon(prediction: PredictionDto, today: LocalDate = LocalDate.now()): ComputedHorizon {
        if (prediction.dateType == "UNSPECIFIED") {
            return ComputedHorizon(
                status = TemporalStatus.UNDATED,
                countdownText = "Horizon ouvert",
                statusBadge = "Sans date",
                sortAnchorEpochDay = Long.MAX_VALUE / 2
            )
        }

        val target = parseDate(prediction.targetDate)
        val start = parseDate(prediction.windowStart) ?: target
        val end = parseDate(prediction.windowEnd) ?: target ?: start

        if (start == null && end == null) {
            return ComputedHorizon(
                status = TemporalStatus.UNDATED,
                countdownText = "Horizon ouvert",
                statusBadge = "Sans date",
                sortAnchorEpochDay = Long.MAX_VALUE / 2
            )
        }

        val effectiveStart = start ?: end!!
        val effectiveEnd = end ?: start!!

        if (effectiveEnd.isBefore(today)) {
            return ComputedHorizon(
                status = TemporalStatus.PAST,
                countdownText = formatElapsed(effectiveEnd, today),
                statusBadge = "Passée",
                sortAnchorEpochDay = effectiveEnd.toEpochDay()
            )
        }

        if (!effectiveStart.isAfter(today) && !effectiveEnd.isBefore(today)) {
            return ComputedHorizon(
                status = TemporalStatus.ONGOING,
                countdownText = "En cours",
                statusBadge = "En cours",
                sortAnchorEpochDay = effectiveEnd.toEpochDay()
            )
        }

        val anchor = target?.takeIf { !it.isBefore(today) } ?: effectiveStart
        return ComputedHorizon(
            status = TemporalStatus.UPCOMING,
            countdownText = formatRemaining(today, anchor),
            statusBadge = "À venir",
            sortAnchorEpochDay = anchor.toEpochDay()
        )
    }

    private fun formatRemaining(from: LocalDate, to: LocalDate): String {
        val days = ChronoUnit.DAYS.between(from, to).coerceAtLeast(0)
        return when {
            days == 0L -> "Aujourd’hui"
            days == 1L -> "1 jour"
            days < 60L -> "$days jours"
            days < 540L -> {
                val months = ChronoUnit.MONTHS.between(from, to).coerceAtLeast(2)
                if (days < 365L) "$days jours" else "$months mois"
            }
            else -> {
                val years = (days / 365.25).toInt().coerceAtLeast(2)
                "$years ans"
            }
        }
    }

    private fun formatElapsed(pastDate: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(pastDate, today).coerceAtLeast(1)
        return when {
            days == 1L -> "Il y a 1 jour"
            days < 60L -> "Il y a $days jours"
            days < 365L -> {
                val months = ChronoUnit.MONTHS.between(pastDate, today).coerceAtLeast(2)
                "Il y a $months mois"
            }
            else -> {
                val years = (days / 365.25).toInt().coerceAtLeast(1)
                if (years == 1) "Il y a 1 an" else "Il y a $years ans"
            }
        }
    }

    fun sortPredictions(
        items: List<PredictionDto>,
        today: LocalDate = LocalDate.now()
    ): List<Pair<PredictionDto, ComputedHorizon>> {
        val computed = items.map { it to computeHorizon(it, today) }
        return computed.sortedWith(
            compareBy<Pair<PredictionDto, ComputedHorizon>> { (_, h) ->
                when (h.status) {
                    TemporalStatus.ONGOING -> 0
                    TemporalStatus.UPCOMING -> 1
                    TemporalStatus.UNDATED -> 2
                    TemporalStatus.PAST -> 3
                }
            }.thenBy { (_, h) ->
                when (h.status) {
                    TemporalStatus.PAST -> -h.sortAnchorEpochDay // Passées : la plus récente d’abord
                    else -> h.sortAnchorEpochDay // En cours & À venir : la plus proche d’abord
                }
            }.thenBy { (p, _) -> p.shortTitle }
        )
    }

    fun precisionLabel(dateType: String): String = when (dateType) {
        "DATE_ANNOUNCED" -> "Date annoncée"
        "AI_ESTIMATE" -> "Horizon estimé"
        else -> "Sans date fixe"
    }
}
