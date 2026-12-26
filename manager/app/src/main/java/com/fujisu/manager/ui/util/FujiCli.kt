package com.fujisu.manager.ui.util

import android.app.Activity
import android.content.Intent
import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.Parcelable
import android.os.SystemClock
import android.provider.OpenableColumns
import android.system.Os
import android.util.Log
import com.fujisu.manager.BuildConfig
import com.fujisu.manager.Natives
import com.fujisu.manager.R
import com.fujisu.manager.fujiApp
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.ShellUtils
import com.topjohnwu.superuser.io.SuFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipFile

/**
 * @author weishu
 * @date 2023/1/1.
 */
private const val TAG = "KsuCli"
private const val BUSYBOX = "/data/adb/ksu/bin/busybox"

private fun getFujiDaemonPath(): String {
    return fujiApp.applicationInfo.nativeLibraryDir + File.separator + "libfujisud.so"
}

// Single-quote a value for safe interpolation
private fun String.shellQuote(): String = "'" + replace("'", "'\\''") + "'"

data class FlashResult(val code: Int, val err: String, val showReboot: Boolean) {
    constructor(result: Shell.Result, showReboot: Boolean) : this(result.code, result.err.joinToString("\n"), showReboot)
    constructor(result: Shell.Result) : this(result, result.isSuccess)
}

inline fun <T> withNewRootShell(
    globalMnt: Boolean = false,
    block: Shell.() -> T
): T {
    return createRootShell(globalMnt).use(block)
}

fun Uri.getFileName(context: Context): String? {
    var fileName: String? = null
    val contentResolver: ContentResolver = context.contentResolver
    val cursor: Cursor? = contentResolver.query(this, null, null, null, null)
    cursor?.use {
        if (it.moveToFirst()) {
            fileName = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        }
    }
    return fileName
}

fun createRootShellBuilder(globalMnt: Boolean = false): Shell.Builder {
    return Shell.Builder.create().run {
        val cmd = buildString {
            append("${getFujiDaemonPath()} debug su")
            if (globalMnt) append(" -g")
            append(" || ")
            append("su")
            if (globalMnt) append(" --mount-master")
            append(" || ")
            append("sh")
        }
        setCommands("sh", "-c", cmd)
    }
}

fun createRootShell(globalMnt: Boolean = false): Shell {
    return runCatching {
        createRootShellBuilder(globalMnt).build()
    }.getOrElse { e ->
        Log.w(TAG, "su failed: ", e)
        Shell.Builder.create().apply {
            if (globalMnt) setFlags(Shell.FLAG_MOUNT_MASTER)
        }.build()
    }
}

fun execFujisud(args: String, newShell: Boolean = false, globalMnt: Boolean = false): Boolean {
    return if (newShell) {
        withNewRootShell(globalMnt = globalMnt) {
            ShellUtils.fastCmdResult(this, "${getFujiDaemonPath()} $args")
        }
    } else {
        ShellUtils.fastCmdResult("${getFujiDaemonPath()} $args")
    }
}

suspend fun getFeatureStatus(feature: String): String = withContext(Dispatchers.IO) {
    val shell = createRootShell(true)
    
    val out = shell.newJob()
        .add("${getFujiDaemonPath()} feature check $feature").to(ArrayList<String>(), null).exec().out
    out.firstOrNull()?.trim().orEmpty()
}

suspend fun getFeaturePersistValue(feature: String): Long? = readFeatureValue("--config $feature")

// Current value in kernel
suspend fun getFeatureValue(feature: String): Long? = readFeatureValue(feature)

private suspend fun readFeatureValue(args: String): Long? = withContext(Dispatchers.IO) {
    val shell = createRootShell(true)
    
    val out = shell.newJob()
        .add("${getFujiDaemonPath()} feature get $args").to(ArrayList<String>(), null).exec().out
    val valueLine = out.firstOrNull { it.trim().startsWith("Value:") } ?: return@withContext null
    valueLine.substringAfter("Value:").trim().toLongOrNull()
}

fun install() {
    val start = SystemClock.elapsedRealtime()
    val libadbroot = File(fujiApp.applicationInfo.nativeLibraryDir, "libadbroot.so").absolutePath
    val result = execFujisud("install --libadbroot $libadbroot", true)
    Log.w(TAG, "install result: $result, cost: ${SystemClock.elapsedRealtime() - start}ms")
}

