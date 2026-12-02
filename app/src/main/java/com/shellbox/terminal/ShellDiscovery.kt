package com.shellbox.terminal

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.shellbox.shell.ProotBootstrap
import rikka.shizuku.Shizuku
import java.io.File

object ShellDiscovery {

    data class Shell(
        val id: String,
        val name: String,
        val command: String,
        val args: Array<String>,
        val env: Array<String>,
        val cwd: String,
        val available: Boolean = true,
        val needsSetup: Boolean = false
    )

    fun getShells(ctx: Context): List<Shell> {
        val shells = mutableListOf<Shell>()
        val filesDir = ctx.filesDir.absolutePath
        val nativeDir = ctx.applicationInfo.nativeLibraryDir

        // Ensure dirs exist
        File(filesDir, "home").mkdirs()
        File(filesDir, "tmp").mkdirs()

        // 1. Android sh
        shells.add(Shell(
            id = "sh", name = "Android Shell",
            command = "/system/bin/sh", args = arrayOf(),
            env = arrayOf("TERM=xterm-256color", "HOME=/data/local/tmp", "TMPDIR=$filesDir/tmp",
                "PATH=/system/bin:/system/xbin"),
            cwd = "/data/local/tmp"
        ))

        // 2. Ubuntu proot — always show, mark if needs setup
        val ubuntuInstalled = ProotBootstrap.isInstalled(ctx)
        val prootBin = ProotBootstrap.findProotXed(ctx)
        if (prootBin != null && ubuntuInstalled) {
            val rootfs = ProotBootstrap.rootfsDir(ctx).absolutePath
            // Ensure /root exists in rootfs
            java.io.File(rootfs, "root").mkdirs()
            shells.add(Shell(
                id = "ubuntu", name = "Ubuntu (proot)",
                command = prootBin.absolutePath,
                args = buildProotArgs(rootfs, filesDir),
                env = buildProotEnv(filesDir, nativeDir),
                cwd = "/root"
            ))
        } else {
            shells.add(Shell(
                id = "ubuntu", name = "Ubuntu (setup needed)",
                command = "", args = arrayOf(), env = arrayOf(), cwd = "",
                available = false, needsSetup = true
            ))
        }

        // 3. Shizuku elevated shell. Modern Shizuku (13.x) runs processes from its own
        //    server, so readiness is the binder permission — NOT the presence of the
        //    legacy /sdcard/shizuku/rish + rish_shizuku.dex files.
        val shizukuAvailable = try { Shizuku.pingBinder() } catch (_: Exception) { false }
        val shizukuGranted = try {
            shizukuAvailable && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) { false }
        Log.i("ShellDiscovery", "Shizuku ping=$shizukuAvailable, granted=$shizukuGranted")
        if (shizukuAvailable) {
            shells.add(Shell(
                id = "rish",
                name = if (shizukuGranted) "Shizuku Shell (ADB)" else "Shizuku (tap to grant)",
                command = "/system/bin/sh",
                args = arrayOf(),
                env = arrayOf(
                    "TERM=xterm-256color",
                    "HOME=/data/local/tmp",
                    "PATH=/system/bin:/system/xbin",
                    "RISH_APPLICATION_ID=com.shellbox"
                ),
                cwd = "/data/local/tmp",
                available = shizukuGranted,
                needsSetup = !shizukuGranted
            ))
        }

        return shells
    }

    private fun buildProotArgs(rootfs: String, filesDir: String): Array<String> {
        val args = mutableListOf("--kill-on-exit")

        fun bind(src: String, dst: String? = null) {
            args.addAll(listOf("-b", if (dst != null) "$src:$dst" else src))
        }

        for (mnt in listOf("/apex", "/odm", "/product", "/system", "/system_ext", "/vendor",
                           "/linkerconfig/ld.config.txt", "/linkerconfig/com.android.art/ld.config.txt")) {
            val f = File(mnt)
            if (f.exists()) bind(f.canonicalPath)
        }

        bind("/dev"); bind("/dev/urandom", "/dev/random")
        bind("/proc"); bind("/sys")
        bind("/proc/self/fd", "/dev/fd"); bind(filesDir)

        val tmpDir = File(rootfs, "tmp").also { it.mkdirs() }
        bind(tmpDir.absolutePath, "/dev/shm")
        bind("/proc/self/fd/0", "/dev/stdin")
        bind("/proc/self/fd/1", "/dev/stdout")
        bind("/proc/self/fd/2", "/dev/stderr")

        val fips = File(tmpDir, "fips_enabled").also { it.writeText("0\n") }
        bind(fips.absolutePath, "/proc/sys/crypto/fips_enabled")

        args.addAll(listOf(
            "-r", rootfs, "-0", "--link2symlink", "--sysvipc", "-L",
            "-w", "/root",
            "/usr/bin/env",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "HOME=/root", "USER=root", "TERM=xterm-256color",
            "TMPDIR=/tmp", "LANG=C.UTF-8", "LC_ALL=C.UTF-8",
            "/bin/bash", "--login"
        ))
        return args.toTypedArray()
    }

    private fun buildProotEnv(filesDir: String, nativeDir: String): Array<String> {
        val env = mutableListOf(
            "PROOT_TMP_DIR=$filesDir/tmp",
            "LD_LIBRARY_PATH=$filesDir"
        )
        val loader = File(nativeDir, "libproot.so")
        val loader32 = File(nativeDir, "libproot32.so")
        if (loader.exists()) env.add("PROOT_LOADER=${loader.absolutePath}")
        if (loader32.exists()) env.add("PROOT_LOADER32=${loader32.absolutePath}")
        return env.toTypedArray()
    }
}
