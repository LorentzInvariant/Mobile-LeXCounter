package com.example.util

import android.content.Context
import android.content.Intent

/**
 * Retained for startup compatibility; OCR runs locally on-device via ML Kit.
 */
fun configureAppCheck(@Suppress("UNUSED_PARAMETER") context: Context, @Suppress("UNUSED_PARAMETER") intent: Intent?) {
    // No-op: local on-device ML Kit OCR requires no cloud App Check initialization.
}