fun listModules(): String {
    val out =
        Shell.cmd("${getFujiDaemonPath()} module list").to(ArrayList(), null).exec().out
    return out.joinToString("\n").ifBlank { "[]" }
}

fun getModuleCount(): Int {
    return runCatching {
        JSONArray(listModules()).length()
    }.getOrDefault(0)
}

fun getSuperuserCount(): Int {
    return Natives.getSuperuserCount()
}

fun toggleModule(id: String, enable: Boolean): Boolean {
    val cmd = if (enable) {
        "module enable $id"
    } else {
        "module disable $id"
    }
    val result = execFujisud(cmd, true)
    Log.i(TAG, "$cmd result: $result")
    return result
}

fun uninstallModule(id: String): Boolean {
    val cmd = "module uninstall $id"
    val result = execFujisud(cmd, true)
    Log.i(TAG, "uninstall module $id result: $result")
    return result
}

fun restoreModule(id: String): Boolean {
    val cmd = "module restore $id"
    val result = execFujisud(cmd, true)
    Log.i(TAG, "restore module $id result: $result")
    return result
}

fun getSelinuxEnforce(): Boolean? {
    return runCatching {
        val out = ShellUtils.fastCmd("getenforce").trim()
        when {
            out.equals("Enforcing", ignoreCase = true) -> true
            out.equals("Permissive", ignoreCase = true) -> false
            else -> null
        }
    }.getOrNull()
}

fun setSelinuxEnforce(enforce: Boolean): Boolean {
    return runCatching {
        val valStr = if (enforce) "1" else "0"
        ShellUtils.fastCmdResult("setenforce $valStr")
    }.getOrDefault(false)
}

// AK3 flashers emit ANSI color codes (e.g. the bright-yellow NOSTALGIC
// banner); strip CSI sequences so the in-app console stays clean while
// recovery consoles still render the colors.
private val ansiCsiRegex = Regex("\u001B\\[[0-9;:]*[A-Za-z]")

private fun processUiPrintLine(s: String?): Pair<Int, String?> {
    if (s == null) {
        return Pair(1,null)
    }

    val check1 = s.startsWith("ui_print")
    val trimmed = s.trim()
    val check2 = trimmed.startsWith("ui_print")
    if (!check1 && check2) return Pair(1,null)

    return if(check1) {
        Pair(1,trimmed.drop(8).dropWhile { it.isWhitespace() }.replace(ansiCsiRegex, ""))
    }
    else {
        Pair(2, trimmed.replace(ansiCsiRegex, ""))
    }
}

private fun flashWithIO_ak3(
    cmd: String,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): Shell.Result {

    val stdoutCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            val (type, text) = processUiPrintLine(s)
            if(type == 1) {
                text?.let(onStdout)
            } else {
                text?.let(onStderr)
            }
        }
    }

    val stderrCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStderr(s ?: "")
        }
    }

    return withNewRootShell {
        newJob().add(cmd).to(stdoutCallback, stderrCallback).exec()
    }
}

private fun flashWithIO(
    cmd: String,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): Shell.Result {

    val stdoutCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStdout(s ?: "")
        }
    }

    val stderrCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStderr(s ?: "")
        }
    }

    return withNewRootShell {
        newJob().add(cmd).to(stdoutCallback, stderrCallback).exec()
    }
}

fun flashModule(
    uri: Uri,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    val resolver = fujiApp.contentResolver
    with(resolver.openInputStream(uri)) {
        val file = File(fujiApp.cacheDir, "module.zip")
        file.outputStream().use { output ->
            this?.copyTo(output)
        }
        val cmd = "module install ${file.absolutePath}"
        val result = flashWithIO("${getFujiDaemonPath()} $cmd", onStdout, onStderr)
        Log.i("FujiSU", "install module $uri result: $result")

        val showReboot = result.isSuccess && moduleNeedsReboot(file)
        file.delete()

        return FlashResult(result, showReboot)
    }
}

private val MODULE_ID_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9._-]+$")

