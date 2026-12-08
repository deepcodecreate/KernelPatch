package su.kernelpatch.deepcode.ui.component

import android.content.Context
import android.content.pm.PackageManager.MATCH_UNINSTALLED_PACKAGES
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

object AppIconCache {
    private const val ICON_DP = 48

    private val cache = LruCache<String, ImageBitmap>(384)
    private val gate = Semaphore(3)

    fun peek(packageName: String): ImageBitmap? = cache[packageName]

    fun loadBlocking(context: Context, packageName: String): ImageBitmap {
        cache[packageName]?.let { return it }
        val pm = context.packageManager
        val px = (ICON_DP * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
        val drawable = runCatching {
            pm.getPackageInfo(packageName, MATCH_UNINSTALLED_PACKAGES).applicationInfo?.loadIcon(pm)
        }.getOrNull() ?: pm.defaultActivityIcon
        val bitmap = runCatching { drawable.toBitmap(px, px).asImageBitmap() }
            .getOrElse { pm.defaultActivityIcon.toBitmap(px, px).asImageBitmap() }
        cache.put(packageName, bitmap)
        return bitmap
    }

    suspend fun load(context: Context, packageName: String): ImageBitmap {
        peek(packageName)?.let { return it }
        return gate.withPermit {
            withContext(Dispatchers.IO) { loadBlocking(context.applicationContext, packageName) }
        }
    }

    suspend fun prefetch(context: Context, packageNames: Collection<String>) {
        withContext(Dispatchers.IO) {
            for (name in packageNames) {
                if (peek(name) == null) loadBlocking(context.applicationContext, name)
            }
        }
    }
}

@Composable
fun AppIcon(
    packageName: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    var bitmap by remember(packageName) { mutableStateOf(AppIconCache.peek(packageName)) }
    LaunchedEffect(packageName) {
        if (bitmap == null) bitmap = AppIconCache.load(context, packageName)
    }
    val icon = bitmap
    if (icon == null) {
        Box(modifier = modifier)
    } else {
        Image(
            bitmap = icon,
            contentDescription = contentDescription,
            modifier = modifier,
        )
    }
}
