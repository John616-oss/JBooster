package com.example.shizuku

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.whitelistDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "boost_whitelist_prefs"
)

/**
 * Modular whitelist manager backed by Jetpack DataStore.
 * Protects user-selected communication/essential apps (e.g., Discord, Messenger)
 * from being force-stopped or background-trimmed during Game Boost.
 */
class BoostWhitelistManager(private val context: Context) {

  private object Keys {
    val WHITELISTED_PACKAGES = stringSetPreferencesKey("whitelisted_packages")
    val INITIALIZED_DEFAULTS = booleanPreferencesKey("initialized_defaults")
  }

  val whitelistFlow: Flow<Set<String>> = context.whitelistDataStore.data.map { prefs ->
    val initialized = prefs[Keys.INITIALIZED_DEFAULTS] ?: false
    if (!initialized) DEFAULT_PROTECTED_PACKAGES else (prefs[Keys.WHITELISTED_PACKAGES] ?: emptySet())
  }

  suspend fun ensureDefaultsInitialized() {
    context.whitelistDataStore.edit { prefs ->
      if (prefs[Keys.INITIALIZED_DEFAULTS] != true) {
        prefs[Keys.WHITELISTED_PACKAGES] = DEFAULT_PROTECTED_PACKAGES
        prefs[Keys.INITIALIZED_DEFAULTS] = true
      }
    }
  }

  suspend fun getWhitelistedPackages(): Set<String> = whitelistFlow.first()

  suspend fun isWhitelisted(packageName: String): Boolean {
    return packageName in getWhitelistedPackages()
  }

  suspend fun addToWhitelist(packageName: String) {
    context.whitelistDataStore.edit { prefs ->
      val current = currentSetFromPrefs(prefs)
      prefs[Keys.WHITELISTED_PACKAGES] = current + packageName
      prefs[Keys.INITIALIZED_DEFAULTS] = true
    }
  }

  suspend fun removeFromWhitelist(packageName: String) {
    context.whitelistDataStore.edit { prefs ->
      val current = currentSetFromPrefs(prefs)
      prefs[Keys.WHITELISTED_PACKAGES] = current - packageName
      prefs[Keys.INITIALIZED_DEFAULTS] = true
    }
  }

  suspend fun togglePackage(packageName: String) {
    context.whitelistDataStore.edit { prefs ->
      val current = currentSetFromPrefs(prefs)
      prefs[Keys.WHITELISTED_PACKAGES] =
        if (packageName in current) current - packageName else current + packageName
      prefs[Keys.INITIALIZED_DEFAULTS] = true
    }
  }

  suspend fun resetToDefaults() {
    context.whitelistDataStore.edit { prefs ->
      prefs[Keys.WHITELISTED_PACKAGES] = DEFAULT_PROTECTED_PACKAGES
      prefs[Keys.INITIALIZED_DEFAULTS] = true
    }
  }

  private fun currentSetFromPrefs(prefs: Preferences): Set<String> {
    return if (prefs[Keys.INITIALIZED_DEFAULTS] == true) {
      prefs[Keys.WHITELISTED_PACKAGES] ?: emptySet()
    } else {
      DEFAULT_PROTECTED_PACKAGES
    }
  }

  companion object {
    val DEFAULT_PROTECTED_PACKAGES = setOf(
      "com.discord",
      "com.facebook.orca",
      "com.whatsapp",
      "moe.shizuku.privileged.api",
    )
  }
}