// A hot installed module goes live without leaving the "update" flag behind
private fun moduleNeedsReboot(zip: File): Boolean {
    val id = runCatching {
        ZipFile(zip).use { archive ->
            val entry = archive.getEntry("module.prop") ?: return@use null
            archive.getInputStream(entry).bufferedReader().useLines { lines ->
                lines.map { it.trim() }.firstOrNull { it.startsWith("id=") }?.substringAfter('=')?.trim()
            }
        }
    }.getOrNull()
    if (id == null || !MODULE_ID_REGEX.matches(id)) return true
    val dir = "/data/adb/modules/$id"
    // Any failure to check counts as needing a reboot
    return !ShellUtils.fastCmdResult("[ -d $dir ] && [ ! -e $dir/update ]")
}

fun runModuleAction(
    moduleId: String, onStdout: (String) -> Unit, onStderr: (String) -> Unit
): Boolean {
    if (!MODULE_ID_REGEX.matches(moduleId)) {
        Log.e(TAG, "runModuleAction: rejecting invalid module id: $moduleId")
        return false
    }
    val shell = createRootShell(true)

    val stdoutCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStdout(s ?: "")
        }
    }

    val stderrCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStderr(s ?: "")
        }
    }

    val result = shell.newJob().add("${getFujiDaemonPath()} module action '$moduleId'")
        .to(stdoutCallback, stderrCallback).exec()
    Log.i("FujiSU", "Module runAction result: $result")

    return result.isSuccess
}

fun restoreBoot(
    onStdout: (String) -> Unit, onStderr: (String) -> Unit
): FlashResult {
    val result = flashWithIO("${getFujiDaemonPath()} boot-restore -f", onStdout, onStderr)
    return FlashResult(result)
}

fun uninstallPermanently(
    onStdout: (String) -> Unit, onStderr: (String) -> Unit
): FlashResult {
    val result = flashWithIO("${getFujiDaemonPath()} uninstall --package-name ${BuildConfig.APPLICATION_ID}", onStdout, onStderr)
    return FlashResult(result)
}

/**
 * Load the FujiSU kernel module into the running kernel (late-load).
 * Activates FujiSU immediately without a reboot. KMI is auto-detected
 * by fujisud; --allow-shell mirrors the install screen's advanced option.
 */
fun lateLoadFujiSU(
    allowShell: Boolean,
    onStdout: (String) -> Unit, onStderr: (String) -> Unit
): FlashResult {
    var cmd = "late-load --package-name ${BuildConfig.APPLICATION_ID}"
    if (allowShell) {
        cmd += " --allow-shell"
    }
    val result = flashWithIO("${getFujiDaemonPath()} $cmd", onStdout, onStderr)
    return FlashResult(result)
}

@Parcelize
sealed class LkmSelection : Parcelable {
    data class LkmUri(val uri: Uri) : LkmSelection()
    data class KmiString(val value: String) : LkmSelection()
    data object KmiNone : LkmSelection()
}

fun installBoot(
    bootUri: Uri?,
    lkm: LkmSelection,
    ota: Boolean,
    allowShell: Boolean,
    enableAdb: Boolean,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
): FlashResult {
    val resolver = fujiApp.contentResolver

    val bootFile = bootUri?.let { uri ->
        with(resolver.openInputStream(uri)) {
            val bootFile = File(fujiApp.cacheDir, "boot.img")
            bootFile.outputStream().use { output ->
                this?.copyTo(output)
            }

            bootFile
        }
    }

    var cmd = "boot-patch"

    cmd += if (bootFile == null) {
        // no boot.img, use -f to force install
        " -f"
    } else {
        " -b ${bootFile.absolutePath}"
    }

    if (allowShell) {
        cmd += " --allow-shell"
    }

    if (enableAdb) {
        cmd += " --enable-adbd"
    }

    if (ota) {
        cmd += " -u"
    }

    var lkmFile: File? = null
    when (lkm) {
        is LkmSelection.LkmUri -> {
            lkmFile = with(resolver.openInputStream(lkm.uri)) {
                val file = File(fujiApp.cacheDir, "fujisu-tmp-lkm.ko")
                file.outputStream().use { output ->
                    this?.copyTo(output)
                }

                file
            }
            cmd += " -m ${lkmFile.absolutePath}"
        }

        is LkmSelection.KmiString -> {
            cmd += " --kmi ${lkm.value}"
        }

        LkmSelection.KmiNone -> {
            // do nothing
        }
    }

    // output dir
    val downloadsDir =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    cmd += " -o $downloadsDir"

    val result = flashWithIO("${getFujiDaemonPath()} $cmd", onStdout, onStderr)
    Log.i("FujiSU", "install boot result: ${result.isSuccess}")

    bootFile?.delete()
    lkmFile?.delete()

    // if boot uri is empty, it is direct install, when success, we should show reboot button
    return FlashResult(result, bootUri == null && result.isSuccess)
}

