package io.github.ra1nyy13.cocktailmaster.domain.device

import kotlinx.coroutines.flow.Flow

/** Наличие проверенного доступа в интернет на активной сети устройства. */
enum class ConnectivityStatus { AVAILABLE, UNAVAILABLE, UNKNOWN }

/** Наблюдает состояние подключения независимо от доступности отдельных API. */
interface ConnectivityObserver {
    /** Передаёт текущий статус и последующие изменения. Отмена освобождает наблюдение. */
    fun observeConnectivity(): Flow<ConnectivityStatus>
}
