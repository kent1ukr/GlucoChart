package com.kent1ukr.cgmprovider.utils.coroutines

import kotlinx.coroutines.Dispatchers

class ApplicationSchedulerProvider: SchedulerProvider {

    override fun io() = Dispatchers.IO

    override fun ui() = Dispatchers.Main

    override fun computation() = Dispatchers.Default

    override fun unconfined() = Dispatchers.Unconfined
}