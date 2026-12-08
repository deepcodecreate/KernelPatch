package su.kernelpatch.deepcode.ui.flash

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import su.kernelpatch.deepcode.core.Const
import su.kernelpatch.deepcode.core.cmp
import su.kernelpatch.deepcode.ui.MainActivity
import java.util.UUID

object FlashUtils {

    const val INTENT_FLASH = "su.kernelpatch.deepcode.intent.FLASH"
    const val EXTRA_FLASH_ACTION = "flash_action"
    const val EXTRA_FLASH_URI = "flash_uri"
    private const val EXTRA_FLASH_TOKEN = "flash_token"

    private val token = UUID.randomUUID().toString()

    fun isTrusted(intent: Intent) = intent.getStringExtra(EXTRA_FLASH_TOKEN) == token

    fun installIntent(context: Context, file: Uri, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            component = MainActivity::class.java.cmp(context.packageName)
            action = INTENT_FLASH
            putExtra(EXTRA_FLASH_ACTION, Const.Value.FLASH_ZIP)
            putExtra(EXTRA_FLASH_URI, file.toString())
            putExtra(EXTRA_FLASH_TOKEN, token)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_ONE_SHOT
        )
    }
}
