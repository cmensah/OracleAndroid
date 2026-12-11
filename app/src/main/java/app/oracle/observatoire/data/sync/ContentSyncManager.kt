package app.oracle.observatoire.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.oracle.observatoire.BuildConfig
import app.oracle.observatoire.data.local.CategoryEntity
import app.oracle.observatoire.data.local.OracleDatabase
import app.oracle.observatoire.data.local.PredictionEntity
import app.oracle.observatoire.data.local.SourceEntity
import app.oracle.observatoire.data.local.UserPrefsStore
import app.oracle.observatoire.data.model.CategoriesEnvelope
import app.oracle.observatoire.data.model.CategoryDto
import app.oracle.observatoire.data.model.ManifestDto
import app.oracle.observatoire.data.model.PredictionDto
import app.oracle.observatoire.data.model.PredictionsEnvelope
import app.oracle.observatoire.data.model.SourceDto
import app.oracle.observatoire.data.model.SourcesEnvelope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed class SyncOutcome {
    data class Updated(val newPredictionsCount: Int) : SyncOutcome()
    data object AlreadyUpToDate : SyncOutcome()
    data object SchemaTooNew : SyncOutcome()
    data class Failed(val reason: String) : SyncOutcome()
}

class ContentSyncManager(
    private val context: Context,
    private val database: OracleDatabase,
    private val prefsStore: UserPrefsStore
) {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun ensureBundledSeed(): Unit = withContext(Dispatchers.IO) {
        val dao = database.oracleDao()
        if (dao.getPredictionCount() > 0) return@withContext

        runCatching {
            val catRaw = context.assets.open("content/categories.json").bufferedReader().use { it.readText() }
            val srcRaw = context.assets.open("content/sources.json").bufferedReader().use { it.readText() }
            val predRaw = context.assets.open("content/predictions.json").bufferedReader().use { it.readText() }
            val manifestRaw = context.assets.open("content/manifest.json").bufferedReader().use { it.readText() }

            val categories = json.decodeFromString<CategoriesEnvelope>(catRaw).categories
            val sources = json.decodeFromString<SourcesEnvelope>(srcRaw).sources
            val predictions = json.decodeFromString<PredictionsEnvelope>(predRaw).predictions
            val manifest = json.decodeFromString<ManifestDto>(manifestRaw)

            dao.replaceAllContent(
                categories = categories.map { CategoryEntity(it.id, json.encodeToString(it), it.order) },
                sources = sources.map { SourceEntity(it.id, json.encodeToString(it)) },
                predictions = predictions.map { PredictionEntity(it.id, json.encodeToString(it)) }
            )
            prefsStore.seedInitialVersionIfEmpty(manifest.contentVersion)
        }
    }

    suspend fun syncFromRemote(force: Boolean = false): SyncOutcome = withContext(Dispatchers.IO) {
        val candidateUrls = listOf(
            BuildConfig.CONTENT_BASE_URL,
            BuildConfig.FALLBACK_CONTENT_BASE_URL
        ).filter { it.isNotBlank() }.distinct()

        if (candidateUrls.isEmpty()) {
            return@withContext SyncOutcome.AlreadyUpToDate
        }

        var lastError: Throwable? = null
        for (baseUrl in candidateUrls) {
            val attempt = runCatching { syncFromBaseUrl(baseUrl, force) }
            if (attempt.isSuccess) {
                return@withContext attempt.getOrThrow()
            }
            lastError = attempt.exceptionOrNull()
        }

        SyncOutcome.Failed(lastError?.message ?: "Erreur réseau")
    }

    private suspend fun syncFromBaseUrl(baseUrl: String, force: Boolean): SyncOutcome {
        val manifestRaw = httpGetText("${baseUrl}manifest.json")
        val manifest = json.decodeFromString<ManifestDto>(manifestRaw)

        if (manifest.schemaVersion > BuildConfig.SUPPORTED_SCHEMA_VERSION) {
            prefsStore.recordSchemaUpgradeRequired(manifest.latestAppVersionCode, manifest.apkUrl)
            return SyncOutcome.SchemaTooNew
        }

        val currentPrefs = prefsStore.current()
        if (!force && manifest.contentVersion == currentPrefs.lastContentVersion && currentPrefs.lastContentVersion.isNotBlank()) {
            prefsStore.recordCheckWithoutChanges(manifest.latestAppVersionCode, manifest.apkUrl)
            return SyncOutcome.AlreadyUpToDate
        }

        val predictionsRaw = httpGetText("${baseUrl}predictions.json")
        val sourcesRaw = httpGetText("${baseUrl}sources.json")
        val categoriesRaw = httpGetText("${baseUrl}categories.json")

        // Vérification stricte des empreintes SHA-256 avant toute écriture en base
        verifyHash("predictions.json", predictionsRaw, manifest.files["predictions.json"])
        verifyHash("sources.json", sourcesRaw, manifest.files["sources.json"])
        verifyHash("categories.json", categoriesRaw, manifest.files["categories.json"])

        val categories = json.decodeFromString<CategoriesEnvelope>(categoriesRaw).categories
        val sources = json.decodeFromString<SourcesEnvelope>(sourcesRaw).sources
        val predictions = json.decodeFromString<PredictionsEnvelope>(predictionsRaw).predictions

        require(categories.isNotEmpty()) { "categories.json vide" }
        require(sources.isNotEmpty()) { "sources.json vide" }

        val dao = database.oracleDao()
        val previousIds = dao.getAllPredictionIds().toSet()
        val newlyAddedIds = predictions.map { it.id }.toSet() - previousIds

        dao.replaceAllContent(
            categories = categories.map { CategoryEntity(it.id, json.encodeToString(it), it.order) },
            sources = sources.map { SourceEntity(it.id, json.encodeToString(it)) },
            predictions = predictions.map { PredictionEntity(it.id, json.encodeToString(it)) }
        )

        prefsStore.recordSyncSuccess(
            contentVersion = manifest.contentVersion,
            newlyAddedIds = newlyAddedIds,
            latestAppVersionCode = manifest.latestAppVersionCode,
            apkUrl = manifest.apkUrl
        )
        return SyncOutcome.Updated(newlyAddedIds.size)
    }

    private fun verifyHash(fileName: String, content: String, expectedSha256: String?) {
        if (expectedSha256.isNullOrBlank()) return
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(content.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        if (!digest.equals(expectedSha256, ignoreCase = true)) {
            throw IllegalStateException("Empreinte SHA-256 invalide pour $fileName")
        }
    }

    private fun httpGetText(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            useCaches = false
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code sur $urlString")
            }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun decodeCategory(raw: String): CategoryDto = json.decodeFromString(raw)
    fun decodeSource(raw: String): SourceDto = json.decodeFromString(raw)
    fun decodePrediction(raw: String): PredictionDto = json.decodeFromString(raw)

    companion object {
        private const val WORK_NAME = "oracle_periodic_content_sync"

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<OracleSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

class OracleSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val db = OracleDatabase.getInstance(applicationContext)
        val prefs = UserPrefsStore(applicationContext)
        val manager = ContentSyncManager(applicationContext, db, prefs)
        manager.ensureBundledSeed()
        return when (manager.syncFromRemote(force = false)) {
            is SyncOutcome.Failed -> Result.retry()
            else -> Result.success()
        }
    }
}
