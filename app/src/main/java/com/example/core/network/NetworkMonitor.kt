package com.example.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface NetworkMonitor {
  val isOnline: StateFlow<Boolean>
}

class AndroidNetworkMonitor(context: Context) : NetworkMonitor {
  private val connectivityManager =
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

  private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
  override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

  private val callback = object : ConnectivityManager.NetworkCallback() {
    override fun onAvailable(network: Network) {
      _isOnline.value = checkCurrentConnectivity()
    }

    override fun onLost(network: Network) {
      _isOnline.value = checkCurrentConnectivity()
    }

    override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
      _isOnline.value = hasUsableInternet(capabilities)
    }
  }

  init {
    try {
      val request = NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .build()
      connectivityManager.registerNetworkCallback(request, callback)
    } catch (_: Exception) {
      _isOnline.value = checkCurrentConnectivity()
    }
  }

  private fun checkCurrentConnectivity(): Boolean {
    return try {
      val activeNetwork = connectivityManager.activeNetwork ?: return false
      val caps = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
      hasUsableInternet(caps)
    } catch (_: Exception) {
      false
    }
  }

  private fun hasUsableInternet(capabilities: NetworkCapabilities): Boolean {
    val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    return hasInternet && isValidated
  }
}
