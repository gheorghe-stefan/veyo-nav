package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.NavigationSessionSnapshot

/**
 * Port for atomic, crash-resilient persistence of the active navigation session.
 */
interface ISessionRepository {
    suspend fun load(): NavigationSessionSnapshot?

    suspend fun save(snapshot: NavigationSessionSnapshot)

    suspend fun clear()
}
