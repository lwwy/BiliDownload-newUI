package cc.kafuu.bilidownload.feature.viewbinding.view.dialog

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.ViewGroup
import android.view.WindowManager
import cc.kafuu.bilidownload.R
import cc.kafuu.bilidownload.common.CommonLibs
import cc.kafuu.bilidownload.common.core.viewbinding.dialog.CoreBasicsDialog
import cc.kafuu.bilidownload.databinding.DialogExportFileNameBinding
import java.io.Serializable

/** 导出文件名编辑弹窗；仅编辑主名、扩展名锁定，贴底展示并随软键盘调整避免遮挡。 */
class ExportFileNameDialog :
    CoreBasicsDialog<DialogExportFileNameBinding, ExportFileNameDialog.Result>(
        layoutId = R.layout.dialog_export_file_name
    ) {
    data class Result(val fileName: String) : Serializable

    companion object {
        private const val ARG_SUGGESTED_BASE_NAME = "suggested_base_name"
        private const val ARG_EXTENSION = "extension"

        fun build(suggestedBaseName: String, extension: String) = ExportFileNameDialog().apply {
            arguments = Bundle().apply {
                putString(ARG_SUGGESTED_BASE_NAME, suggestedBaseName)
                putString(ARG_EXTENSION, extension)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let { window ->
            val width = CommonLibs.requireContext().resources.displayMetrics.widthPixels * 0.92f
            window.setLayout(width.toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            window.setGravity(Gravity.BOTTOM)
            window.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            )
        }
    }

    override fun initViews() {
        val suggestedBaseName = arguments?.getString(ARG_SUGGESTED_BASE_NAME).orEmpty()
        val extension = arguments?.getString(ARG_EXTENSION).orEmpty()
        mViewDataBinding.tvExportExtension.apply {
            text = if (extension.isEmpty()) "" else ".$extension"
            visibility = if (extension.isEmpty()) View.GONE else View.VISIBLE
        }
        mViewDataBinding.etExportFileName.setText(suggestedBaseName)
        mViewDataBinding.etExportFileName.setSelection(suggestedBaseName.length)
        mViewDataBinding.etExportFileName.requestFocus()
        mViewDataBinding.tvBtnCancel.setOnClickListener { dismissWithResult() }
        mViewDataBinding.tvBtnConfirm.setOnClickListener {
            val typedBaseName = mViewDataBinding.etExportFileName.text?.toString()?.trim().orEmpty()
            val baseName = typedBaseName.ifBlank { suggestedBaseName }
            val fileName = if (extension.isEmpty()) baseName else "$baseName.$extension"
            dismissWithResult(result = Result(fileName = fileName))
        }
        mViewDataBinding.etExportFileName.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                mViewDataBinding.tvBtnConfirm.performClick()
                true
            } else {
                false
            }
        }
    }
}
