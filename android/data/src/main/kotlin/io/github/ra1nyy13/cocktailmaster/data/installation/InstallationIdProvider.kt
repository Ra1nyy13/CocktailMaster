package io.github.ra1nyy13.cocktailmaster.data.installation

import android.content.Context
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import java.io.IOException

internal fun interface InstallationIdProvider {
    // Вызывается в рабочем потоке OkHttp, так как первая запись синхронная.
    fun getInstallationId(): String
}

internal class InstallationIdWriteException : IOException()

internal class InstallationIdStore(
    private val read: () -> String?,
    private val write: (String) -> Boolean,
) {
    private var unconfirmed: String? = null

    fun getOrCreate(generate: () -> String): String =
        synchronized(this) {
            val existing = if (unconfirmed == null) read() else null
            val valid = existing?.let(InternalId::canonical)
            if (valid != null && valid == existing) return@synchronized valid

            // После неудачного commit SharedPreferences может уже вернуть значение из памяти.
            val id = unconfirmed ?: valid ?: requireNotNull(InternalId.canonical(generate()))
            unconfirmed = id
            if (!write(id)) throw InstallationIdWriteException()
            unconfirmed = null
            id
        }
}

internal class PersistentInstallationIdProvider(
    private val store: InstallationIdStore,
    private val generate: () -> String = InternalId::generate,
) : InstallationIdProvider {
    override fun getInstallationId(): String = store.getOrCreate(generate)
}

internal fun installationIdProvider(context: Context): InstallationIdProvider {
    val preferences = context.applicationContext.getSharedPreferences("cocktailmaster_installation", Context.MODE_PRIVATE)
    val key = "installation_id"
    val store =
        InstallationIdStore(
            read = { preferences.all[key] as? String },
            write = { preferences.edit().putString(key, it).commit() },
        )
    return PersistentInstallationIdProvider(store)
}
