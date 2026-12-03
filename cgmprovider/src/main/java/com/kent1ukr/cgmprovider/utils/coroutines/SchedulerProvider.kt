package com.kent1ukr.cgmprovider.utils.coroutines

import kotlinx.coroutines.CoroutineDispatcher

interface SchedulerProvider {
    fun io(): CoroutineDispatcher
    fun ui(): CoroutineDispatcher
    fun computation(): CoroutineDispatcher
    fun unconfined(): CoroutineDispatcher
}