fun reboot(reason: String = "") {
    if (reason == "soft-reboot") {
        // fujisud (userspace)
        com.fujisu.manager.ui.util.execFujisud("soft-reboot", true, true)
        return
    }

    if (reason == "recovery") {
        // KEYCODE_POWER = 26, hide incorrect "Factory data reset" message
        ShellUtils.fastCmdResult("/system/bin/input keyevent 26")
    }
    ShellUtils.fastCmdResult("/system/bin/svc power reboot $reason || /system/bin/reboot $reason")
}

fun flashAnyKernelZip(
    uri: Uri,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    val resolver = fujiApp.contentResolver

    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val tmpFile = File(fujiApp.cacheDir, "anykernel_${timestamp}.zip")
    resolver.openInputStream(uri).use { input ->
        tmpFile.outputStream().use { out ->
            input?.copyTo(out)
        }
    }

    val destZip = tmpFile.absolutePath
    val destZipName = File(destZip).name
    val destDirFile = File(fujiApp.cacheDir, "anykernel3_${timestamp}")
    val destDir = destDirFile.absolutePath

    // Validate that the zip contains the required META-INF installer script
    val hasInstaller = runCatching {
        java.util.zip.ZipFile(tmpFile).use { zip ->
            zip.getEntry("META-INF/com/google/android/update-binary") != null
        }
    }.getOrDefault(false)

    if (!hasInstaller) {
        tmpFile.delete()
        val errMsg = "Invalid AnyKernel3 zip: META-INF/com/google/android/update-binary not found!"
        onStderr(errMsg)
        return FlashResult(1, "", false)
    }

    val cmd = """
                mkdir -p '$destDir' && \
                $BUSYBOX unzip -p -o '$destZip' "META-INF/com/google/android/update-binary" > '$destDir/update-binary' 2>/dev/null && \
                cp '$destZip' '$destDir/$destZipName' 2>/dev/null || true && \
                $BUSYBOX chmod 755 '$destDir/update-binary' && \
                $BUSYBOX chown root:root '$destDir/update-binary' && \
                (cd '$destDir' && \
                    if [ -f './update-binary' ]; then \
                        AKHOME='$destDir/tmp' $BUSYBOX ash '$destDir/update-binary' 3 1 '$destDir/$destZipName'; \
                    else \
                        echo 'No installer script found' >&2; exit 1; \
                    fi)
            """.trimIndent().replace(Regex("\\s+\\\\\\s*"), " ")

    val result = flashWithIO_ak3(cmd, onStdout, onStderr)
    try {
        return FlashResult(result, result.isSuccess)
    } finally {
        try {
            runCatching {
                createRootShell(true).use { sh ->
                    sh.newJob().add("rm -rf '$destDir' '$destZip'").exec()
                }
            }
        } catch (_: Throwable) {
        }
    }
}

private const val PAYLOAD_DUMPER = "/data/adb/ksu/bin/payload-dumper"

/**
 * Extract a boot / init_boot / vendor_boot image from a downloaded full OTA
 * zip (payload.bin) or factory image zip (plain partition images). Returns
 * the extracted image file, or null when the archive has no recognizable
 * boot image. Extraction of payload zips runs the bundled payload-dumper
 * (shipped inside fujisud, extracted to the tools dir at boot).
 */
