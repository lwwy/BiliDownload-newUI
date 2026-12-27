package cc.kafuu.bilidownload.feature.viewbinding.view.activity

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import cc.kafuu.bilidownload.BR
import cc.kafuu.bilidownload.R
import cc.kafuu.bilidownload.common.core.viewbinding.CoreActivity
import cc.kafuu.bilidownload.common.model.action.ViewAction
import cc.kafuu.bilidownload.common.room.entity.DownloadResourceEntity
import cc.kafuu.bilidownload.common.room.repository.DownloadRepository
import cc.kafuu.bilidownload.common.utils.FileUtils
import cc.kafuu.bilidownload.common.utils.MimeTypeUtils
import cc.kafuu.bilidownload.databinding.ActivityLocalResourceBinding
import cc.kafuu.bilidownload.feature.compose.activity.MediaPlayerActivity
import cc.kafuu.bilidownload.feature.compose.activity.MusicPlayerActivity
import cc.kafuu.bilidownload.feature.viewbinding.view.dialog.ExportFileNameDialog
import cc.kafuu.bilidownload.feature.viewbinding.viewmodel.activity.LocalResourceVideModel
import java.io.File

/**
 * 展示已登记资源并承载系统文件选择、播放器与外部应用跳转。
 *
 * ViewModel 固定导出来源和清理选择，宿主只负责取得目标 URI；不能因旧路径失效而忽略有效公共 URI。
 */
class LocalResourceActivity : CoreActivity<ActivityLocalResourceBinding, LocalResourceVideModel>(
    vmClass = LocalResourceVideModel::class.java,
    layoutId = R.layout.activity_local_resource,
    viewModelId = BR.viewModel
) {
    companion object {
        private const val KEY_TASK_ENTITY_ID = "task_entity_id"
        private const val KEY_RESOURCE_ID = "resource_id"

        /** 仅传递持久化身份，进入页面后通过观察数据库取得最新路径和 URI。 */
        fun buildIntent(resource: DownloadResourceEntity) =
            buildIntent(taskId = resource.taskId, resourceId = resource.id)

        /** 构造指定任务下资源的页面参数；无效的缺省身份在页面初始化时拒绝。 */
        fun buildIntent(taskId: Long, resourceId: Long) = Intent().apply {
            putExtra(KEY_TASK_ENTITY_ID, taskId)
            putExtra(KEY_RESOURCE_ID, resourceId)
        }
    }

    private lateinit var mExportDirLauncher: ActivityResultLauncher<Uri?>
    private var mPendingExportName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this) {
            mViewModel.finishActivity()
        }
        setImmersionStatusBar()
        // 使用临时授权读取目标目录；文件名由应用内弹窗编辑，避免系统重命名框被键盘遮挡。
        mExportDirLauncher = registerForActivityResult(
            ActivityResultContracts.OpenDocumentTree()
        ) { treeUri ->
            if (treeUri == null) {
                mViewModel.onExportDirectorySelected(treeUri = null, desiredName = "")
                return@registerForActivityResult
            }
            mViewModel.popDialog(
                dialog = ExportFileNameDialog.build(suggestedName = mPendingExportName),
                success = {
                    val name = (it as? ExportFileNameDialog.Result)?.fileName.orEmpty()
                    mViewModel.onExportDirectorySelected(treeUri = treeUri, desiredName = name)
                },
                failed = {
                    mViewModel.onExportDirectorySelected(treeUri = null, desiredName = "")
                }
            )
        }
    }

    override fun initViews() {
        initObserver()
    }

    /** 校验入口身份并观察资源、任务和元数据；三者就绪前保留加载或错误界面。 */
    private fun initObserver(): Boolean {
        val downloadEntityId = intent.getLongExtra(KEY_TASK_ENTITY_ID, -1)
        val resourceId = intent.getLongExtra(KEY_RESOURCE_ID, -1)

        if (resourceId == -1L || downloadEntityId == -1L) {
            mViewModel.finishActivity()
            return false
        }

        // 以数据库记录为来源，公共发布或转换导致地址变化后重新探测，不沿用旧路径快照。
        DownloadRepository.queryResourceLiveDataById(resourceId = resourceId).observe(this) {
            it?.let { mViewModel.updateResourceEntity(resource = it) }
        }

        DownloadRepository.queryDownloadTaskDetailByTaskId(entityId = downloadEntityId)
            .observe(this) {
                it?.let { mViewModel.updateTaskDetails(details = it) }
            }

        // 各数据独立返回，任何一项变化都重新判断页面是否已具备可操作的完整详情。
        mViewModel.taskDetailLiveData.observe(this) { mViewModel.checkLoaded() }
        mViewModel.resourceLiveData.observe(this) { mViewModel.checkLoaded() }
        mViewModel.localMediaDetailLiveData.observe(this) { mViewModel.checkLoaded() }

        return true
    }

    override fun onViewAction(action: ViewAction) = when (action) {
        is LocalResourceVideModel.Companion.OpenResourceAction -> onOpenResource(action = action)
        is LocalResourceVideModel.Companion.RequestExportDirAction -> {
            if (mViewModel.consumeExportDirectoryRequest(action.requestId)) {
                mPendingExportName = action.desiredName
                mExportDirLauncher.launch(null)
            }
            Unit
        }
        is LocalResourceVideModel.Companion.PlayResourceAction -> onPlayResource(action = action)
        is LocalResourceVideModel.Companion.ResourceMovedAction -> {
            Toast.makeText(this, action.message, Toast.LENGTH_LONG).show()
            finish()
        }

        else -> super.onViewAction(action = action)
    }

    private fun onOpenResource(action: LocalResourceVideModel.Companion.OpenResourceAction) {
        val opened = FileUtils.tryOpenFileWithOtherApp(
            context = this,
            title = action.title,
            file = action.file,
            mimetype = action.mimetype,
            contentUri = action.contentUri
        )
        if (!opened) {
            Toast.makeText(this, R.string.no_external_player_message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun onPlayResource(action: LocalResourceVideModel.Companion.PlayResourceAction) {
        val playbackUri = FileUtils.resolveReadUri(
            context = this,
            file = File(action.filePath),
            contentUri = action.contentUri
        )?.toString()
        if (playbackUri == null) {
            Toast.makeText(this, R.string.no_external_player_message, Toast.LENGTH_SHORT).show()
            return
        }
        val intent = if (MimeTypeUtils.isAudioMimeType(mimeType = action.mimetype)) {
            MusicPlayerActivity.buildIntent(
                filePath = action.filePath,
                title = action.title,
                mimeType = action.mimetype,
                contentUri = playbackUri
            ).apply {
                setClass(this@LocalResourceActivity, MusicPlayerActivity::class.java)
            }
        } else {
            MediaPlayerActivity.buildIntent(
                filePath = action.filePath,
                title = action.title,
                mimeType = action.mimetype,
                contentUri = playbackUri
            ).apply {
                setClass(this@LocalResourceActivity, MediaPlayerActivity::class.java)
            }
        }
        startActivity(intent)
    }
}
