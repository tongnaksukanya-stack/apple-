package com.guardmom.app

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat

class LockActivity : AppCompatActivity() {
    private var entered = ""
    private var target: String? = null
    private var len = 4
    private lateinit var dots: TextView
    private lateinit var msg: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        target = intent.getStringExtra("pkg")
        len = Prefs.codeLen(this)
        buildUi()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        if (Prefs.fingerprint(this)) showBio()
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        setIntent(i)
        target = i.getStringExtra("pkg")
        entered = ""
        msg.text = ""
        refresh()
        if (Prefs.fingerprint(this)) showBio()
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    private fun success() {
        if (target == "self") MainActivity.selfUnlocked = true
        else LockService.unlockedPkg = target
        finish()
    }

    private fun showBio() {
        val ok = BiometricManager.from(this)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        if (ok != BiometricManager.BIOMETRIC_SUCCESS) return
        val prompt = BiometricPrompt(
            this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) = success()
            })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("สแกนลายนิ้วมือ")
                .setNegativeButtonText("ใช้รหัสแทน")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build()
        )
    }

    private fun refresh() {
        dots.text = (0 until len).joinToString("  ") { if (it < entered.length) "●" else "○" }
    }

    private fun press(d: String) {
        if (entered.length >= len) return
        entered += d
        refresh()
        if (entered.length == len) {
            if (Prefs.check(this, entered)) success()
            else {
                msg.text = "รหัสผิด ลองใหม่อีกครั้ง"
                entered = ""
                refresh()
            }
        }
    }

    private fun key(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        textSize = 22f
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF1E293B.toInt())
        }
        setOnClickListener { onClick() }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(0xFF0F172A.toInt())
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        val img = ImageView(this).apply {
            setImageResource(R.drawable.cover)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF1E293B.toInt()) }
            clipToOutline = true
        }
        root.addView(img, LinearLayout.LayoutParams(dp(110), dp(110)))

        root.addView(TextView(this).apply {
            text = "ใส่รหัสเพื่อเข้าใช้งาน"
            setTextColor(Color.WHITE); textSize = 20f; gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(8))
        })
        dots = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 26f; gravity = Gravity.CENTER
        }
        root.addView(dots)
        msg = TextView(this).apply {
            setTextColor(0xFFF87171.toInt()); textSize = 14f; gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(12))
        }
        root.addView(msg)

        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
        for (r in rows) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            for (d in r) row.addView(key(d) { press(d) }, lp())
            root.addView(row)
        }
        val last = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val fp = key("👆") { showBio() }
        if (!Prefs.fingerprint(this)) fp.visibility = View.INVISIBLE
        last.addView(fp, lp())
        last.addView(key("0") { press("0") }, lp())
        last.addView(key("⌫") {
            if (entered.isNotEmpty()) { entered = entered.dropLast(1); refresh() }
        }, lp())
        root.addView(last)

        setContentView(root)
        refresh()
    }

    private fun lp() = LinearLayout.LayoutParams(dp(76), dp(76)).apply { setMargins(dp(8), dp(6), dp(8), dp(6)) }
}
