package com.guardmom.app

import android.Manifest
import android.app.AppOpsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    companion object {
        @Volatile var selfUnlocked = false
    }

    private var stopTime = 0L
    private lateinit var content: View
    private lateinit var status: TextView
    private lateinit var swSvc: Switch
    private lateinit var swFp: Switch
    private val checks = HashMap<String, CheckBox>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        val ok = !Prefs.hasCode(this) || (selfUnlocked && System.currentTimeMillis() - stopTime < 60_000)
        if (!ok) {
            selfUnlocked = false
            content.visibility = View.INVISIBLE
            startActivity(Intent(this, LockActivity::class.java).putExtra("pkg", "self"))
            return
        }
        content.visibility = View.VISIBLE
        updateStatus()
        if (Prefs.serviceOn(this) && hasUsage() && Settings.canDrawOverlays(this) && Prefs.hasCode(this)) {
            ContextCompat.startForegroundService(this, Intent(this, LockService::class.java))
        }
    }

    override fun onStop() {
        super.onStop()
        stopTime = System.currentTimeMillis()
    }

    private fun hasUsage(): Boolean {
        val a = getSystemService(APP_OPS_SERVICE) as AppOpsManager
        return a.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName) ==
            AppOpsManager.MODE_ALLOWED
    }

    private fun updateStatus() {
        val u = if (hasUsage()) "✅" else "❌"
        val o = if (Settings.canDrawOverlays(this)) "✅" else "❌"
        val c = if (Prefs.hasCode(this)) "✅ ตั้งแล้ว (${Prefs.codeLen(this)} หลัก)" else "❌ ยังไม่ได้ตั้ง"
        status.text = "$u สิทธิ์ดูแอปที่เปิดอยู่\n$o สิทธิ์แสดงทับแอปอื่น\nรหัสผ่าน: $c"
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun btn(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { onClick() }
    }

    private fun header(t: String) = TextView(this).apply {
        text = t; textSize = 17f; setTextColor(Color.WHITE)
        setPadding(0, dp(20), 0, dp(6))
    }

    private fun askCode(len: Int) {
        fun field(h: String) = EditText(this).apply {
            hint = h
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(len))
        }
        val a = field("รหัส $len หลัก")
        val c = field("ยืนยันรหัสอีกครั้ง")
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
            addView(a); addView(c)
        }
        AlertDialog.Builder(this)
            .setTitle(if (len == 4) "ตั้ง PIN 4 หลัก" else "ตั้งรหัส 6 หลัก")
            .setView(box)
            .setPositiveButton("บันทึก") { _, _ ->
                val x = a.text.toString()
                if (x.length == len && x == c.text.toString()) {
                    Prefs.setCode(this, x)
                    selfUnlocked = true
                    stopTime = System.currentTimeMillis()
                    updateStatus()
                    toast("บันทึกรหัสแล้ว")
                } else toast("รหัสไม่ครบหรือไม่ตรงกัน")
            }
            .setNegativeButton("ยกเลิก", null)
            .show()
    }

    private fun buildUi() {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(40))
        }
        val img = ImageView(this).apply {
            setImageResource(R.drawable.cover)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
            }
            clipToOutline = true
        }
        col.addView(img, LinearLayout.LayoutParams(dp(120), dp(120)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        col.addView(TextView(this).apply {
            text = "รักษาความปลอดภัยจากแม่.exe"
            textSize = 20f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            setPadding(0, dp(12), 0, dp(8))
        })
        status = TextView(this).apply { setTextColor(Color.LTGRAY) }
        col.addView(status)

        col.addView(header("1) ให้สิทธิ์ที่จำเป็น"))
        col.addView(btn("อนุญาตการเข้าถึงข้อมูลการใช้งาน") {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        })
        col.addView(btn("อนุญาตแสดงทับแอปอื่น") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        col.addView(btn("อนุญาตการแจ้งเตือน") {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            else toast("อนุญาตแล้ว")
        })

        col.addView(header("2) ตั้งรหัสผ่าน"))
        col.addView(btn("ตั้ง / เปลี่ยน PIN 4 หลัก") { askCode(4) })
        col.addView(btn("ตั้ง / เปลี่ยนรหัส 6 หลัก") { askCode(6) })
        swFp = Switch(this).apply {
            text = "ปลดล็อกด้วยลายนิ้วมือ"
            setTextColor(Color.WHITE)
            isChecked = Prefs.fingerprint(this@MainActivity)
            setOnCheckedChangeListener { v, on ->
                if (on) {
                    val ok = BiometricManager.from(this@MainActivity)
                        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    if (!Prefs.hasCode(this@MainActivity)) {
                        toast("ตั้งรหัสผ่านก่อน"); v.isChecked = false; return@setOnCheckedChangeListener
                    }
                    if (ok != BiometricManager.BIOMETRIC_SUCCESS) {
                        toast("เครื่องนี้ยังไม่ได้ลงทะเบียนลายนิ้วมือ"); v.isChecked = false
                        return@setOnCheckedChangeListener
                    }
                }
                Prefs.setFingerprint(this@MainActivity, on)
            }
        }
        col.addView(swFp)

        col.addView(header("3) เลือกแอปที่จะล็อก"))
        val locked = Prefs.locked(this)
        val pm = packageManager
        val apps = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        ).filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        for (ri in apps) {
            val pkg = ri.activityInfo.packageName
            val cb = CheckBox(this).apply {
                text = ri.loadLabel(pm)
                setTextColor(Color.WHITE)
                isChecked = pkg in locked
                val ic = ri.loadIcon(pm)
                ic.setBounds(0, 0, dp(36), dp(36))
                setCompoundDrawablesRelative(ic, null, null, null)
                compoundDrawablePadding = dp(12)
                setOnCheckedChangeListener { _, _ ->
                    Prefs.setLocked(this@MainActivity, checks.filter { it.value.isChecked }.keys)
                }
            }
            checks[pkg] = cb
            col.addView(cb)
        }

        swSvc = Switch(this).apply {
            text = "เปิดระบบล็อกแอป"
            setTextColor(Color.WHITE)
            isChecked = Prefs.serviceOn(this@MainActivity)
            setOnCheckedChangeListener { v, on ->
                if (on) {
                    if (!Prefs.hasCode(this@MainActivity)) {
                        toast("ตั้งรหัสผ่านก่อน"); v.isChecked = false; return@setOnCheckedChangeListener
                    }
                    if (!hasUsage() || !Settings.canDrawOverlays(this@MainActivity)) {
                        toast("ให้สิทธิ์ในข้อ 1 ให้ครบก่อน"); v.isChecked = false
                        return@setOnCheckedChangeListener
                    }
                    Prefs.setServiceOn(this@MainActivity, true)
                    ContextCompat.startForegroundService(
                        this@MainActivity, Intent(this@MainActivity, LockService::class.java)
                    )
                } else {
                    Prefs.setServiceOn(this@MainActivity, false)
                    stopService(Intent(this@MainActivity, LockService::class.java))
                }
            }
        }
        col.addView(header("4) เริ่มใช้งาน"))
        col.addView(swSvc)

        val sv = ScrollView(this).apply {
            setBackgroundColor(0xFF0F172A.toInt())
            addView(col)
        }
        content = sv
        setContentView(sv)
    }
}
