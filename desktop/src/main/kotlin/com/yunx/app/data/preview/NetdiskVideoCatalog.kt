package com.yunx.app.data.preview

import com.yunx.app.data.network.model.ShareFile
import java.util.Locale

/**
 * 网盘视频识别、MIME 映射与自然剧集排序工具。
 *
 * 用于在解析网盘分享目录后：
 * 1. 识别当前目录下的可预览视频文件；
 * 2. 将同目录视频按自然剧集顺序（第1集 < 第2集 < 第10集，EP02 < EP10，S01E02 < S01E10）编排成连播列表；
 * 3. 为本地回环流代理提供准确的 Content-Type，帮助 FFplay / JavaFX 准确探测容器格式。
 */
object NetdiskVideoCatalog {

    /** 支持在线预览的常见视频扩展名（FFplay 原生全支持；JavaFX 兜底支持 MP4/M4V/FLV） */
    val VIDEO_EXTENSIONS: Set<String> = setOf(
        "mp4", "mkv", "mov", "avi", "webm", "flv", "ts", "m4v",
        "m3u8", "wmv", "rmvb", "rm", "3gp", "mpg", "mpeg", "vob",
        "f4v", "ogv", "mts", "m2ts", "asf", "divx"
    )

    /** 内置 JavaFX MediaView 原生可播的封装格式（其余格式需要 FFplay 引擎） */
    val JAVAFX_COMPATIBLE_EXTENSIONS: Set<String> = setOf(
        "mp4", "m4v", "flv", "m3u8"
    )

    /** 判断分享条目是否为可预览视频文件（排除文件夹） */
    fun isVideoFile(file: ShareFile): Boolean = !file.isdir && isVideoFileName(file.fname)

    /** 按文件名后缀判断是否为视频 */
    fun isVideoFileName(fileName: String): Boolean {
        val ext = extensionOf(fileName)
        return ext.isNotEmpty() && ext in VIDEO_EXTENSIONS
    }

    /** 判断文件名对应的封装是否可由内置 JavaFX 兜底播放器直接播放 */
    fun isJavaFxCompatible(fileName: String): Boolean {
        val ext = extensionOf(fileName)
        return ext.isNotEmpty() && ext in JAVAFX_COMPATIBLE_EXTENSIONS
    }

    /** 提取小写扩展名（不含点号），无扩展名返回空串 */
    fun extensionOf(fileName: String): String {
        val clean = fileName.substringBefore('?').substringBefore('#').trim()
        val dot = clean.lastIndexOf('.')
        if (dot <= 0 || dot == clean.lastIndex) return ""
        return clean.substring(dot + 1).lowercase(Locale.US)
    }

    /** 去掉扩展名后的展示标题（用于播放器顶栏与选集卡片） */
    fun displayTitle(fileName: String): String {
        val trimmed = fileName.trim()
        val dot = trimmed.lastIndexOf('.')
        return if (dot > 0 && trimmed.substring(dot + 1).lowercase(Locale.US) in VIDEO_EXTENSIONS) {
            trimmed.substring(0, dot)
        } else {
            trimmed
        }
    }

    /** 提取简短集数标签（如 `01`、`E03`、`第12集`），供腾讯视频风格方格选集面板显示 */
    fun shortEpisodeLabel(fileName: String, fallbackIndex: Int): String {
        val base = displayTitle(fileName)
        // 匹配 S01E05 / EP05 / E05 / 第05集 / 第5话 / 第05期
        EPISODE_REGEX.find(base)?.let { m ->
            val num = m.groupValues[1].toIntOrNull()
            if (num != null && num in 0..9999) {
                return if (num < 10) "0$num" else num.toString()
            }
        }
        // 文件名开头数字（如 "03 课程实战" / "3. 导学"）
        LEADING_NUM_REGEX.find(base)?.let { m ->
            val num = m.groupValues[1].toIntOrNull()
            if (num != null && num in 0..9999) {
                return if (num < 10) "0$num" else num.toString()
            }
        }
        val oneBased = fallbackIndex + 1
        return if (oneBased < 10) "0$oneBased" else oneBased.toString()
    }

    /** 按视频扩展名推断标准 Content-Type（上游返回 application/octet-stream 时补全） */
    fun contentTypeFor(fileName: String): String = when (extensionOf(fileName)) {
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "avi" -> "video/x-msvideo"
        "flv", "f4v" -> "video/x-flv"
        "ts", "mts", "m2ts" -> "video/mp2t"
        "m3u8" -> "application/vnd.apple.mpegurl"
        "wmv", "asf" -> "video/x-ms-wmv"
        "rmvb", "rm" -> "application/vnd.rn-realmedia-vbr"
        "3gp" -> "video/3gpp"
        "mpg", "mpeg", "vob" -> "video/mpeg"
        "ogv" -> "video/ogg"
        else -> "application/octet-stream"
    }

