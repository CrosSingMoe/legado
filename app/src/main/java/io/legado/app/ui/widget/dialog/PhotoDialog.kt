package io.legado.app.ui.widget.dialog

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.bitmap.DownsampleStrategy
import com.bumptech.glide.request.RequestOptions
import io.legado.app.R
import io.legado.app.help.ai.AiImageGalleryManager
import io.legado.app.help.book.BookHelp
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.model.BookCover
import io.legado.app.model.ImageProvider
import io.legado.app.model.ReadBook
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.image.PhotoView

/**
 * 显示图片（Compose 版）。
 *
 * 取代 dialog_photo_view.xml：图片查看器 PhotoView 通过 AndroidView 承载。
 */
class PhotoDialog private constructor() : ComposeDialogFragment() {

    constructor(src: String, sourceOrigin: String? = null, isBook: Boolean = false) : this() {
        arguments = Bundle().apply {
            putString("src", src)
            putString("sourceOrigin", sourceOrigin)
            putBoolean("isBook", isBook)
        }
    }

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val args = arguments ?: Bundle()
        val src = args.getString("src").orEmpty()
        val sourceOrigin = args.getString("sourceOrigin")
        val isBook = args.getBoolean("isBook")
        val backgroundArgb = requireContext().backgroundColor
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(backgroundArgb))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            PhotoView(ctx).apply {
                                scaleType = ImageView.ScaleType.CENTER_INSIDE
                                loadPhoto(this, src, sourceOrigin, isBook)
                            }
                        }
                    )
                }
            }
        }
    }

    @SuppressLint("CheckResult")
    private fun loadPhoto(
        view: PhotoView,
        src: String,
        sourceOrigin: String?,
        isBook: Boolean
    ) {
        ImageProvider.get(src)?.let {
            view.setImageBitmap(it)
            return
        }
        val file = AiImageGalleryManager.resolveImageFile(src)
            ?: if (isBook) ReadBook.book?.let { book -> BookHelp.getImage(book, src) } else null
        if (file?.exists() == true) {
            ImageLoader.load(requireContext(), file)
                .error(R.drawable.image_loading_error)
                .dontTransform()
                .downsample(DownsampleStrategy.NONE)
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .into(view)
        } else {
            ImageLoader.load(requireContext(), src).apply {
                sourceOrigin?.let { origin ->
                    apply(RequestOptions().set(OkHttpModelLoader.sourceOriginOption, origin))
                }
            }.error(if (isBook) BookCover.defaultDrawable else R.drawable.image_loading_error)
                .dontTransform()
                .downsample(DownsampleStrategy.NONE)
                .into(view)
        }
    }
}
