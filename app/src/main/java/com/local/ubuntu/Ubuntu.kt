package com.local.ubuntu

import android.content.Context
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import java.io.File
import java.net.URL
import java.security.MessageDigest

class Ubuntu(private val context: Context) {
    private val base = "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/"
    private val libs = context.applicationInfo.nativeLibraryDir
    private val rootfs = File(context.filesDir, "ubuntu")
    private val marker = File(context.filesDir, ".installed")
    private val tmp = File(context.cacheDir, "proot-tmp")

    private fun env() = arrayOf(
        "LD_LIBRARY_PATH=$libs",
        "PROOT_LOADER=$libs/libproot-loader.so",
        "PROOT_TMP_DIR=${tmp.absolutePath}",
    )

    fun install(status: (String) -> Unit) {
        tmp.mkdirs()
        if (marker.exists()) return
        status("Downloading Ubuntu…")
        val (hash, name) = URL(base + "SHA256SUMS").readText().lines()
            .filter { it.endsWith("-base-arm64.tar.gz") }
            .map { it.split(Regex("\\s+\\*?")) }
            .maxBy { it[1] }
        val archive = File(context.cacheDir, name)
        val digest = MessageDigest.getInstance("SHA-256")
        URL(base + name).openStream().use { input ->
            archive.outputStream().use { output ->
                val buffer = ByteArray(65536)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                    output.write(buffer, 0, n)
                }
            }
        }
        check(digest.digest().joinToString("") { "%02x".format(it) } == hash) { "Checksum mismatch" }

        status("Unpacking…")
        run("/system/bin/rm", "-rf", rootfs.absolutePath)
        rootfs.mkdirs()
        // --link2symlink: Android blocks hard links in app storage.
        run("$libs/libproot.so", "--link2symlink", "/system/bin/tar",
            "-xzf", archive.absolutePath, "-C", rootfs.absolutePath, "--exclude=dev")
        File(rootfs, "dev").mkdirs()
        File(rootfs, "etc/resolv.conf").apply { delete(); writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\n") }
        File(rootfs, "etc/hosts").writeText("127.0.0.1 localhost\n")
        File(rootfs, "etc/apt/apt.conf.d/99proot").writeText("APT::Sandbox::User \"root\";\n")
        archive.delete()
        marker.createNewFile()
    }

    private fun run(vararg command: String) {
        val builder = ProcessBuilder(*command).redirectErrorStream(true)
        env().forEach { val (k, v) = it.split("=", limit = 2); builder.environment()[k] = v }
        val process = builder.start()
        val output = process.inputStream.bufferedReader().readText()
        check(process.waitFor() == 0) { output.takeLast(500) }
    }

    fun newSession(client: TerminalSessionClient) = TerminalSession(
        "$libs/libproot.so",
        context.filesDir.absolutePath,
        arrayOf(
            "proot", "--kill-on-exit", "--link2symlink", "-0",
            "-r", rootfs.absolutePath,
            "-b", "/dev", "-b", "/proc", "-b", "/sys", "-w", "/root",
            "/usr/bin/env", "-i", "HOME=/root", "TERM=xterm-256color", "LANG=C.UTF-8",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "/bin/bash", "--login",
        ),
        env(),
        2000,
        client,
    )
}
