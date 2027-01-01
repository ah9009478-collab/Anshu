package com.example.data.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ConnectivityMonitor(context: Context) {
  private val connectivityManager =
    context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

  private val _isOnline = MutableStateFlow(checkCurrentlyOnline())
  val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

  private var callback: ConnectivityManager.NetworkCallback? = null

  fun start() {
    val cm = connectivityManager ?: return
    if (callback != null) return
    val networkCallback = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        _isOnline.value = checkCurrentlyOnline()
      }

      override fun onLost(network: Network) {
        _isOnline.value = checkCurrentlyOnline()
      }

      override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
        _isOnline.value = checkCurrentlyOnline()
      }
    }
    callback = networkCallback
    val request = NetworkRequest.Builder()
      .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      .build()
    runCatching {
      cm.registerNetworkCallback(request, networkCallback)
    }
  }

  fun stop() {
    val cm = connectivityManager ?: return
    callback?.let {
      runCatching { cm.unregisterNetworkCallback(it) }
    }
    callback = null
  }

  fun refresh(): Boolean {
    val online = checkCurrentlyOnline()
    _isOnline.value = online
    return online
  }

  private fun checkCurrentlyOnline(): Boolean {
    val cm = connectivityManager ?: return false
    val active = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }
}
