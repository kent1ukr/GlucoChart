package com.kent1ukr.cgmprovider.view.main

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kent1ukr.cgmprovider.provider.model.api.request.UserLoginRequest
import com.kent1ukr.cgmprovider.provider.repository.LoginApi
import com.kent1ukr.cgmprovider.provider.repository.LoginRepository
import com.kent1ukr.cgmprovider.utils.coroutines.SchedulerProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val TAG = "MainViewModel"

class MainViewModel(private val loginRepository: LoginRepository, private val scheduler: SchedulerProvider) : ViewModel() {
    fun loginEvent(login: String, password: String){
        viewModelScope.launch {
            try{
                 val user =  withContext(scheduler.io()) {
                    loginRepository.userLogin(login,  password)
                }
               if(user?.status == 0){
                   user.data?.user?.email?.let { Log.d(TAG, it) }
               } else {

                   Log.e(TAG, user?.status.toString())
               }

            } catch ( e: Exception){
                Log.e(TAG, e.message, e.cause)
            }
        }
    }
}