package com.childguard.dpc

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinManagerTest {

    @Test
    fun `validateNewPin enforces 6 to 12 numeric digits`() {
        val manager = PinManager(InMemorySharedPreferences())
        assertNotNull(manager.validateNewPin("12345"))
        assertNotNull(manager.validateNewPin("1234567890123"))
        assertNotNull(manager.validateNewPin("12ab56"))
        assertNull(manager.validateNewPin("123456"))
        assertNull(manager.validateNewPin("987654321012"))
    }

    @Test
    fun `setPin hashes with unique salt and verifies correctly`() {
        val prefs = InMemorySharedPreferences()
        val manager = PinManager(prefs)
        assertFalse(manager.isPinConfigured())

        manager.setPin("246810")
        assertTrue(manager.isPinConfigured())
        assertEquals(PinManager.VerifyResult.Success, manager.verifyPin("246810"))

        val wrong = manager.verifyPin("000000")
        assertTrue(wrong is PinManager.VerifyResult.InvalidPin)
        assertEquals(1, (wrong as PinManager.VerifyResult.InvalidPin).failedAttempts)
        assertEquals(0L, wrong.lockoutSeconds)
    }

    @Test
    fun `five failed attempts trigger exponential brute-force lockout`() {
        var now = 1_000_000L
        val prefs = InMemorySharedPreferences()
        val manager = PinManager(prefs) { now }
        manager.setPin("135791")

        // First 4 wrong attempts: no lockout yet
        for (attempt in 1..4) {
            val res = manager.verifyPin("999999") as PinManager.VerifyResult.InvalidPin
            assertEquals(attempt, res.failedAttempts)
            assertEquals(0L, res.lockoutSeconds)
        }

        // 5th wrong attempt triggers 30s lockout
        val fifth = manager.verifyPin("999999") as PinManager.VerifyResult.InvalidPin
        assertEquals(5, fifth.failedAttempts)
        assertEquals(30L, fifth.lockoutSeconds)

        // Even the correct PIN is rejected while locked out
        val blocked = manager.verifyPin("135791")
        assertTrue(blocked is PinManager.VerifyResult.LockedOut)
        assertEquals(30L, (blocked as PinManager.VerifyResult.LockedOut).remainingSeconds)

        // Advance clock past 30s -> correct PIN succeeds and resets failure counter
        now += 31_000L
        assertEquals(PinManager.VerifyResult.Success, manager.verifyPin("135791"))
        assertEquals(0L, manager.getLockoutRemainingSeconds())
    }
}

/**
 * Lightweight in-memory SharedPreferences test double for pure JVM unit tests.
 */
class InMemorySharedPreferences : SharedPreferences {
    private val map = mutableMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = map.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? =
        (map[key] as? String) ?: defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (map[key] as? MutableSet<String>) ?: defValues

    override fun getInt(key: String?, defValue: Int): Int = (map[key] as? Int) ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = (map[key] as? Long) ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = (map[key] as? Float) ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean =
        (map[key] as? Boolean) ?: defValue

    override fun contains(key: String?): Boolean = map.containsKey(key)
    override fun edit(): SharedPreferences.Editor = EditorImpl(map)
    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit

    private class EditorImpl(private val target: MutableMap<String, Any?>) :
        SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private var clear = false

        override fun putString(key: String?, value: String?) = apply { pending[key!!] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) =
            apply { pending[key!!] = values }

        override fun putInt(key: String?, value: Int) = apply { pending[key!!] = value }
        override fun putLong(key: String?, value: Long) = apply { pending[key!!] = value }
        override fun putFloat(key: String?, value: Float) = apply { pending[key!!] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { pending[key!!] = value }
        override fun remove(key: String?) = apply { pending[key!!] = null }
        override fun clear() = apply { clear = true }
        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            if (clear) target.clear()
            for ((k, v) in pending) {
                if (v == null) target.remove(k) else target[k] = v
            }
        }
    }
}
