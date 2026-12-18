package xyz.crazyh.kscale3.data.repository

import app.cash.sqldelight.coroutines.asFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import xyz.crazyh.kscale3.data.db.KScale3Database
import xyz.crazyh.kscale3.domain.LanguageSetting
import xyz.crazyh.kscale3.domain.ThemeSettings

/** [AppSettingsRepository] 的 SQLDelight 实装（`app_setting` 表）。 */
class SqlAppSettingsRepository(
    private val db: KScale3Database,
) : AppSettingsRepository {

    private val queries get() = db.app_settingQueries

    override fun observeLanguage(): Flow<LanguageSetting> =
        queries.selectValue(KEY_LANGUAGE)
            .asFlow()
            .map { query -> LanguageSetting.fromStorage(query.executeAsOneOrNull()) }

    override suspend fun setLanguage(setting: LanguageSetting) {
        queries.upsert(KEY_LANGUAGE, setting.storageValue)
    }

    override fun observeTheme(): Flow<ThemeSettings> =
        queries.selectValue(KEY_THEME).asFlow().map { query ->
            val stored = query.executeAsOneOrNull() ?: return@map ThemeSettings()
            try {
                themeJson.decodeFromString<ThemeSettings>(stored)
            } catch (_: SerializationException) {
                ThemeSettings()
            }
        }

    override suspend fun setTheme(settings: ThemeSettings) {
        queries.upsert(KEY_THEME, themeJson.encodeToString(settings))
    }

    private companion object {
        const val KEY_LANGUAGE: String = "language"
        const val KEY_THEME = "theme"
        val themeJson = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    }
}
