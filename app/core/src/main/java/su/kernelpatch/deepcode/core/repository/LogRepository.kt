package su.kernelpatch.deepcode.core.repository

import su.kernelpatch.deepcode.core.Const
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.data.SuLogDao
import su.kernelpatch.deepcode.core.ktx.await
import su.kernelpatch.deepcode.core.model.su.SuLog
import com.topjohnwu.superuser.Shell

class LogRepository(
    private val logDao: SuLogDao
) {

    suspend fun fetchSuLogs() = logDao.fetchAll()

    suspend fun fetchKernelPatchLogs(): String {
        val list = object : AbstractMutableList<String>() {
            val buf = StringBuilder()
            override val size get() = 0
            override fun get(index: Int): String = ""
            override fun removeAt(index: Int): String = ""
            override fun set(index: Int, element: String): String = ""
            override fun add(index: Int, element: String) {
                if (element.isNotEmpty()) {
                    buf.append(element)
                    buf.append('\n')
                }
            }
        }
        if (Info.env.isActive) {
            Shell.cmd("cat ${Const.KERNELPATCH_LOG} || logcat -d -s Magisk").to(list).await()
        } else {
            Shell.cmd("logcat -d").to(list).await()
        }
        return list.buf.toString()
    }

    suspend fun clearLogs() = logDao.deleteAll()

    fun clearKernelPatchLogs(cb: (Shell.Result) -> Unit) =
        Shell.cmd("echo -n > ${Const.KERNELPATCH_LOG}").submit(cb)

    suspend fun insert(log: SuLog) = logDao.insert(log)

}
