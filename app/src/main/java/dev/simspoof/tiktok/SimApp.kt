package dev.simspoof.tiktok

import android.app.Application
import androidx.lifecycle.MutableLiveData
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

class SimApp : Application(), XposedServiceHelper.OnServiceListener {
    val connection = MutableLiveData<XposedService?>()
    override fun onCreate() {
        super.onCreate()
        XposedServiceHelper.registerListener(this)
    }
    override fun onServiceBind(service: XposedService) = connection.postValue(service)
    override fun onServiceDied(service: XposedService) = connection.postValue(null)
}