suspend fun extractBootImageFromZip(
    zipUri: Uri,
    onLog: (String) -> Unit = {}
): File? = withContext(Dispatchers.IO) {
    val resolver = fujiApp.contentResolver
    val tmpZip = File(fujiApp.cacheDir, "fujisu-ota-${SystemClock.uptimeMillis()}.zip")
    runCatching {
        resolver.openInputStream(zipUri)?.use { input ->
            tmpZip.outputStream().use { output -> input.copyTo(output) }
        }
    }.getOrNull() ?: return@withContext null

    try {
        val entryNames = runCatching {
            ZipFile(tmpZip).use { zip ->
                zip.entries().asSequence().map { it.name }.toList()
            }
        }.getOrNull() ?: return@withContext null

        fun findEntry(vararg simple: String): String? {
            val lower = entryNames.map { it.lowercase(Locale.US) }
            return simple.firstNotNullOfOrNull { img ->
                entryNames.firstOrNull { it.equals(img, true) }
                    ?: entryNames.getOrNull(lower.indexOfFirst { it.endsWith("/" + img.lowercase(Locale.US)) })
            }
        }

        // Pass 1: factory-image style archives carry plain partition images.
        val directEntry = findEntry("init_boot.img", "boot.img", "vendor_boot.img")
        if (directEntry != null) {
            val imgName = directEntry.substringAfterLast('/')
            val out = File(fujiApp.cacheDir, "fujisu-img-$imgName")
            ZipFile(tmpZip).use { zip ->
                zip.getInputStream(zip.getEntry(directEntry)).use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                }
            }
            onLog("Extracted $imgName from archive")
            return@withContext out
        }

        // Pass 2: OTA zips carry payload.bin; dump only the small partitions.
        if (findEntry("payload.bin") != null) {
            onLog("payload.bin detected, extracting boot partitions…")
            val outDir = File(fujiApp.cacheDir, "fujisu-payload-${SystemClock.uptimeMillis()}").apply { mkdirs() }

            if (!SuFile(PAYLOAD_DUMPER).exists()) {
                // Force-extract the embedded tool (e.g. first boot after update).
                ShellUtils.fastCmd(
                    "${getFujiDaemonPath()} ExtractBinary payload-dumper ${PAYLOAD_DUMPER}.tmp && mv ${PAYLOAD_DUMPER}.tmp ${PAYLOAD_DUMPER} || rm -f ${PAYLOAD_DUMPER}.tmp"
                )
            }
            if (!SuFile(PAYLOAD_DUMPER).exists()) {
                onLog("payload-dumper is not available on this architecture")
                return@withContext null
            }

            val partitions = if (isInitBoot()) "init_boot,boot,vendor_boot" else "boot,vendor_boot"
            val cmd = "chmod 755 $PAYLOAD_DUMPER; cd ${outDir.absolutePath.shellQuote()} && $PAYLOAD_DUMPER extract ${tmpZip.absolutePath.shellQuote()} -p $partitions"
            val result = flashWithIO(cmd, onLog, onLog)
            if (!result.isSuccess) return@withContext null

            val preferred = if (isInitBoot()) listOf("init_boot", "boot", "vendor_boot") else listOf("boot", "vendor_boot")
            val img = outDir.listFiles()?.firstOrNull { f ->
                preferred.any { p -> f.name.equals("$p.img", true) || f.name.equals(p, true) }
            }
            if (img != null) onLog("Extracted ${img.name}")
            return@withContext img
        }

        null
    } finally {
        tmpZip.delete()
    }
}

fun rootAvailable() = Shell.isAppGrantedRoot() == true

fun isInitBoot(): Boolean {
    return !Os.uname().release.contains("android12-")
}

suspend fun getCurrentKmi(): String = withContext(Dispatchers.IO) {
    val cmd = "boot-info current-kmi"
    ShellUtils.fastCmd("${getFujiDaemonPath()} $cmd")
}

suspend fun getSupportedKmis(): List<String> = withContext(Dispatchers.IO) {
    val cmd = "boot-info supported-kmis"
    val out = Shell.cmd("${getFujiDaemonPath()} $cmd").to(ArrayList(), null).exec().out
    out.filter { it.isNotBlank() }.map { it.trim() }
}

fun loadSusfsGuardLkm(kmi: String? = null): Boolean {
    val args = buildString {
        append("susfs load")
        if (kmi != null) {
            require(kmi.matches(Regex("[A-Za-z0-9._-]+"))) { "Invalid KMI: $kmi" }
            append(" --kmi ")
            append(kmi)
        }
    }
    return execFujisud(args, newShell = true, globalMnt = true)
}

