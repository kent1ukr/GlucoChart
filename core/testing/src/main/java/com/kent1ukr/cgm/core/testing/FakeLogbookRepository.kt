package com.kent1ukr.cgm.core.testing

import com.kent1ukr.cgm.core.data.repository.LogbookRepository
import com.kent1ukr.cgm.core.data.repository.LogbookResult
import com.kent1ukr.cgm.core.domain.model.LogbookEntry

class FakeLogbookRepository(var result: LogbookResult = LogbookResult.Loaded(emptyList())) : LogbookRepository {
    var checks = 0
    override suspend fun load(): LogbookResult = result
    override suspend fun checkForNewEntries(): List<LogbookEntry> {
        checks++
        return emptyList()
    }
}
