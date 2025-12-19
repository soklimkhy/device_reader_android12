package com.example.device_reader

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import com.example.device_reader.ui.theme.Device_ReaderTheme
import java.io.File
import java.io.FileReader
import java.net.Inet4Address
import java.net.NetworkInterface
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.opengles.GL10

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Device_ReaderTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    DeviceInfoScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun DeviceInfoScreen(modifier: Modifier = Modifier) {
    val info = collectDeviceInfo()
    Text(
        text = info,
        modifier = modifier
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    )
}

fun collectDeviceInfo(): String {
    val results = mutableListOf<Pair<String, Boolean>>()
    val sb = StringBuilder()
    val context = App.instance

    // ===========================
    // 1. IDENTITY & NETWORK (NEW!)
    // ===========================
    sb.append("=== IDENTITY & NETWORK ===\n")

    // IP Address
    val ipAddr = getLocalIpAddress()
    sb.append("IP Address: $ipAddr\n")

    // MAC Address (Often blocked in Android 10+)
    val macAddr = getMacAddress()
    sb.append("MAC Address: $macAddr\n")

    // IMEI & Serial (Requires Permission)
    val imei = getImei(context)
    val serial = getDeviceSerial(context)
    sb.append("IMEI: $imei\n")
    sb.append("Serial No: $serial\n")

    // Sim Operator (Useful to detect 'Android' carrier)
    val operator = getSimOperator(context)
    sb.append("Carrier: $operator\n\n")

    // ===========================
    // 2. BASIC BUILD INFO
    // ===========================
    sb.append("=== BUILD INFO ===\n")
    sb.append("MODEL: ${Build.MODEL}\n")
    sb.append("MANUFACTURER: ${Build.MANUFACTURER}\n")
    sb.append("BRAND: ${Build.BRAND}\n")
    sb.append("DEVICE: ${Build.DEVICE}\n")
    sb.append("FINGERPRINT: ${Build.FINGERPRINT}\n")

    val testKeys = Build.TAGS?.contains("test-keys") == true
    sb.append("Is Test-Keys: $testKeys\n\n")
    results.add("Test-Keys Build" to testKeys)

    // ===========================
    // 3. HARDWARE (CPU & MEMORY)
    // ===========================
    sb.append("=== CPU & MEMORY ===\n")
    val cpuName = getCpuName()
    val arch = System.getProperty("os.arch") ?: "unknown"
    val cores = Runtime.getRuntime().availableProcessors()
    val totalRam = getTotalRAM(context)

    val isX86 = arch.contains("x86") || cpuName.contains("Intel", true) || cpuName.contains("AMD", true)
    val lowRam = totalRam < 3

    sb.append("CPU Name: $cpuName\n")
    sb.append("Arch: $arch\n")
    sb.append("Cores: $cores\n")
    sb.append("Total RAM: ${totalRam}GB\n")
    sb.append("Suspicious CPU/RAM: ${isX86 || lowRam}\n\n")

    results.add("x86/Intel CPU" to isX86)
    results.add("Low RAM (<3GB)" to lowRam)

    // ===========================
    // 4. GRAPHICS (GPU)
    // ===========================
    sb.append("=== GPU / GRAPHICS ===\n")
    val gpuRenderer = getGpuRenderer()
    val isFakeGpu = isEmulatorGpu(gpuRenderer)

    sb.append("Renderer: $gpuRenderer\n")
    sb.append("Suspicious GPU: $isFakeGpu\n\n")
    results.add("Fake/Emulator GPU" to isFakeGpu)

    // ===========================
    // 5. AUTOMATION & SECURITY
    // ===========================
    sb.append("=== AUTOMATION RISK ===\n")
    val adbEnabled = isAdbEnabled(context)
    val devOptions = isDevOptionsEnabled(context)
    val vpnActive = isVpnActive(context)

    sb.append("USB Debugging: $adbEnabled\n")
    sb.append("Dev Options: $devOptions\n")
    sb.append("VPN Active: $vpnActive\n\n")

    results.add("ADB Enabled" to adbEnabled)
    results.add("VPN Active" to vpnActive)

    // ===========================
    // 6. ROOT & INTEGRITY
    // ===========================
    sb.append("=== ROOT & INTEGRITY ===\n")
    val su = hasSuBinary()
    val memoryMod = checkMemoryMaps()
    val unlocked = isBootloaderUnlocked()
    val permissive = isSelinuxPermissive()

    sb.append("SU Binary: $su\n")
    sb.append("Memory Injection: $memoryMod\n")
    sb.append("Bootloader Unlocked: $unlocked\n")
    sb.append("SELinux Permissive: $permissive\n\n")

    results.add("SU Binary" to su)
    results.add("Memory Injection" to memoryMod)
    results.add("Bootloader Unlocked" to unlocked)
    results.add("SELinux Permissive" to permissive)

    // ===========================
    // FINAL VERDICT
    // ===========================
    val score = results.count { it.second }
    val verdict = when {
        score >= 4 -> "❌ HIGH RISK"
        score >= 1 -> "⚠️ SUSPICIOUS"
        else -> "✅ SAFE / CLEAN"
    }

    sb.append("=== FINAL VERDICT ===\n")
    sb.append("Risk Score: $score / ${results.size}\n")
    sb.append("Result: $verdict\n")

    return sb.toString()
}

// ----------------------------------------------------
//                  NEW FUNCTIONS
// ----------------------------------------------------