fun unloadSusfsGuardLkm(): Boolean =
    execFujisud("susfs unload", newShell = true, globalMnt = true)

suspend fun isSusfsGuardLkmLoaded(): Boolean = withContext(Dispatchers.IO) {
    createRootShell(true).newJob()
        .add("test -d /sys/module/susfs_guard_lkm")
        .exec()
        .isSuccess
}

suspend fun getSusfsAutoLoadEnabled(): Boolean = withContext(Dispatchers.IO) {
    val shell = createRootShell(true)
    val result = shell.newJob()
        .add("${getFujiDaemonPath()} susfs autoload status")
        .to(ArrayList<String>(), null)
        .exec()
    result.isSuccess && result.out.any { it.trim() == "enabled" }
}

fun setSusfsAutoLoadEnabled(enabled: Boolean, fallbackKmi: String? = null): Boolean {
    val args = if (enabled) {
        require(fallbackKmi != null && fallbackKmi.matches(Regex("[A-Za-z0-9._-]+"))) {
            "A valid KMI is required to enable SUSFS auto-load"
        }
        "susfs autoload enable --kmi $fallbackKmi"
    } else {
        "susfs autoload disable"
    }
    return execFujisud(args, newShell = true, globalMnt = true)
}

suspend fun isAbDevice(): Boolean = withContext(Dispatchers.IO) {
    val cmd = "boot-info is-ab-device"
    ShellUtils.fastCmd("${getFujiDaemonPath()} $cmd").trim().toBoolean()
}

suspend fun getDefaultPartition(): String = withContext(Dispatchers.IO) {
    if (rootAvailable()) {
        val cmd = "boot-info default-partition"
        ShellUtils.fastCmd("${getFujiDaemonPath()} $cmd").trim()
    } else {
        if (!Os.uname().release.contains("android12-")) "init_boot" else "boot"
    }
}

suspend fun getSlotSuffix(ota: Boolean): String = withContext(Dispatchers.IO) {
    val cmd = if (ota) {
        "boot-info slot-suffix --ota"
    } else {
        "boot-info slot-suffix"
    }
    ShellUtils.fastCmd("${getFujiDaemonPath()} $cmd").trim()
}

suspend fun getAvailablePartitions(): List<String> = withContext(Dispatchers.IO) {
    val shell = createRootShell(true)
    val cmd = "boot-info available-partitions"
    val out = shell.newJob().add("${getFujiDaemonPath()} $cmd").to(ArrayList(), null).exec().out
    out.filter { it.isNotBlank() }.map { it.trim() }
}

fun hasMagisk(): Boolean {
    val result = ShellUtils.fastCmdResult("which magisk")
    Log.i(TAG, "has magisk: $result")
    return result
}

fun isSepolicyValid(rules: String?): Boolean {
    if (rules == null) {
        return true
    }
    val result =
        Shell.cmd("${getFujiDaemonPath()} sepolicy check ${rules.shellQuote()}").to(ArrayList(), null)
            .exec()
    return result.isSuccess
}

fun getSepolicy(pkg: String): String {
    val result =
        Shell.cmd("${getFujiDaemonPath()} profile get-sepolicy ${pkg.shellQuote()}").to(ArrayList(), null)
            .exec()
    Log.i(TAG, "code: ${result.code}, out: ${result.out}, err: ${result.err}")
    return result.out.joinToString("\n")
}

fun setSepolicy(pkg: String, rules: String): Boolean {
    val result = Shell.cmd("${getFujiDaemonPath()} profile set-sepolicy ${pkg.shellQuote()} ${rules.shellQuote()}")
        .to(ArrayList(), null).exec()
    Log.i(TAG, "set sepolicy result: ${result.code}")
    return result.isSuccess
}

fun listAppProfileTemplates(): List<String> {
    return Shell.cmd("${getFujiDaemonPath()} profile list-templates").to(ArrayList(), null)
        .exec().out
}

fun getAppProfileTemplate(id: String): String {
    return Shell.cmd("${getFujiDaemonPath()} profile get-template ${id.shellQuote()}")
        .to(ArrayList(), null).exec().out.joinToString("\n")
}

