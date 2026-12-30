package app.wetty

import android.app.Activity
import android.app.Dialog
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts

/** A separate opaque window preserves open editors and external document picker results. */
internal class AppLockHost(private val activity: MainActivity, private val model: AppLockViewModel) {
    private val keyguard get() = activity.getSystemService(KeyguardManager::class.java)
    val deviceSecure get() = keyguard.isDeviceSecure
    private var shield: Dialog? = null
    private var status: TextView? = null
    private var unlock: Button? = null
    private var cancellation: CancellationSignal? = null
    private var nativeRequest: Long? = null
    private var resumed = false
    private var autoPrompt = true
    private val credential = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (model.state.pending != null) {
            model.finish(model.state.generation, result.resultCode == Activity.RESULT_OK,
                if (result.resultCode == Activity.RESULT_OK) null else "Подтверждение отменено. Данные остаются закрыты.")
        }
        render()
    }

    fun started() {
        model.foreground()
        render()
    }

    fun resumed() {
        resumed = true
        render()
        if (model.state.locked && model.state.pending == null && autoPrompt) {
            autoPrompt = false
            activity.window.decorView.post {
                if (resumed && model.state.locked) authenticate(AppLockPurpose.Unlock)
            }
        }
    }

    fun paused() {
        resumed = false
        if (model.state.enabled) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    fun stopped(changingConfiguration: Boolean) {
        if (!changingConfiguration) {
            model.background()
            autoPrompt = true
            render()
        }
    }

    fun destroyed() {
        nativeRequest?.let { model.finish(it, false) }
        nativeRequest = null
        cancellation?.cancel()
        cancellation = null
        shield?.dismiss()
        shield = null
    }

    fun profileDeleted() {
        model.profileDeleted()
        render()
    }

    fun changeProtection(enabled: Boolean) {
        if (enabled == model.state.enabled) return
        authenticate(if (enabled) AppLockPurpose.Enable else AppLockPurpose.Disable)
    }

    fun securitySettings() {
        try { activity.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
        catch (_: ActivityNotFoundException) { /* Some phones have no separate security activity. */ }
    }

    private fun authenticate(purpose: AppLockPurpose) {
        val id = model.request(purpose) ?: return
        if (!deviceSecure) {
            model.finish(id, false, "Сначала настрой код блокировки телефона в настройках Android.")
            render()
            return
        }
        render()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Android 9 cannot combine the platform biometric prompt with a credential fallback.
            openCredential(id)
            return
        }
        val builder = BiometricPrompt.Builder(activity)
            .setTitle("Подтверди вход в Wetty")
            .setSubtitle(when (purpose) {
                AppLockPurpose.Enable -> "Включить защиту приложения"
                AppLockPurpose.Disable -> "Выключить защиту приложения"
                AppLockPurpose.Unlock -> "Открой свой дневник"
            })
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }
        nativeRequest = id
        cancellation = CancellationSignal()
        try {
            builder.build().authenticate(cancellation!!, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (nativeRequest != id) return
                    nativeRequest = null
                    cancellation = null
                    model.finish(id, true)
                    render()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (nativeRequest != id) return
                    nativeRequest = null
                    cancellation = null
                    model.finish(id, false, "Вход не подтверждён. Попробуй снова или используй код телефона.")
                    render()
                }
            })
        } catch (_: IllegalArgumentException) {
            nativeRequest = null
            cancellation = null
            model.finish(id, false, "Не удалось открыть проверку Android. Попробуй ещё раз.")
            render()
        } catch (_: SecurityException) {
            nativeRequest = null
            cancellation = null
            model.finish(id, false, "Не удалось открыть проверку Android. Попробуй ещё раз.")
            render()
        }
    }

    @Suppress("DEPRECATION")
    private fun openCredential(id: Long) {
        val intent = keyguard.createConfirmDeviceCredentialIntent("Вход в Wetty", "Подтверди код блокировки телефона")
        if (intent == null) {
            model.finish(id, false, "Настрой код блокировки телефона в настройках Android.")
            render()
            return
        }
        try { credential.launch(intent) }
        catch (_: ActivityNotFoundException) {
            model.finish(id, false, "Не удалось открыть проверку Android. Попробуй ещё раз.")
            render()
        }
    }

    private fun render() {
        if (activity.isFinishing || activity.isDestroyed) return
        if (model.state.locked) {
            if (shield == null) shield = createShield()
            if (shield?.isShowing != true) shield?.show()
            status?.text = model.message ?: "Подтверди вход отпечатком пальца или кодом телефона."
            unlock?.isEnabled = model.state.pending == null
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            shield?.dismiss()
            shield = null
            status = null
            unlock = null
            if (resumed) activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && model.state.enabled) {
            activity.setRecentsScreenshotEnabled(false)
        }
    }

    private fun createShield(): Dialog {
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        val backgroundColor = Color.rgb(255, 235, 242)
        val textColor = Color.rgb(92, 18, 60)
        val accent = Color.rgb(207, 32, 104)
        val typeface = activity.resources.getFont(R.font.nunito)
        fun dp(value: Int) = (value * activity.resources.displayMetrics.density).toInt()
        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(44), dp(28), dp(44))
            setBackgroundColor(backgroundColor)
        }
        fun label(value: String, size: Float, bold: Boolean = false) = TextView(activity).apply {
            text = value
            textSize = size
            setTextColor(textColor)
            this.typeface = Typeface.create(typeface, if (bold) Typeface.BOLD else Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
        }
        column.addView(ImageView(activity).apply {
            setImageResource(R.drawable.wetty_blink_static)
            importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(140), dp(140)))
        column.addView(label("Wetty закрыта", 28f, true))
        status = label("", 17f).also { column.addView(it) }
        unlock = Button(activity).apply {
            text = "Разблокировать"
            isAllCaps = false
            textSize = 18f
            this.typeface = typeface
            setTextColor(Color.WHITE)
            minHeight = dp(52)
            backgroundTintList = android.content.res.ColorStateList.valueOf(accent)
            setOnClickListener { authenticate(AppLockPurpose.Unlock) }
        }.also { column.addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)) }
        column.addView(Button(activity).apply {
            text = "Настройки безопасности телефона"
            isAllCaps = false
            this.typeface = typeface
            setTextColor(textColor)
            backgroundTintList = android.content.res.ColorStateList.valueOf(backgroundColor)
            setOnClickListener { securitySettings() }
        })
        val scroll = ScrollView(activity).apply {
            isFillViewport = true
            setBackgroundColor(backgroundColor)
            addView(column)
        }
        dialog.setContentView(scroll)
        dialog.window?.apply {
            setBackgroundDrawable(GradientDrawable().apply { setColor(backgroundColor) })
            addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        dialog.setOnShowListener {
            dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        return dialog
    }
}
