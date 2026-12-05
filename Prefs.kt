package com.guardmom.app

import android.content.Context
import java.security.MessageDigest
import java.util.UUID

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("guard", Context.MODE_PRIVATE)

    private fun hash(code: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + code).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun setCode(c: Context, code: String) {
        val salt = UUID.randomUUID().toString()
        sp(c).edit().putString("salt", salt).putString("hash", hash(code, salt))
            .putInt("len", code.length).apply()
    }

    fun hasCode(c: Context) = sp(c).contains("hash")
    fun codeLen(c: Context) = sp(c).getInt("len", 4)

    fun check(c: Context, code: String): Boolean {
        val s = sp(c)
        val salt = s.getString("salt", null) ?: return false
        return hash(code, salt) == s.getString("hash", "")
    }

    fun fingerprint(c: Context) = sp(c).getBoolean("fp", false)
    fun setFingerprint(c: Context, v: Boolean) = sp(c).edit().putBoolean("fp", v).apply()

    fun serviceOn(c: Context) = sp(c).getBoolean("svc", false)
    fun setServiceOn(c: Context, v: Boolean) = sp(c).edit().putBoolean("svc", v).apply()

    fun locked(c: Context): Set<String> = HashSet(sp(c).getStringSet("apps", emptySet()) ?: emptySet())
    fun setLocked(c: Context, s: Set<String>) = sp(c).edit().putStringSet("apps", HashSet(s)).apply()
}
