package su.kernelpatch.deepcode.core.di

import android.annotation.SuppressLint
import android.content.Context
import android.text.method.LinkMovementMethod
import androidx.room.Room
import su.kernelpatch.deepcode.core.AppContext
import su.kernelpatch.deepcode.core.Const
import su.kernelpatch.deepcode.core.data.SuLogDatabase
import su.kernelpatch.deepcode.core.data.kernelpatchdb.PolicyDao
import su.kernelpatch.deepcode.core.data.kernelpatchdb.SettingsDao
import su.kernelpatch.deepcode.core.repository.FirmwareCrawler
import su.kernelpatch.deepcode.core.repository.LogRepository
import su.kernelpatch.deepcode.core.repository.NetworkService
import io.noties.markwon.Markwon
import io.noties.markwon.utils.NoCopySpannableFactory

@SuppressLint("StaticFieldLeak")
object ServiceLocator {

    val deContext by lazy { AppContext.createDeviceProtectedStorageContext() }

    val policyDB = PolicyDao()
    val settingsDB = SettingsDao()
    val sulogDB by lazy { createSuLogDatabase(deContext).suLogDao() }
    val logRepo by lazy { LogRepository(sulogDB) }

    val okhttp by lazy { createOkHttpClient(AppContext) }
    val retrofit by lazy { createRetrofit(okhttp) }
    val markwon by lazy { createMarkwon(AppContext) }
    val networkService by lazy {
        NetworkService(
            createApiService(retrofit, Const.Url.INVALID_URL),
            createApiService(retrofit, Const.Url.GITHUB_API_URL),
        )
    }
    val firmwareCrawler by lazy { FirmwareCrawler(networkService) }
}

private fun createSuLogDatabase(context: Context) =
    Room.databaseBuilder(context, SuLogDatabase::class.java, "sulogs.db")
        .addMigrations(SuLogDatabase.MIGRATION_1_2)
        .fallbackToDestructiveMigration(true)
        .build()

private fun createMarkwon(context: Context) =
    Markwon.builder(context).textSetter { textView, spanned, bufferType, onComplete ->
        textView.apply {
            movementMethod = LinkMovementMethod.getInstance()
            setSpannableFactory(NoCopySpannableFactory.getInstance())
            setText(spanned, bufferType)
            onComplete.run()
        }
    }.build()
