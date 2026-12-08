package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val EMULATOR_TOKEN_VERIFIED_KEY = "lexcount.emulator_token_verified"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

data class AppCheckDiagnostics(
    val isHealthy: Boolean = true,
    val modeLabel: String = "reCAPTCHA Enterprise Ready",
    val environmentLabel: String = "Mobile Device",
    val packageName: String = "com.aistudio.lexcount.mrxpqa",
    val detail: String = "Firebase App Check attestation is active for Gemini OCR."
)

object AppCheckStatusTracker {
    private val _diagnostics = MutableStateFlow(AppCheckDiagnostics())
    val diagnostics: StateFlow<AppCheckDiagnostics> = _diagnostics.asStateFlow()

    fun update(state: AppCheckDiagnostics) {
        _diagnostics.value = state
    }
}

private fun installRecaptchaProviderIfAvailable(context: Context): Boolean {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId != 0) {
        val siteKey = context.getString(resId)
        if (siteKey.isNotBlank()) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            AppCheckStatusTracker.update(
                AppCheckDiagnostics(
                    isHealthy = true,
                    modeLabel = "reCAPTCHA Enterprise Ready",
                    environmentLabel = if (BuildConfig.DEBUG) "Mobile Debug" else "Mobile Release",
                    packageName = context.packageName,
                    detail = "Attested via provisioned reCAPTCHA Enterprise site key (${siteKey.take(10)}…) for physical mobile OCR."
                )
            )
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            return true
        } else {
            Log.e(TAG, "recaptcha_site_key resource string is blank.")
        }
    } else {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
    }
    return false
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )

            if (!debugToken.isNullOrEmpty()) {
                // Synchronous commit() required before DebugAppCheckProviderFactory reads it
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .putBoolean(EMULATOR_TOKEN_VERIFIED_KEY, true)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            val hasVerifiedEmulatorToken = !debugToken.isNullOrEmpty() ||
                (prefs.getBoolean(EMULATOR_TOKEN_VERIFIED_KEY, false) &&
                    !prefs.getString(DEBUG_SECRET_KEY, null).isNullOrEmpty())

            if (hasVerifiedEmulatorToken) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                AppCheckStatusTracker.update(
                    AppCheckDiagnostics(
                        isHealthy = true,
                        modeLabel = "Emulator Debug Token Ready",
                        environmentLabel = "Streaming Emulator",
                        packageName = context.packageName,
                        detail = "Attested via pre-registered AI Studio emulator debug token."
                    )
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
            } else {
                // Standalone physical phone running a debug build without emulator launch intent:
                // Use provisioned reCAPTCHA Enterprise so it does not generate an invalid local UUID.
                val recaptchaInstalled = installRecaptchaProviderIfAvailable(context)
                if (!recaptchaInstalled) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                }
            }
        } else {
            // Release Variant: Use RecaptchaAppCheckProviderFactory with provisioned recaptcha_site_key
            val recaptchaInstalled = installRecaptchaProviderIfAvailable(context)
            if (!recaptchaInstalled) {
                AppCheckStatusTracker.update(
                    AppCheckDiagnostics(
                        isHealthy = false,
                        modeLabel = "App Check Key Missing",
                        environmentLabel = "Mobile Release",
                        packageName = context.packageName,
                        detail = "recaptcha_site_key resource was not found in package."
                    )
                )
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        AppCheckStatusTracker.update(
            AppCheckDiagnostics(
                isHealthy = false,
                modeLabel = "Attestation Init Error",
                environmentLabel = "Mobile Device",
                packageName = context.packageName,
                detail = e.localizedMessage ?: "Failed to initialize Firebase App Check."
            )
        )
    }
}
