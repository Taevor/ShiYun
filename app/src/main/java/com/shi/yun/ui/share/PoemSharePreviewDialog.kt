package com.shi.yun.ui.share

import android.graphics.Bitmap
import android.graphics.Typeface
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shi.yun.common.log.AppLogger
import com.shi.yun.data.model.ReadingPreferences
import com.shi.yun.data.model.Work
import com.shi.yun.data.repository.CustomFontRepository
import com.shi.yun.ui.theme.LocalAppFontFamily
import com.shi.yun.ui.theme.LocalAppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 诗云作品分享图片独立全屏预览界面 (Dialog)
 *
 * 核心特性：
 * 1. 独立 Dialog 容器，完全不破坏底层阅读页面的任何状态、滚动偏移动量与生命周期；
 * 2. 后台异步渲染高清 Bitmap，提供优雅的中式加载反馈，避免主线程掉帧；
 * 3. 完整呈现长篇与短篇图片，内部平滑滚动，绝不裁切；
 * 4. 底部提供明确的「保存到相册」与「系统分享」两大原生入口；
 * 5. 操作反馈明确，轻量 Toast 提示，重复点击安全防抖。
 */
@Composable
fun PoemSharePreviewDialog(
    work: Work,
    preferences: ReadingPreferences,
    onDismiss: () -> Unit,
    customFontRepository: CustomFontRepository? = null,
    isVertical: Boolean = false,
    isQuote: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appTheme = LocalAppTheme.current
    val activeFont = LocalAppFontFamily.current
    val resolver = LocalFontFamilyResolver.current

    // 解析当前生效的 Android Typeface
    val activeTypeface = remember(preferences.customFontId, activeFont, resolver) {
        val customId = preferences.customFontId
        if (customId != null && customFontRepository != null) {
            val file = customFontRepository.getFontFile(customId)
            if (file != null && file.exists()) {
                try {
                    Typeface.createFromFile(file)
                } catch (_: Exception) {
                    Typeface.SERIF
                }
            } else {
                Typeface.SERIF
            }
        } else {
            val resolved = resolver.resolve(activeFont).value
            (resolved as? Typeface) ?: Typeface.SERIF
        }
    }

    var isGenerating by remember { mutableStateOf(true) }
    var generatedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var generationError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }

    // 后台离线异步生成图片
    LaunchedEffect(work.id, appTheme.themeId, isVertical, isQuote) {
        isGenerating = true
        generationError = null
        try {
            val bmp = withContext(Dispatchers.Default) {
                PoemShareImageGenerator.generateShareBitmap(
                    context = context,
                    work = work,
                    themeDef = appTheme,
                    isVertical = isVertical,
                    typeface = activeTypeface,
                    isQuote = isQuote,
                )
            }
            generatedBitmap = bmp
            isGenerating = false
        } catch (e: Exception) {
            AppLogger.e("Share", "生成分享图片失败", e)
            generationError = e.message ?: "生成分享图片失败"
            isGenerating = false
        }
    }

    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                // 1. 顶部操作栏
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            AppLogger.interaction("SharePreview", "BackButton", "Click", "SUCCESS", "返回阅读页面")
                            onDismiss()
                        },
                        modifier = Modifier.size(48.dp),
                    ) {
                        BackArrowIcon(tint = MaterialTheme.colorScheme.onSurface)
                    }

                    Text(
                        text = "分享预览",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = activeFont),
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    // 保持顶部对称平衡占位
                    Spacer(modifier = Modifier.size(48.dp))
                }

                // 2. 中间图片展示区（支持纵向滚动以完整检阅长篇画卷）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        isGenerating -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(36.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.5.dp,
                                )
                                Text(
                                    text = "正在铺卷作画…",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = activeFont),
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }

                        generationError != null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "画卷生成异常",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = activeFont),
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Button(
                                    onClick = {
                                        isGenerating = true
                                        generationError = null
                                        scope.launch {
                                            try {
                                                val bmp = withContext(Dispatchers.Default) {
                                                    PoemShareImageGenerator.generateShareBitmap(
                                                        context = context,
                                                        work = work,
                                                        themeDef = appTheme,
                                                        isVertical = isVertical,
                                                        typeface = activeTypeface,
                                                        isQuote = isQuote,
                                                    )
                                                }
                                                generatedBitmap = bmp
                                                isGenerating = false
                                            } catch (e: Exception) {
                                                generationError = e.message ?: "生成失败"
                                                isGenerating = false
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text("重新生成", fontFamily = activeFont)
                                }
                            }
                        }

                        generatedBitmap != null -> {
                            val bitmap = generatedBitmap!!
                            val bmpWidth = bitmap.width.toFloat()
                            val bmpHeight = bitmap.height.toFloat()
                            val bmpRatio = bmpWidth / bmpHeight
                            val isLongArticle = bmpHeight > PoemShareImageGenerator.BASE_CANVAS_HEIGHT + 10f

                            BoxWithConstraints(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isLongArticle) {
                                    val scrollState = rememberScrollState()
                                    val displayWidth = minOf(maxWidth - 16.dp, 440.dp)
                                    val displayHeight = displayWidth / bmpRatio

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(scrollState),
                                        contentAlignment = Alignment.TopCenter,
                                    ) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "诗词画卷分享预览",
                                            contentScale = ContentScale.FillBounds,
                                            modifier = Modifier
                                                .size(displayWidth, displayHeight)
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(
                                                    width = 0.8.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                    shape = RoundedCornerShape(8.dp),
                                                ),
                                        )
                                    }
                                } else {
                                    // 统一 9:16 四季主图黄金长方形，按可用视口等比完全缩放居中展示，绝无白边
                                    val availableWidth = (maxWidth - 16.dp).coerceAtLeast(100.dp)
                                    val availableHeight = (maxHeight - 16.dp).coerceAtLeast(100.dp)
                                    val targetHeight = minOf(availableHeight, availableWidth / bmpRatio)
                                    val targetWidth = targetHeight * bmpRatio

                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "诗词画卷分享预览",
                                        contentScale = ContentScale.FillBounds,
                                        modifier = Modifier
                                            .size(targetWidth, targetHeight)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(
                                                width = 0.8.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                shape = RoundedCornerShape(8.dp),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. 底部操作按钮栏
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 保存到相册
                    OutlinedButton(
                        onClick = {
                            val bmp = generatedBitmap ?: return@OutlinedButton
                            if (isSaving) return@OutlinedButton
                            isSaving = true
                            AppLogger.interaction("SharePreview", "SaveButton", "Click", "SUCCESS", "触发保存图片到相册")
                            scope.launch {
                                val result = PoemShareManager.saveImageToGallery(context, bmp, work.title)
                                isSaving = false
                                result.onSuccess {
                                    Toast.makeText(context, "已成功保存高清画卷到相册", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, "保存失败: ${err.message ?: "未知异常"}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        enabled = generatedBitmap != null && !isSaving,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SaveDownloadIcon(tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (isSaving) "正在保存…" else "保存画卷",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = activeFont),
                            )
                        }
                    }

                    // 调用系统分享面板
                    Button(
                        onClick = {
                            val bmp = generatedBitmap ?: return@Button
                            if (isSharing) return@Button
                            isSharing = true
                            AppLogger.interaction("SharePreview", "ShareButton", "Click", "SUCCESS", "唤起系统分享面板")
                            scope.launch {
                                val result = PoemShareManager.shareImage(context, bmp, work.title)
                                isSharing = false
                                result.onFailure { err ->
                                    Toast.makeText(context, "拉起分享失败: ${err.message ?: "未知异常"}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        enabled = generatedBitmap != null && !isSharing,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ShareIcon(tint = MaterialTheme.colorScheme.onPrimary)
                            Text(
                                text = if (isSharing) "准备分享…" else "分享画卷",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = activeFont),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 极简中式返回箭头矢量图标
 */
@Composable
private fun BackArrowIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = Modifier.size(20.dp).then(modifier)) {
        val stroke = 2.dp.toPx()
        val w = size.width
        val h = size.height

        drawLine(
            color = tint,
            start = Offset(w * 0.15f, h * 0.5f),
            end = Offset(w * 0.85f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.15f, h * 0.5f),
            end = Offset(w * 0.45f, h * 0.2f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.15f, h * 0.5f),
            end = Offset(w * 0.45f, h * 0.8f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * 极简中式节点连线分享图标
 */
@Composable
fun ShareIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = Modifier.size(20.dp).then(modifier)) {
        val stroke = 1.8.dp.toPx()
        val w = size.width
        val h = size.height

        val p1 = Offset(w * 0.78f, h * 0.24f) // 右上节点
        val p2 = Offset(w * 0.24f, h * 0.50f) // 左中节点
        val p3 = Offset(w * 0.78f, h * 0.76f) // 右下节点

        drawLine(color = tint, start = p2, end = p1, strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color = tint, start = p2, end = p3, strokeWidth = stroke, cap = StrokeCap.Round)

        val nodeRadius = 2.8.dp.toPx()
        drawCircle(color = tint, radius = nodeRadius, center = p1)
        drawCircle(color = tint, radius = nodeRadius, center = p2)
        drawCircle(color = tint, radius = nodeRadius, center = p3)
    }
}

/**
 * 极简中式保存下载图标
 */
@Composable
fun SaveDownloadIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = Modifier.size(18.dp).then(modifier)) {
        val stroke = 1.8.dp.toPx()
        val w = size.width
        val h = size.height

        // 箭头主杆
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.12f),
            end = Offset(w * 0.5f, h * 0.62f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // 箭头左翼
        drawLine(
            color = tint,
            start = Offset(w * 0.26f, h * 0.40f),
            end = Offset(w * 0.5f, h * 0.62f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // 箭头右翼
        drawLine(
            color = tint,
            start = Offset(w * 0.74f, h * 0.40f),
            end = Offset(w * 0.5f, h * 0.62f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        // 托盘底线
        drawLine(
            color = tint,
            start = Offset(w * 0.16f, h * 0.84f),
            end = Offset(w * 0.84f, h * 0.84f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
