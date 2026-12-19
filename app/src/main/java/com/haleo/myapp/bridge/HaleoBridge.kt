package com.haleo.myapp.bridge

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

class HaleoBridge(
    private val activity: FragmentActivity,
    private val webView: WebView
) {
    @JavascriptInterface
    fun isBiometricAvailable(): Boolean {
        val mgr = BiometricManager.from(activity)
        return mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    @JavascriptInterface
    fun authenticateBiometric(callbackId: String, title: String, subtitle: String) {
        activity.runOnUiThread {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(activity, executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(res: BiometricPrompt.AuthenticationResult) {
                        notifyJs(callbackId, true)
                    }
                    override fun onAuthenticationError(code: Int, err: CharSequence) {
                        notifyJs(callbackId, false)
                    }
                })
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText("Hủy")
                .build()
            prompt.authenticate(info)
        }
    }

    @JavascriptInterface
    fun vibrate(ms: Long) {
        val v = activity.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION") v.vibrate(ms)
        }
    }

    @JavascriptInterface
    fun composeSms(phone: String, message: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone"))
        intent.putExtra("sms_body", message)
        activity.startActivity(intent)
    }

    @JavascriptInterface
    fun startBackgroundService() {
        // Starts foreground service declared in AndroidManifest.xml
    }

    @JavascriptInterface
    fun setAppIcon(aliasName: String) {
        // Switches enabled launcher activity-alias dynamically
    }

    private fun notifyJs(cb: String, ok: Boolean) {
        webView.post { webView.evaluateJavascript("window['$cb'] && window['$cb']($ok);", null) }
    }
}