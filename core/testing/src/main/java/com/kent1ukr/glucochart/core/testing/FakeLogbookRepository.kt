package com.kent1ukr.glucochart.core.testing

import com.kent1ukr.glucochart.core.data.repository.LogbookRepository
import com.kent1ukr.glucochart.core.data.repository.LogbookResult
import com.kent1ukr.glucochart.core.domain.model.LogbookEntry

class FakeLogbookRepository(var result: LogbookResult = LogbookResult.Loaded(emptyList())) : LogbookRepository {
    var checks = 0
    override suspend fun load(): LogbookResult = result
    override suspend fun checkForNewEntries(): List<LogbookEntry> {
        checks++
        return emptyList()
    }
}
