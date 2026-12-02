package com.shellbox.shell

import android.os.Parcel
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess

/**
 * Starts a process through Shizuku's binder (uid 2000 / adb-level).
 *
 * Shizuku 13.x exposes newProcess on IShizukuService but the published 13.1.5
 * API facade does not wrap it, so call the AIDL directly and wrap the returned
 * IRemoteProcess into ShizukuRemoteProcess via its Parcelable CREATOR.
 */
object ShizukuProcess {

    fun newProcess(command: Array<String>, env: Array<String>?, dir: String?): ShizukuRemoteProcess {
        val binder = Shizuku.getBinder() ?: error("Shizuku binder not received")
        val service = moe.shizuku.server.IShizukuService.Stub.asInterface(binder)
        val remote = service.newProcess(command, env, dir)
            ?: error("Shizuku returned no process")

        val parcel = Parcel.obtain()
        try {
            parcel.writeStrongBinder(remote.asBinder())
            parcel.setDataPosition(0)
            return ShizukuRemoteProcess.CREATOR.createFromParcel(parcel)
        } finally {
            parcel.recycle()
        }
    }
}
