package com.veyo.nav.domain.port

import com.veyo.nav.domain.model.DriverLogbook

interface IDriverLogbookRepository {
    fun load(): DriverLogbook
    fun save(logbook: DriverLogbook)
}
