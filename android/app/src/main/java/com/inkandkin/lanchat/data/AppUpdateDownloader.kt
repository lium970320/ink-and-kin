package com.inkandkin.lanchat.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.inkandkin.lanchat.BuildConfig
import com.inkandkin.lanchat.model.MobileVersionDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal object UpdateIntegrity {
    const val MAX_APK_BYTES = 200L * 1024 * 1024
    fun validateMetadata(version: MobileVersionDto) {
        if (!version.available) throw IOException("当前服务器尚未提供安装包。")
        if (version.sizeBytes !in 1..MAX_APK_BYTES || !version.sha256.orEmpty().matches(Regex("[a-fA-F0-9]{64}"))) {
            throw IOException("服务器缺少有效的安装包大小或校验信息，请在电脑上重新发布安装包。")
        }
    }
    fun verify(version: MobileVersionDto, size: Long, hash: String) {
        validateMetadata(version)
        if (size != version.sizeBytes || !hash.equals(version.sha256, ignoreCase = true)) {
            throw IOException("安装包下载不完整或校验不一致，请重新下载。")
        }
    }
}

internal class AppUpdateDownloader(private val context: Context, client: OkHttpClient) {
    private val downloadClient = client.newBuilder().connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS).callTimeout(5, TimeUnit.MINUTES)
        .retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false).build()

    suspend fun download(base: String, version: MobileVersionDto, isCurrent: () -> Boolean,
                         progress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        UpdateIntegrity.validateMetadata(version)
        val url = UrlResolver.buildApkDownloadUrl(base, version.downloadUrl)
            ?: throw IOException("安装包下载地址与当前服务器不一致。")
        val folder = File(context.cacheDir, "app-updates").apply { mkdirs() }
        val partial = File.createTempFile("update-", ".part", folder)
        var finished: File? = null
        try {
            val call = downloadClient.newCall(Request.Builder().url(url).header("Accept", "application/vnd.android.package-archive").build())
            call.execute().use { response ->
                if (!response.isSuccessful) throw IOException("下载安装包失败（HTTP ${response.code}）。")
                val body = response.body ?: throw IOException("服务器未返回安装包。")
                val hash = MessageDigest.getInstance("SHA-256")
                var total = 0L
                var lastPercent = -1
                body.byteStream().use { input -> partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        if (!isCurrent()) throw IOException("连接已切换，请在当前服务器重新检查更新。")
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > version.sizeBytes || total > UpdateIntegrity.MAX_APK_BYTES) throw IOException("安装包大小与版本信息不一致。")
                        hash.update(buffer, 0, count); output.write(buffer, 0, count)
                        val percent = ((total * 100) / version.sizeBytes).toInt().coerceIn(0, 100)
                        if (percent != lastPercent) { progress(percent); lastPercent = percent }
                    }
                } }
                UpdateIntegrity.verify(version, total, hash.digest().joinToString("") { "%02x".format(it) })
            }
            if (!isCurrent()) throw IOException("连接已切换，请重新下载更新。")
            verifyPackage(partial, version.versionCode)
            val apk = File(folder, partial.nameWithoutExtension + ".apk")
            if (!partial.renameTo(apk)) throw IOException("无法保存已验证的安装包。")
            finished = apk
            apk
        } finally {
            if (finished == null) partial.delete()
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyPackage(file: File, expectedVersion: Int) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: throw IOException("下载的文件不是有效的安卓安装包。")
        val installed = pm.getPackageInfo(context.packageName, flags)
        val version = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else archive.versionCode.toLong()
        if (archive.packageName != context.packageName || version != expectedVersion.toLong() || version <= BuildConfig.VERSION_CODE) {
            throw IOException("安装包的应用标识或版本不匹配，已停止安装。")
        }
        fun signatures(info: android.content.pm.PackageInfo): Set<String> =
            (if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures)
                .orEmpty().map { it.toCharsString() }.toSet()
        val expected = signatures(installed)
        if (expected.isEmpty() || signatures(archive) != expected) throw IOException("安装包签名与当前应用不同，无法覆盖更新。")
    }
}
