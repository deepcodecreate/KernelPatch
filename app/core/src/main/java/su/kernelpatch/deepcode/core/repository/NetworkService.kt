package su.kernelpatch.deepcode.core.repository

import su.kernelpatch.deepcode.core.BuildConfig
import su.kernelpatch.deepcode.core.Config
import su.kernelpatch.deepcode.core.Config.Value.BETA_CHANNEL
import su.kernelpatch.deepcode.core.Config.Value.CUSTOM_CHANNEL
import su.kernelpatch.deepcode.core.Config.Value.DEBUG_CHANNEL
import su.kernelpatch.deepcode.core.Config.Value.DEFAULT_CHANNEL
import su.kernelpatch.deepcode.core.Config.Value.STABLE_CHANNEL
import su.kernelpatch.deepcode.core.Const
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.data.GithubApiServices
import su.kernelpatch.deepcode.core.data.RawUrl
import su.kernelpatch.deepcode.core.ktx.dateFormat
import su.kernelpatch.deepcode.core.model.GooglebookRecoveryJson
import su.kernelpatch.deepcode.core.model.Release
import su.kernelpatch.deepcode.core.model.ReleaseAssets
import su.kernelpatch.deepcode.core.model.UpdateInfo
import retrofit2.HttpException
import timber.log.Timber
import java.io.IOException

class NetworkService(
    private val raw: RawUrl,
    private val api: GithubApiServices,
) {
    suspend fun fetchUpdate() = safe {
        var info = when (Config.updateChannel) {
            DEFAULT_CHANNEL -> if (BuildConfig.DEBUG) fetchDebugUpdate() else fetchStableUpdate()
            STABLE_CHANNEL -> fetchStableUpdate()
            BETA_CHANNEL -> fetchBetaUpdate()
            DEBUG_CHANNEL -> fetchDebugUpdate()
            CUSTOM_CHANNEL -> fetchCustomUpdate(Config.customChannelUrl)
            else -> throw IllegalArgumentException()
        }
        if (info.versionCode < Info.env.versionCode &&
            Config.updateChannel == DEFAULT_CHANNEL &&
            !BuildConfig.DEBUG
        ) {
            Config.updateChannel = BETA_CHANNEL
            info = fetchBetaUpdate()
        }
        info
    }

    suspend fun fetchUpdate(version: Int) = safe {
        findRelease { it.versionCode == version }.asInfo()
    }

    suspend fun fetchGooglebookRecovery() = safe {
        raw.fetchGooglebookRecoveryJson(Const.Url.GOOGLEBOOK_RECOVERY_URL)
    }

    suspend fun fetchPixelFactoryImages() = safe {
        raw.fetchPixelFactoryImages(Const.Url.PIXEL_FACTORY_IMAGES_URL)
    }

    private suspend inline fun findRelease(predicate: (Release) -> Boolean): Release? {
        var page = 1
        while (true) {
            val response = api.fetchReleases(page = page)
            val releases = response.body() ?: throw HttpException(response)
            releases.removeAll { it.tag[0] != 'v' && !it.tag.startsWith("canary") }
            releases.sortByDescending { it.createdTime }
            releases.find(predicate)?.let { return it }
            if (response.headers()["link"]?.contains("rel=\"next\"", ignoreCase = true) == true) {
                page += 1
            } else {
                return null
            }
        }
    }

    private inline fun Release?.asInfo(
        selector: (ReleaseAssets) -> Boolean = {
            it.name.run { endsWith(".apk") && !contains("debug") }
        }): UpdateInfo {
        return if (this == null) UpdateInfo()
        else if (tag[0] == 'v') asPublicInfo(selector)
        else asCanaryInfo(selector)
    }

    private inline fun Release.asPublicInfo(selector: (ReleaseAssets) -> Boolean): UpdateInfo {
        val version = tag.drop(1)
        val date = dateFormat.format(createdTime)
        return UpdateInfo(
            version = version,
            versionCode = versionCode,
            link = assets.find(selector)!!.url,
            note = "## $date $name\n\n$body"
        )
    }

    private inline fun Release.asCanaryInfo(selector: (ReleaseAssets) -> Boolean): UpdateInfo {
        return UpdateInfo(
            version = name.substring(8, 16),
            versionCode = versionCode,
            link = assets.find(selector)!!.url,
            note = "## $name\n\n$body"
        )
    }

    private suspend fun fetchStableUpdate() = api.fetchLatestRelease().asInfo()

    private suspend fun fetchBetaUpdate() = findRelease { true }.asInfo()

    private suspend fun fetchDebugUpdate() =
        findRelease { true }.asInfo { it.name == "app-debug.apk" }

    private suspend fun fetchCustomUpdate(url: String): UpdateInfo {
        val info = raw.fetchUpdateJson(url).kernelpatch
        return info.let { it.copy(note = raw.fetchString(it.note)) }
    }

    private inline fun <T> safe(factory: () -> T): T? {
        return try {
            if (Info.isConnected.value == true)
                factory()
            else
                null
        } catch (e: Exception) {
            Timber.e(e)
            null
        }
    }

    private inline fun <T> wrap(factory: () -> T): T {
        return try {
            factory()
        } catch (e: HttpException) {
            throw IOException(e)
        }
    }

    suspend fun fetchFile(url: String) = wrap { raw.fetchFile(url) }
    suspend fun fetchString(url: String) = wrap { raw.fetchString(url) }
    suspend fun fetchModuleJson(url: String) = wrap { raw.fetchModuleJson(url) }
}
