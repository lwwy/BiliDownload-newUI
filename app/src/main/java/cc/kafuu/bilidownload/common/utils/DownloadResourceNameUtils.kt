package cc.kafuu.bilidownload.common.utils

import cc.kafuu.bilidownload.R
import cc.kafuu.bilidownload.common.CommonLibs

/**
 * 将历史版本写入数据库的英文资源占位名映射为当前语言。
 *
 * 仅命中固定的占位名，外部文件名模式下登记的真实文件名保持原样返回。
 */
object DownloadResourceNameUtils {
    private val LEGACY_PLACEHOLDER_NAMES = mapOf(
        "AUDIO" to R.string.resource_name_audio,
        "VIDEO" to R.string.resource_name_video,
        "Merge Resource" to R.string.resource_name_mixed,
    )

    fun localize(name: String): String {
        val resId = LEGACY_PLACEHOLDER_NAMES[name] ?: return name
        return CommonLibs.getString(id = resId)
    }
}
