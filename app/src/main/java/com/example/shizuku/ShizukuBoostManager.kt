package com.example.shizuku

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import com.example.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

enum class ForceStopMethod {
  SHIZUKU_USER_SERVICE,
  SHIZUKU_BINDER,
  ACTIVITY_MANAGER_FALLBACK,
  SKIPPED_WHITELIST,
  FAILED,
}

data class ForceStopResult(
  val packageName: String,
  val success: Boolean,
  val method: ForceStopMethod,
)

data class BatchForceStopResult(
  val totalTargeted: Int,
  val forceStoppedViaShizuku: Int,
  val trimmedViaFallback: Int,
  val skippedWhitelisted: Int,
  val failedCount: Int,
  val usedShizuku: Boolean,
) {
  val stoppedOrTrimmedTotal: Int
    get() = forceStoppedViaShizuku + trimmedViaFallback
}

data class ShizukuStatus(
  val isInstalled: Boolean = false,
  val isBinderAlive: Boolean = false,
  val hasPermission: Boolean = false,
  val isUserServiceConnected: Boolean = false,
) {
  val isReady: Boolean
    get() = isBinderAlive && hasPermission

  val statusLabel: String
    get() = when {
      isReady && isUserServiceConnected -> "Shizuku Active (Force-Stop Ready)"
      isReady -> "Shizuku Authorized (Ready)"
      isBinderAlive -> "Shizuku Running · Permission Needed"
      isInstalled -> "Shizuku Installed · Start Service in Shizuku"
      else -> "Shizuku Not Installed (Using Fallback)"
    }
}

/**
 * Standalone, decoupled Shizuku manager for non-root `am force-stop <package_name>` execution,
 * with automatic fallback to `ActivityManager.killBackgroundProcesses` and whitelist protection.
 */
