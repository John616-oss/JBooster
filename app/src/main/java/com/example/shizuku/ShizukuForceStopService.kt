package com.example.shizuku

import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Privileged Shizuku UserService running under Shizuku's UID (ADB shell 2000 or root 0).
 * Strictly exposes an allowlisted `am force-stop <packageName>` entry point instead of arbitrary shell.
 */
class ShizukuForceStopService : IShizukuBoostService.Stub() {

  override fun forceStopPackage(packageName: String?): Boolean {
    val pkg = packageName?.trim().orEmpty()
    if (!PACKAGE_NAME_REGEX.matches(pkg)) return false
    if (pkg in PROTECTED_PACKAGES) return false

    return try {
      val process = ProcessBuilder("am", "force-stop", pkg)
        .redirectErrorStream(true)
        .start()
      val finished = process.waitFor(3, TimeUnit.SECONDS)
      if (!finished) {
        process.destroyForcibly()
        false
      } else {
        process.inputStream.close()
        process.errorStream.close()
        process.outputStream.close()
        process.exitValue() == 0
      }
    } catch (_: Throwable) {
      false
    }
  }

  override fun destroy() {
    exitProcess(0)
  }

  companion object {
    private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)+$")
    private val PROTECTED_PACKAGES = setOf(
      "android",
      "com.android.systemui",
      "com.android.settings",
      "moe.shizuku.privileged.api",
    )
  }
}