fun getLocalIpAddress(): String {
    try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        for (intf in interfaces) {
            val addrs = intf.inetAddresses
            for (addr in addrs) {
                if (!addr.isLoopbackAddress && addr is Inet4Address) {
                    return addr.hostAddress ?: "Unknown"
                }
            }
        }
    } catch (e: Exception) { }
    return "No IP Found"
}

fun getMacAddress(): String {
    try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        for (intf in interfaces) {
            if (intf.name.equals("wlan0", ignoreCase = true)) {
                val macBytes = intf.hardwareAddress ?: return "Restricted"
                val res1 = StringBuilder()
                for (b in macBytes) {
                    res1.append(String.format("%02X:", b))
                }
                if (res1.isNotEmpty()) res1.deleteCharAt(res1.length - 1)
                return res1.toString()
            }
        }
    } catch (e: Exception) { }
    return "02:00:00:00:00:00 (Android 10+ Hidden)"
}

@SuppressLint("MissingPermission", "HardwareIds")
fun getImei(context: Context): String {
    if (Build.VERSION.SDK_INT >= 29) return "Restricted by Android 10+"
    if (ActivityCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
        return "Permission Denied"
    }
    return try {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        tm.deviceId ?: "Unavailable"
    } catch (e: Exception) { "Error Reading IMEI" }
}

@SuppressLint("MissingPermission", "HardwareIds")
fun getDeviceSerial(context: Context): String {
    if (Build.VERSION.SDK_INT >= 29) return "Restricted by Android 10+"
    if (ActivityCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
        return "Permission Denied"
    }
    return try {
        if (Build.VERSION.SDK_INT >= 26) Build.getSerial() else Build.SERIAL
    } catch (e: Exception) { "Error Reading Serial" }
}

fun getSimOperator(context: Context): String {
    return try {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val op = tm.networkOperatorName
        if (op.isNullOrEmpty()) "Unknown" else op
    } catch (e: Exception) { "Unknown" }
}

// ----------------------------------------------------
//                  OLD HELPERS (Keep these)
// ----------------------------------------------------

fun getCpuName(): String {
    return try {
        FileReader("/proc/cpuinfo").use { it.readText() }
            .lines()
            .firstOrNull { it.contains("model name", true) || it.contains("Hardware", true) }
            ?: "Unknown"
    } catch (e: Exception) { "Error reading CPU" }
}

fun getTotalRAM(context: Context): Long {
    val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    actManager.getMemoryInfo(memInfo)
    return memInfo.totalMem / (1024 * 1024 * 1024)
}

fun getGpuRenderer(): String {
    return try {
        val egl = EGLContext.getEGL() as EGL10
        val display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
        egl.eglInitialize(display, IntArray(2))
        val configAttribs = intArrayOf(EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE)
        val configs = arrayOfNulls<javax.microedition.khronos.egl.EGLConfig>(1)
        val numConfigs = IntArray(1)
        egl.eglChooseConfig(display, configAttribs, configs, 1, numConfigs)
        val ctxAttribs = intArrayOf(0x3098, 2, EGL10.EGL_NONE)
        val context = egl.eglCreateContext(display, configs[0], EGL10.EGL_NO_CONTEXT, ctxAttribs)
        val surfAttribs = intArrayOf(EGL10.EGL_WIDTH, 1, EGL10.EGL_HEIGHT, 1, EGL10.EGL_NONE)
        val surface = egl.eglCreatePbufferSurface(display, configs[0], surfAttribs)
        egl.eglMakeCurrent(display, surface, surface, context)
        val gl = context.gl as GL10
        val renderer = gl.glGetString(GL10.GL_RENDERER)
        egl.eglDestroySurface(display, surface)
        egl.eglDestroyContext(display, context)
        egl.eglTerminate(display)
        renderer ?: "Unknown"
    } catch (e: Exception) { "Error/OpenGL Failed" }
}

fun isEmulatorGpu(renderer: String): Boolean {
    val r = renderer.lowercase()
    return r.contains("titan") || r.contains("angle") || r.contains("vmware") ||
            r.contains("goldfish") || r.contains("swiftshader")
}

fun isDevOptionsEnabled(context: Context): Boolean {
    return Settings.Global.getInt(context.contentResolver,
        Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0
}

fun isAdbEnabled(context: Context): Boolean {
    return Settings.Global.getInt(context.contentResolver,
        Settings.Global.ADB_ENABLED, 0) != 0
}

fun isVpnActive(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val activeNetwork = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
}

fun hasSuBinary(): Boolean {
    val paths = arrayOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/vendor/bin/su")
    return paths.any { File(it).exists() }
}

fun checkMemoryMaps(): Boolean {
    return try {
        File("/proc/self/maps").useLines { lines ->
            lines.any { it.contains("magisk") || it.contains("zygisk") || it.contains("lsposed") }
        }
    } catch (e: Exception) { false }
}

fun isBootloaderUnlocked(): Boolean {
    return getProp("ro.boot.verifiedbootstate") != "green"
}

fun isSelinuxPermissive(): Boolean {
    return try {
        val p = Runtime.getRuntime().exec("getenforce")
        val mode = p.inputStream.bufferedReader().readLine()
        mode.equals("Permissive", true)
    } catch (e: Exception) { false }
}

fun getProp(name: String): String {
    return try {
        Runtime.getRuntime().exec("getprop $name").inputStream.bufferedReader().readLine() ?: ""
    } catch (e: Exception) { "" }
}