    /**
     * 从当前目录文件列表中筛出所有视频，并按自然剧集顺序排序，供连播使用。
     * 排序稳定：同名文件保留原始顺序。
     */
    fun buildPlaylist(files: List<ShareFile>): List<ShareFile> =
        files.filter(::isVideoFile).sortedWith { a, b -> naturalCompare(a.fname, b.fname) }

    /**
     * 自然序比较（支持多位数数值比较 + 常见中文数字如「第一集」<「第十集」）。
     * 保证 `第2集.mp4` 排在 `第10集.mp4` 之前，`EP02.mkv` 排在 `EP10.mkv` 之前。
     */
    fun naturalCompare(a: String, b: String): Int {
        val na = normalizeChineseEpisodeNumbers(a)
        val nb = normalizeChineseEpisodeNumbers(b)
        var ia = 0
        var ib = 0
        while (ia < na.length && ib < nb.length) {
            val ca = na[ia]
            val cb = nb[ib]
            if (ca.isDigit() && cb.isDigit()) {
                var ea = ia
                while (ea < na.length && na[ea].isDigit()) ea++
                var eb = ib
                while (eb < nb.length && nb[eb].isDigit()) eb++
                val cmp = compareUnsignedNumeric(na.substring(ia, ea), nb.substring(ib, eb))
                if (cmp != 0) return cmp
                ia = ea
                ib = eb
            } else {
                val la = ca.lowercaseChar()
                val lb = cb.lowercaseChar()
                if (la != lb) return la.compareTo(lb)
                ia++
                ib++
            }
        }
        val lenCmp = (na.length - ia).compareTo(nb.length - ib)
        return if (lenCmp != 0) lenCmp else a.compareTo(b, ignoreCase = true)
    }

    private fun compareUnsignedNumeric(a: String, b: String): Int {
        val ta = a.trimStart('0')
        val tb = b.trimStart('0')
        if (ta.length != tb.length) return ta.length.compareTo(tb.length)
        val cmp = ta.compareTo(tb)
        // 数值相等时，保留前导零较少者或较短者以保证全序稳定
        return if (cmp != 0) cmp else a.length.compareTo(b.length)
    }

    /** 将「第十二集 / 第三话 / 第一课」中的中文数字归一化为阿拉伯数字，便于自然排序 */
    private fun normalizeChineseEpisodeNumbers(text: String): String =
        CHINESE_EPISODE_REGEX.replace(text) { m ->
            val value = parseChineseNumber(m.groupValues[2])
            if (value != null) "${m.groupValues[1]}$value${m.groupValues[3]}" else m.value
        }

    internal fun parseChineseNumber(raw: String): Int? {
        if (raw.isEmpty()) return null
        val digits = mapOf(
            '零' to 0, '〇' to 0, '一' to 1, '二' to 2, '两' to 2, '三' to 3,
            '四' to 4, '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9
        )
        val units = mapOf('十' to 10, '百' to 100, '千' to 1000)
        // 纯按位写法（如「一二三」）
        if (raw.all { it in digits }) {
            var acc = 0
            for (ch in raw) acc = acc * 10 + digits.getValue(ch)
            return acc
        }
        var total = 0
        var section = 0
        var hasToken = false
        for (ch in raw) {
            val d = digits[ch]
            val u = units[ch]
            when {
                d != null -> {
                    section = d
                    hasToken = true
                }
                u != null -> {
                    total += (if (section == 0 && !hasToken) 1 else section) * u
                    section = 0
                    hasToken = true
                }
                else -> return null
            }
        }
        return total + section
    }

    private val EPISODE_REGEX = Regex(
        """(?i)(?:S\d{1,2}\s*E|EP|E|第)\s*0*(\d{1,4})\s*(?:集|话|話|期|课|課|讲|講|回|章|节|節|部)?"""
    )

    private val LEADING_NUM_REGEX = Regex("""^\s*0*(\d{1,4})(?:\s*[.\-_、\s]|$)""")

    private val CHINESE_EPISODE_REGEX = Regex(
        """(第)([零〇一二两三四五六七八九十百千]+)(集|话|話|期|课|課|讲|講|回|章|节|節|部)"""
    )
}
