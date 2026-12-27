package app.sansreels

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import java.time.LocalDate

private fun Context.store(): Store {
    val prefs = getSharedPreferences("lock", Context.MODE_PRIVATE)
    return object : Store {
        override fun get(key: String) = prefs.getString(key, null)
        override fun put(key: String, value: String?) { prefs.edit().putString(key, value).commit() }
    }
}

fun Context.blocks() = Blocks(store())
fun Context.reelsTime() = ReelsTime(store()) { LocalDate.now().toEpochDay() }

/** Le verrou, branché sur le stockage et l'horloge du téléphone. */
fun Context.lock(): Lock {
    val resolver = contentResolver
    return Lock(
        store(),
        object : Clock {
            override val elapsed get() = SystemClock.elapsedRealtime()
            override val boot get() = Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, 0)
        },
    )
}

/** Administrateur de l'appareil sans aucun droit : sa seule présence empêche de désinstaller l'app. */
class UninstallGuard : DeviceAdminReceiver() {
    companion object {
        fun component(context: Context) = ComponentName(context, UninstallGuard::class.java)
    }
}
