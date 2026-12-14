package io.legado.app.ui.config

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.DialogFragment
import io.legado.app.lib.theme.NineSliceDrawer
import io.legado.app.ui.widget.compose.LegadoComposeTheme

/**
 * 9-Slice 切片编辑器对话框。
 */
class NineSliceEditorDialog : DialogFragment() {

    var onResult: ((left: Float, right: Float, top: Float, bottom: Float, mode: String) -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val args = requireArguments()
        val imagePath = args.getString(ARG_PATH)
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    var left by remember { mutableStateOf(args.getFloat(ARG_LEFT, 1f / 3f)) }
                    var right by remember { mutableStateOf(args.getFloat(ARG_RIGHT, 1f / 3f)) }
                    var top by remember { mutableStateOf(args.getFloat(ARG_TOP, 1f / 3f)) }
                    var bottom by remember { mutableStateOf(args.getFloat(ARG_BOTTOM, 1f / 3f)) }
                    var mode by remember { mutableStateOf(args.getString(ARG_MODE) ?: NineSliceDrawer.MODE_ALL) }
                    NineSliceEditor(
                        imagePath = imagePath,
                        left = left,
                        right = right,
                        top = top,
                        bottom = bottom,
                        stretchMode = mode,
                        onLeft = { left = it },
                        onRight = { right = it },
                        onTop = { top = it },
                        onBottom = { bottom = it },
                        onStretchMode = { mode = it },
                        onReset = {
                            left = 1f / 3f; right = 1f / 3f; top = 1f / 3f; bottom = 1f / 3f
                            mode = NineSliceDrawer.MODE_ALL
                        },
                        onConfirm = {
                            onResult?.invoke(left, right, top, bottom, mode)
                            dismissAllowingStateLoss()
                        },
                        onDismiss = { dismissAllowingStateLoss() }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val screenHeight = resources.displayMetrics.heightPixels
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (screenHeight * 0.85f).toInt()
        )
    }

    companion object {
        const val ARG_PATH = "path"
        const val ARG_LEFT = "left"
        const val ARG_RIGHT = "right"
        const val ARG_TOP = "top"
        const val ARG_BOTTOM = "bottom"
        const val ARG_MODE = "mode"

        fun create(
            path: String?,
            left: Float,
            right: Float,
            top: Float,
            bottom: Float,
            mode: String
        ): NineSliceEditorDialog = NineSliceEditorDialog().apply {
            arguments = Bundle().apply {
                putString(ARG_PATH, path)
                putFloat(ARG_LEFT, left)
                putFloat(ARG_RIGHT, right)
                putFloat(ARG_TOP, top)
                putFloat(ARG_BOTTOM, bottom)
                putString(ARG_MODE, mode)
            }
        }
    }
}