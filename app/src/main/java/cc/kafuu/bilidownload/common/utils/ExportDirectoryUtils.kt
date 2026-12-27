package cc.kafuu.bilidownload.common.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import cc.kafuu.bilidownload.common.model.AppModel

/**
 * 持久化导出目录及其 SAF 读写权限，供单文件导出、批量导出和设置页共用。
 *
 * 仅保存可写且具备持久化权限的目录；权限被系统撤销或目录失效时自动清理配置，
 * 让后续导出回退到目录选择流程，避免静默写失败。
 */
object ExportDirectoryUtils {
    private const val PERSISTABLE_FLAGS =
        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

    /** 保存用户选择的目录并申请持久化访问权限；不可写或无法持久化时返回 false。 */
    fun saveDirectory(context: Context, uri: Uri?): Boolean {
        if (uri == null) return false
        val resolver = context.contentResolver
        runCatching { resolver.takePersistableUriPermission(uri, PERSISTABLE_FLAGS) }
        val hasPermission = resolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission
        }
        if (!hasPermission) return false
        val directory = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
        if (directory?.isDirectory != true || !directory.canWrite()) return false
        AppModel.exportDirectoryUri = uri.toString()
        return true
    }

    /** 读取当前可用的导出目录；权限被撤销或目录失效时清理配置并返回 null。 */
    fun getDirectory(context: Context): Uri? {
        val raw = AppModel.exportDirectoryUri
        if (raw.isBlank()) return null
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return clearDirectory()
        val hasPermission = context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission
        }
        if (!hasPermission) return clearDirectory()
        val directory = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
        if (directory?.isDirectory != true || !directory.canWrite()) return clearDirectory()
        return uri
    }

    /** 获取用于界面展示的目录名称；未设置或失效时返回 null。 */
    fun getDisplayName(context: Context): String? {
        val uri = getDirectory(context) ?: return null
        return runCatching { DocumentFile.fromTreeUri(context, uri)?.name }.getOrNull()
            ?: uri.lastPathSegment
    }

    private fun clearDirectory(): Uri? {
        AppModel.exportDirectoryUri = ""
        return null
    }
}
