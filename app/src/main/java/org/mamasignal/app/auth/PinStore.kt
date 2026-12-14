package org.mamasignal.app.auth

import android.content.Context
import org.mamasignal.core.PinLockout
import java.security.MessageDigest
import java.security.SecureRandom

data class HealthWorker(val id: String, val name: String, val phone: String, val supervisorPhone: String)

sealed interface PinResult {
    data object Ok : PinResult
    data class Wrong(val attemptsBeforeLock: Int) : PinResult
    data class Locked(val minutes: Long) : PinResult
}

/**
 * Health worker profile and a salted, iterated hash of her PIN.
 * The patient data itself is in the encrypted database, whose key is in the Android Keystore (see KeyVault).
 * Wrong PINs lock the app: 5 tries, then 5 minutes, doubling up to 1 hour (core PinLockout).
 */
class PinStore(context: Context) {
    private val prefs = context.getSharedPreferences("mamasignal_auth", Context.MODE_PRIVATE)

    val isSetUp: Boolean get() = prefs.contains("hash")

    val worker: HealthWorker?
        get() = if (!isSetUp) null else HealthWorker(
            prefs.getString("id", "") ?: "", prefs.getString("name", "") ?: "",
            prefs.getString("phone", "") ?: "", prefs.getString("supervisor", "") ?: "",
        )

    fun setUp(worker: HealthWorker, pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() })
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString("id", worker.id).putString("name", worker.name)
            .putString("phone", worker.phone).putString("supervisor", worker.supervisorPhone)
            .putString("salt", salt.toHex()).putString("hash", hash(pin, salt))
            .putInt("failures", 0).putLong("locked_until", 0)
            .apply()
    }

    private var lockState: PinLockout.State
        get() = PinLockout.State(prefs.getInt("failures", 0), prefs.getLong("locked_until", 0))
        set(s) { prefs.edit().putInt("failures", s.failures).putLong("locked_until", s.lockedUntil).apply() }

    fun lockedMinutes(now: Long = System.currentTimeMillis()): Long =
        if (PinLockout.isLocked(lockState, now)) (PinLockout.remainingMs(lockState, now) + 59_999) / 60_000 else 0

    fun verify(pin: String, now: Long = System.currentTimeMillis()): PinResult {
        if (PinLockout.isLocked(lockState, now)) return PinResult.Locked(lockedMinutes(now))
        val salt = prefs.getString("salt", null)?.fromHex() ?: return PinResult.Wrong(0)
        val ok = MessageDigest.isEqual(hash(pin, salt).toByteArray(), (prefs.getString("hash", "") ?: "").toByteArray())
        return if (ok) {
            lockState = PinLockout.onSuccess(); PinResult.Ok
        } else {
            val s = PinLockout.onFailure(lockState, now); lockState = s
            if (PinLockout.isLocked(s, now)) PinResult.Locked(lockedMinutes(now))
            else PinResult.Wrong((PinLockout.FREE_ATTEMPTS - s.failures).coerceAtLeast(0))
        }
    }

    private fun hash(pin: String, salt: ByteArray): String {
        var h = salt + pin.toByteArray()
        val md = MessageDigest.getInstance("SHA-256")
        repeat(10_000) { h = md.digest(h) }
        return h.toHex()
    }

    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
    private fun String.fromHex() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