class ShizukuBoostManager(
  private val context: Context,
  val whitelistManager: BoostWhitelistManager = BoostWhitelistManager(context),
) {

  private val _status = MutableStateFlow(computeStatus())
  val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

  @Volatile
  private var remoteService: IShizukuBoostService? = null

  @Volatile
  private var pendingBindDeferred: CompletableDeferred<IShizukuBoostService?>? = null

  private var listenersRegistered = false

  private val userServiceArgs by lazy {
    Shizuku.UserServiceArgs(ComponentName(context, ShizukuForceStopService::class.java))
      .daemon(false)
      .processNameSuffix("shizuku_boost")
      .debuggable(BuildConfig.DEBUG)
      .version(USER_SERVICE_VERSION)
  }

  private val serviceConnection = object : ServiceConnection {
    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
      val service = if (binder != null && binder.pingBinder()) {
        IShizukuBoostService.Stub.asInterface(binder)
      } else {
        null
      }
      remoteService = service
      pendingBindDeferred?.complete(service)
      pendingBindDeferred = null
      refreshStatus()
    }

    override fun onServiceDisconnected(name: ComponentName?) {
      remoteService = null
      pendingBindDeferred?.complete(null)
      pendingBindDeferred = null
      refreshStatus()
    }
  }

  private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
    refreshStatus()
  }

  private val binderDeadListener = Shizuku.OnBinderDeadListener {
    remoteService = null
    refreshStatus()
  }

  private val permissionResultListener =
    Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
      if (requestCode == REQUEST_CODE_SHIZUKU) {
        refreshStatus()
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
          bindUserServiceIfReady()
        }
      }
    }

  fun startListening() {
    if (listenersRegistered) return
    listenersRegistered = true
    runCatching {
      Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
      Shizuku.addBinderDeadListener(binderDeadListener)
      Shizuku.addRequestPermissionResultListener(permissionResultListener)
    }
    refreshStatus()
  }

  fun stopListening() {
    if (!listenersRegistered) return
    listenersRegistered = false
    runCatching {
      Shizuku.removeBinderReceivedListener(binderReceivedListener)
      Shizuku.removeBinderDeadListener(binderDeadListener)
      Shizuku.removeRequestPermissionResultListener(permissionResultListener)
    }
    unbindUserService()
  }

  fun refreshStatus(): ShizukuStatus {
    val updated = computeStatus()
    _status.value = updated
    return updated
  }

  fun isShizukuInstalled(): Boolean {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(
          SHIZUKU_MANAGER_PACKAGE,
          PackageManager.PackageInfoFlags.of(0L),
        )
      } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(SHIZUKU_MANAGER_PACKAGE, 0)
      }
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun isShizukuAvailable(): Boolean {
    return try {
      Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
      false
    }
  }

  fun requestShizukuPermission(): Boolean {
    return try {
      if (!Shizuku.pingBinder()) return false
      if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
        refreshStatus()
        return true
      }
      if (!Shizuku.shouldShowRequestPermissionRationale()) {
        Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
      } else {
        Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
      }
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun openShizukuApp(): Boolean {
    val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_MANAGER_PACKAGE)
      ?: return false
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }

  fun bindUserServiceIfReady() {
    if (!isShizukuAvailable() || remoteService != null) return
    runCatching {
      Shizuku.bindUserService(userServiceArgs, serviceConnection)
    }
  }

  fun unbindUserService() {
    runCatching {
      if (remoteService != null && Shizuku.pingBinder()) {
        Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
      }
    }
    remoteService = null
    refreshStatus()
  }

  /**
   * Attempts `am force-stop <packageName>` via Shizuku if permitted and not whitelisted;
   * automatically falls back to `ActivityManager.killBackgroundProcesses` otherwise.
   */
  suspend fun forceStopPackage(
    packageName: String,
    extraProtectedPackages: Set<String> = emptySet(),
  ): ForceStopResult = withContext(Dispatchers.IO) {
    if (packageName == context.packageName || packageName == SHIZUKU_MANAGER_PACKAGE) {
      return@withContext ForceStopResult(packageName, false, ForceStopMethod.SKIPPED_WHITELIST)
    }
    val whitelisted = whitelistManager.getWhitelistedPackages() + extraProtectedPackages
    if (packageName in whitelisted) {
      return@withContext ForceStopResult(packageName, false, ForceStopMethod.SKIPPED_WHITELIST)
    }

    if (isShizukuAvailable()) {
      // 1. Primary: Privileged Shizuku UserService executing `am force-stop <packageName>`
      val service = getOrBindRemoteService()
      if (service != null) {
        val ok = runCatching { service.forceStopPackage(packageName) }.getOrDefault(false)
        if (ok) {
          return@withContext ForceStopResult(packageName, true, ForceStopMethod.SHIZUKU_USER_SERVICE)
        }
      }

      // 2. Secondary Shizuku path: IActivityManager via ShizukuBinderWrapper
      if (forceStopViaBinderWrapper(packageName)) {
        return@withContext ForceStopResult(packageName, true, ForceStopMethod.SHIZUKU_BINDER)
      }
    }

    // 3. Standard Non-Root Fallback: ActivityManager.killBackgroundProcesses
    val fallbackOk = killViaActivityManagerFallback(packageName)
    ForceStopResult(
      packageName = packageName,
      success = fallbackOk,
      method = if (fallbackOk) ForceStopMethod.ACTIVITY_MANAGER_FALLBACK else ForceStopMethod.FAILED,
    )
  }

  suspend fun forceStopPackages(
    packageNames: List<String>,
    extraProtectedPackages: Set<String> = emptySet(),
  ): BatchForceStopResult = withContext(Dispatchers.IO) {
    val whitelisted = whitelistManager.getWhitelistedPackages() + extraProtectedPackages
    val shizukuReady = isShizukuAvailable()
    var shizukuCount = 0
    var fallbackCount = 0
    var skippedCount = 0
    var failedCount = 0

    if (shizukuReady) {
      getOrBindRemoteService()
    }

    for (pkg in packageNames.distinct()) {
      if (pkg == context.packageName || pkg == SHIZUKU_MANAGER_PACKAGE || pkg in whitelisted) {
        skippedCount++
        continue
      }
      val res = forceStopPackage(pkg, extraProtectedPackages)
      when (res.method) {
        ForceStopMethod.SHIZUKU_USER_SERVICE, ForceStopMethod.SHIZUKU_BINDER -> shizukuCount++
        ForceStopMethod.ACTIVITY_MANAGER_FALLBACK -> fallbackCount++
        ForceStopMethod.SKIPPED_WHITELIST -> skippedCount++
        ForceStopMethod.FAILED -> failedCount++
      }
    }

    BatchForceStopResult(
      totalTargeted = packageNames.size,
      forceStoppedViaShizuku = shizukuCount,
      trimmedViaFallback = fallbackCount,
      skippedWhitelisted = skippedCount,
      failedCount = failedCount,
      usedShizuku = shizukuReady && shizukuCount > 0,
    )
  }

  private suspend fun getOrBindRemoteService(): IShizukuBoostService? {
    remoteService?.let { existing ->
      if (existing.asBinder().pingBinder()) return existing
    }
    if (!isShizukuAvailable()) return null

    val deferred = CompletableDeferred<IShizukuBoostService?>()
    pendingBindDeferred = deferred
    val bindInitiated = runCatching {
      Shizuku.bindUserService(userServiceArgs, serviceConnection)
      true
    }.getOrDefault(false)

    if (!bindInitiated) {
      pendingBindDeferred = null
      return null
    }
    return withTimeoutOrNull(2_500L) { deferred.await() }
  }

  private fun forceStopViaBinderWrapper(packageName: String): Boolean {
    return try {
      val binder = SystemServiceHelper.getSystemService(Context.ACTIVITY_SERVICE) ?: return false
      val wrapped = ShizukuBinderWrapper(binder)
      val stubClass = Class.forName("android.app.IActivityManager\$Stub")
      val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
      val activityManager = asInterface.invoke(null, wrapped) ?: return false
      val method = activityManager.javaClass.getMethod(
        "forceStopPackage",
        String::class.java,
        Int::class.javaPrimitiveType,
      )
      method.invoke(activityManager, packageName, 0)
      true
    } catch (_: Throwable) {
      false
    }
  }

  private fun killViaActivityManagerFallback(packageName: String): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
    return try {
      am.killBackgroundProcesses(packageName)
      true
    } catch (_: SecurityException) {
      false
    }
  }

  private fun computeStatus(): ShizukuStatus {
    val installed = isShizukuInstalled()
    val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    val granted = if (binderAlive) {
      runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
    } else {
      false
    }
    val connected = remoteService?.asBinder()?.pingBinder() == true
    return ShizukuStatus(
      isInstalled = installed,
      isBinderAlive = binderAlive,
      hasPermission = granted,
      isUserServiceConnected = connected,
    )
  }

  companion object {
    const val REQUEST_CODE_SHIZUKU = 2001
    const val SHIZUKU_MANAGER_PACKAGE = "moe.shizuku.privileged.api"
    private const val USER_SERVICE_VERSION = 1
  }
}
