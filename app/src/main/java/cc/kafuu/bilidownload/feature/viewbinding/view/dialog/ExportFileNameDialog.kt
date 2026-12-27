package cc.kafuu.bilidownload.feature.viewbinding.view.dialog

import android.os.Bundle
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.ViewGroup
import android.view.WindowManager
import cc.kafuu.bilidownload.R
import cc.kafuu.bilidownload.common.CommonLibs
import cc.kafuu.bilidownload.common.core.viewbinding.dialog.CoreBasicsDialog
import cc.kafuu.bilidownload.databinding.DialogExportFileNameBinding
import java.io.Serializable

/** 导出文件名编辑弹窗；贴底展示并随软键盘调整，避免输入行被遮挡。 */
class ExportFileNameDialog :
    CoreBasicsDialog<DialogExportFileNameBinding, ExportFileNameDialog.Result>(
        layoutId = R.layout.dialog_export_file_name
    ) {
    data class Result(val fileName: String) : Serializable

    companion object {
        private const val ARG_SUGGESTED_NAME = "suggested_name"

        fun build(suggestedName: String) = ExportFileNameDialog().apply {
            arguments = Bundle().apply { putString(ARG_SUGGESTED_NAME, suggestedName) }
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
        val suggestedName = arguments?.getString(ARG_SUGGESTED_NAME).orEmpty()
        mViewDataBinding.etExportFileName.setText(suggestedName)
        mViewDataBinding.etExportFileName.setSelection(suggestedName.length)
        mViewDataBinding.etExportFileName.requestFocus()
        mViewDataBinding.tvBtnCancel.setOnClickListener { dismissWithResult() }
        mViewDataBinding.tvBtnConfirm.setOnClickListener {
            val typedName = mViewDataBinding.etExportFileName.text?.toString()?.trim().orEmpty()
            dismissWithResult(result = Result(fileName = typedName.ifBlank { suggestedName }))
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
