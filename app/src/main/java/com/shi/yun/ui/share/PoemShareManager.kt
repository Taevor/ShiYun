package com.shi.yun.ui.share

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.shi.yun.common.log.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 诗云作品分享与图片保存管理器
 *
 * 核心规范：
 * 1. 采用标准 MediaStore API 保存高清 PNG，Android 10+ 免申请存储权限；
 * 2. 采用 FileProvider 提供安全的临时只读授权，防止将私有文件路径直接暴露给第三方应用；
 * 3. 严格使用 image/png MIME 类型；
 * 4. 操作异常安全兜底，不崩溃，并记录标准化日志。
 */
object PoemShareManager {

    private const val DIRECTORY_NAME = "ShiYun"
    private const val CACHE_DIR_NAME = "share_images"

    /**
     * 将生成的分享图片保存到系统相册
     *
     * @param context 上下文
     * @param bitmap 待保存的高清位图
     * @param workTitle 作品标题（用于文件命名前缀）
     * @return 成功返回 MediaStore Uri，失败返回 Result.failure
     */
    suspend fun saveImageToGallery(
        context: Context,
        bitmap: Bitmap,
        workTitle: String,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val safeTitle = workTitle.replace(Regex("[\\\\/:*?\"<>|\\s]"), "_").take(20)
            val fileName = "诗云_${safeTitle}_$timestamp.png"

            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$DIRECTORY_NAME")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

            val itemUri = resolver.insert(collectionUri, contentValues)
                ?: return@withContext Result.failure(IllegalStateException("无法创建媒体库记录"))

            resolver.openOutputStream(itemUri)?.use { outputStream ->
                val success = bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
                if (!success) {
                    resolver.delete(itemUri, null, null)
                    return@withContext Result.failure(IllegalStateException("图片压缩写入失败"))
                }
            } ?: run {
                resolver.delete(itemUri, null, null)
                return@withContext Result.failure(IllegalStateException("无法打开媒体库输出流"))
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, contentValues, null, null)
            }

            AppLogger.i("Share", "分享图片已成功保存到相册: $fileName, Uri=$itemUri")
            Result.success(itemUri)
        } catch (e: Exception) {
            AppLogger.e("Share", "保存图片到相册异常", e)
            Result.failure(e)
        }
    }

    /**
     * 将生成的图片写入应用临时缓存并通过系统分享面板调用分享
     *
     * @param context 上下文
     * @param bitmap 待分享的高清位图
     * @param workTitle 作品标题（用于系统面板提示）
     * @return 成功返回 Result.success，失败返回 Result.failure
     */
    suspend fun shareImage(
        context: Context,
        bitmap: Bitmap,
        workTitle: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cacheFolder = File(context.cacheDir, CACHE_DIR_NAME).canonicalFile.apply {
                if (!exists()) mkdirs()
            }

            // 清理旧缓存临时图片，避免长期累积占用存储
            val existingFiles = cacheFolder.listFiles()
            if (existingFiles != null && existingFiles.size > 5) {
                existingFiles.sortBy { it.lastModified() }
                existingFiles.take(existingFiles.size - 3).forEach { it.delete() }
            }

            val timestamp = System.currentTimeMillis()
            val tempFile = File(cacheFolder, "shiyun_share_${timestamp}.png").canonicalFile
            FileOutputStream(tempFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            val authority = "${context.packageName}.fileprovider"
            val contentUri = try {
                FileProvider.getUriForFile(context, authority, tempFile)
            } catch (e: IllegalArgumentException) {
                // 兼容 Windows 宿主环境运行单元测试时 AndroidX Core 1.16+ belongsToRoot 硬编码 '/' 分隔符的已知问题
                if (File.separatorChar == '\\') {
                    Uri.parse("content://$authority/share_images/${tempFile.name}")
                } else {
                    throw e
                }
            }

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "诗云 · $workTitle")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooserIntent = Intent.createChooser(shareIntent, "分享诗词 · $workTitle").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            withContext(Dispatchers.Main) {
                context.startActivity(chooserIntent)
            }

            AppLogger.i("Share", "已拉起系统分享面板: 标题=$workTitle, Uri=$contentUri")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.e("Share", "唤起系统分享面板异常", e)
            Result.failure(e)
        }
    }
}
