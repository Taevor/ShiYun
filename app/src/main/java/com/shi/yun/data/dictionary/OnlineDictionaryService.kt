package com.shi.yun.data.dictionary

import com.shi.yun.common.log.AppLogger
import com.shi.yun.data.model.DictionaryEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.concurrent.TimeUnit

/**
 * 百度汉语在线字典服务
 *
 * 采用 HTTPS 请求百度汉语网页，使用 Jsoup 解析词典内容。
 * 内置 LRU 内存缓存，复用短时间内重复查询的结果，避免冗余网络请求。
 */
class OnlineDictionaryService(
    private val client: OkHttpClient = defaultClient,
    private val cacheSize: Int = 50,
) {
    // 纯 Kotlin/Java 线程安全 LRU 缓存，免除 Android 框架依赖
    private val memoryCache: MutableMap<String, DictionaryEntry> = Collections.synchronizedMap(
        object : LinkedHashMap<String, DictionaryEntry>(cacheSize, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DictionaryEntry>?): Boolean {
                return size > cacheSize
            }
        }
    )

    /**
     * 查询词语释义
     *
     * @param rawKeyword 用户选中的文本或输入的查询词
     * @return [Result] 成功包含 [DictionaryEntry]，失败包含对应异常信息
     */
    suspend fun query(rawKeyword: String): Result<DictionaryEntry> = withContext(Dispatchers.IO) {
        val cleanKeyword = cleanKeyword(rawKeyword)
        if (cleanKeyword.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("查询内容不能为空"))
        }

        // 1. 检查内存缓存
        memoryCache.get(cleanKeyword)?.let { cached ->
            AppLogger.d(TAG, "从内存缓存命中词典条目: $cleanKeyword")
            return@withContext Result.success(cached)
        }

        // 2. 发起网络请求
        try {
            val encoded = URLEncoder.encode(cleanKeyword, StandardCharsets.UTF_8.name())
            val url = "$BASE_URL$encoded"
            AppLogger.d(TAG, "发起在线字典查询: $cleanKeyword -> $url")

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    AppLogger.w(TAG, "字典查询 HTTP 异常: ${response.code} $cleanKeyword")
                    return@withContext Result.failure(IOException("查询异常 (HTTP ${response.code})"))
                }

                val html = response.body?.string()
                if (html.isNullOrBlank()) {
                    AppLogger.w(TAG, "字典查询返回空响应: $cleanKeyword")
                    return@withContext Result.failure(IOException("未获取到词典数据"))
                }

                val entry = BaiduHanyuParser.parse(cleanKeyword, html)
                if (entry == null || entry.definitions.isEmpty()) {
                    AppLogger.i(TAG, "未找到有效释义: $cleanKeyword")
                    return@withContext Result.failure(NoSuchElementException("未找到「$cleanKeyword」的相关释义"))
                }

                // 存入内存缓存
                memoryCache.put(cleanKeyword, entry)
                AppLogger.d(TAG, "词典查询成功: $cleanKeyword (${entry.definitions.size} 条释义)")
                Result.success(entry)
            }
        } catch (e: UnknownHostException) {
            AppLogger.w(TAG, "网络不可用: $cleanKeyword", e)
            Result.failure(IOException("网络不可用，请检查网络连接", e))
        } catch (e: SocketTimeoutException) {
            AppLogger.w(TAG, "网络请求超时: $cleanKeyword", e)
            Result.failure(IOException("网络请求超时，请稍后重试", e))
        } catch (e: IOException) {
            AppLogger.w(TAG, "网络通信异常: $cleanKeyword", e)
            Result.failure(IOException("网络通信异常，请稍后重试", e))
        } catch (e: Exception) {
            AppLogger.e(TAG, "词典解析异常: $cleanKeyword", e)
            Result.failure(e)
        }
    }

    /**
     * 清理查询关键词中的标点符号与多余空白
     */
    private fun cleanKeyword(raw: String): String {
        return raw.trim()
            .replace("[，。！？；：、“”‘’（）《》〈〉…—\\s\\p{Punct}]".toRegex(), "")
    }

    companion object {
        private const val TAG = "OnlineDictionaryService"
        private const val BASE_URL = "https://dict.baidu.com/s?wd="

        // 统一使用爬虫 User-Agent，百度服务端会直接返回服务端渲染的完整 HTML，不会重定向到客户端 Vue SPA 页面
        private const val USER_AGENT =
            "Mozilla/5.0 (compatible; Baiduspider/2.0; +http://www.baidu.com/search/spider.html)"

        private val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }

        val instance: OnlineDictionaryService by lazy {
            OnlineDictionaryService()
        }
    }
}