fun getFileName(context: Context, uri: Uri): String {
    var name = context.getString(R.string.module_unknown)
    if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
        val cursor: Cursor? = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                name = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            }
        }
    } else if (uri.scheme == "file") {
        name = uri.lastPathSegment ?: context.getString(R.string.module_unknown)
    }
    return name
}

fun currentMountSystem(): String {
    val result = ShellUtils.fastCmd("${getFujiDaemonPath()} module mount").trim()
    return result.substringAfter(":").substringAfter(" ").trim()
}

fun getModuleSize(dir: File): Long {
    val result = ShellUtils.fastCmd("$BUSYBOX du -sb '${dir.absolutePath}' | awk '{print $1}'").trim()
    return result.toLongOrNull() ?: 0L
}

fun isSuCompatDisabled(): Boolean {
    return !Natives.isSuEnabled()
}

fun zygiskRequired(dir: File): Boolean {
    return (SuFile(dir, "zygisk").listFiles()?.size ?: 0) > 0
}

fun isZygiskImpl(dir: File): Boolean {
    return SuFile(dir, "bin/zygiskd").exists() || SuFile(dir, "bin/zygiskd64").exists()
}

fun refreshActivity(context: Context) {
    if (context is Activity) {
        context.recreate()
    }
}

fun restartActivity(context: Context) {
    val packageManager = context.packageManager
    val intent = packageManager.getLaunchIntentForPackage(context.packageName)
    intent?.addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK or
        Intent.FLAG_ACTIVITY_CLEAR_TASK or
        Intent.FLAG_ACTIVITY_CLEAR_TOP
    )
    context.startActivity(intent)
    if (context is Activity) {
        context.finish()
    }
}

fun getSuSFS(): String {
    return ShellUtils.fastCmd("${getFujiDaemonPath()} susfs support")
}

fun getSuSFSVersion(): String {
    return ShellUtils.fastCmd("${getFujiDaemonPath()} susfs version")
}

fun getSuSFSVariant(): String {
    return ShellUtils.fastCmd("${getFujiDaemonPath()} susfs variant")
}

fun getSuSFSFeatures(): String {
    return ShellUtils.fastCmd("${getFujiDaemonPath()} susfs features")
}

fun getMetaModule(): String {
    return ShellUtils.fastCmd("${getFujiDaemonPath()} module metamodule")
}

fun setAppProfileTemplate(id: String, template: String): Boolean {
    val cmd = """${getFujiDaemonPath()} profile set-template ${id.shellQuote()} ${template.shellQuote()}"""
    return Shell.cmd(cmd)
        .to(ArrayList(), null).exec().isSuccess
}

fun deleteAppProfileTemplate(id: String): Boolean {
    return Shell.cmd("${getFujiDaemonPath()} profile delete-template ${id.shellQuote()}")
        .to(ArrayList(), null).exec().isSuccess
}

fun forceStopApp(packageName: String) {
    val result = Shell.cmd("am force-stop $packageName").exec()
    Log.i(TAG, "force stop $packageName result: $result")
}

fun launchApp(packageName: String) {
    val result =
        Shell.cmd("cmd package resolve-activity --brief $packageName | tail -n 1 | xargs cmd activity start-activity -n")
            .exec()
    Log.i(TAG, "launch $packageName result: $result")
}

fun restartApp(packageName: String) {
    forceStopApp(packageName)
    launchApp(packageName)
}

fun getRiskStatus(): Boolean? {
    return runCatching {
        val out = ShellUtils
            .fastCmd("${getFujiDaemonPath()} module risk status")
            .trim()

        when {
            out.equals("Enabled", ignoreCase = true) -> true
            out.equals("Disabled", ignoreCase = true) -> false
            else -> null
        }
    }.getOrNull()
}

fun setRisk(enabled: Boolean): Boolean {
    return runCatching {
        val command = if (enabled) "enable" else "disable"

        ShellUtils.fastCmdResult(
            "${getFujiDaemonPath()} module risk $command"
        )
    }.getOrDefault(false)
}

fun nonRootShell(command: String): Boolean {
    val process = ProcessBuilder("sh", "-c", command)
        .redirectErrorStream(true)
        .start()
    process.inputStream.bufferedReader().readText()
    return process.waitFor() == 0
}
