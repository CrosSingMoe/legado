package io.legado.app.ui.image

import io.legado.app.help.http.dns.DnsScope
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.ImageView
import android.widget.FrameLayout
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.help.http.addHeaders
import io.legado.app.help.http.newCallResponse
import io.legado.app.help.http.imageHttpClient as okHttpClient
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.utils.ImageProcessUtils
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.setLightStatusBar
import io.legado.app.utils.setNavigationBarColorAuto
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.ImageCropOverlayView
import io.legado.app.ui.widget.image.PhotoView

class ImageCropActivity : BaseActivity<ComposeRootBinding>(
    transparent = true,
    imageBg = false
) {

    companion object {
        const val EXTRA_URI = "uri"
        const val EXTRA_ASPECT_WIDTH = "aspectWidth"
        const val EXTRA_ASPECT_HEIGHT = "aspectHeight"
        const val EXTRA_DIR_NAME = "dirName"
        const val EXTRA_PREFIX = "prefix"
        const val EXTRA_TARGET_WIDTH = "targetWidth"
        const val EXTRA_OUTPUT_PATH = "outputPath"
        const val EXTRA_VIEWPORT_ONLY = "viewportOnly"
        const val EXTRA_RESULT_PATH = "resultPath"
        const val EXTRA_RESULT_CROP_LEFT = "resultCropLeft"
        const val EXTRA_RESULT_CROP_TOP = "resultCropTop"
        const val EXTRA_RESULT_CROP_RIGHT = "resultCropRight"
        const val EXTRA_RESULT_CROP_BOTTOM = "resultCropBottom"
    }

    override val binding by lazy { ComposeRootBinding(this) }
    private val photoView by lazy { PhotoView(this) }
    private val cropOverlay by lazy { ImageCropOverlayView(this) }
    private var confirmEnabled by mutableStateOf(true)

    private var sourceBitmap: Bitmap? = null
    private var aspectWidth = 1
    private var aspectHeight = 1
    private var dirName = "images"
    private var prefix = "crop"
    private var targetWidth = 1600
    private var outputPath: String? = null
    private var viewportOnly = false

    override fun setupSystemBar() {
        super.setupSystemBar()
        setLightStatusBar(false)
        setNavigationBarColorAuto(Color.BLACK)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        aspectWidth = intent.getIntExtra(EXTRA_ASPECT_WIDTH, 1).coerceAtLeast(1)
        aspectHeight = intent.getIntExtra(EXTRA_ASPECT_HEIGHT, 1).coerceAtLeast(1)
        dirName = intent.getStringExtra(EXTRA_DIR_NAME).orEmpty().ifBlank { "images" }
        prefix = intent.getStringExtra(EXTRA_PREFIX).orEmpty().ifBlank { "crop" }
        targetWidth = intent.getIntExtra(EXTRA_TARGET_WIDTH, 1600).coerceAtLeast(128)
        outputPath = intent.getStringExtra(EXTRA_OUTPUT_PATH)
        viewportOnly = intent.getBooleanExtra(EXTRA_VIEWPORT_ONLY, false)
        cropOverlay.setAspect(aspectWidth, aspectHeight)
        photoView.setScaleType(ImageView.ScaleType.CENTER_INSIDE)
        photoView.setMaxScale(6f)
        photoView.minScale = 0.05f
        initComposeContent()

        photoView.addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
            if (r > l && b > t && sourceBitmap != null) {
                photoView.post { fillPhotoViewport() }
            }
        }
        loadImage()
    }

    override fun onDestroy() {
        sourceBitmap?.recycle()
        sourceBitmap = null
        super.onDestroy()
    }

    private fun initComposeContent() {
        binding.setContent {
            ImageCropScreen(
                photoView = photoView,
                cropOverlay = cropOverlay,
                confirmEnabled = confirmEnabled,
                onCancel = { finish() },
                onConfirm = { saveCrop() }
            )
        }
    }

    @androidx.compose.runtime.Composable
    private fun ImageCropScreen(
        photoView: android.widget.ImageView,
        cropOverlay: io.legado.app.ui.widget.ImageCropOverlayView,
        confirmEnabled: Boolean,
        onCancel: () -> Unit,
        onConfirm: () -> Unit
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color(0xFF111111))
        ) {
            val density = LocalDensity.current
            val horizontalPadding = with(density) { 24.dp.toPx() }
            val topPadding = with(density) { 36.dp.toPx() }
            val bottomPadding = with(density) { 88.dp.toPx() }
            val availableWidth = (constraints.maxWidth - horizontalPadding * 2f).coerceAtLeast(1f)
            val availableHeight = (constraints.maxHeight - topPadding - bottomPadding).coerceAtLeast(1f)
            val targetRatio = aspectWidth.toFloat() / aspectHeight
            var cropWidthPx = availableWidth
            var cropHeightPx = cropWidthPx / targetRatio
            if (cropHeightPx > availableHeight) {
                cropHeightPx = availableHeight
                cropWidthPx = cropHeightPx * targetRatio
            }
            if (aspectWidth == aspectHeight) {
                val maxSize = min(availableWidth, availableHeight)
                cropWidthPx = maxSize
                cropHeightPx = maxSize
            }
            val leftPx = (constraints.maxWidth - cropWidthPx) / 2f
            val topPx = topPadding + (availableHeight - cropHeightPx) / 2f
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier
                    .offset(
                        x = with(density) { leftPx.toDp() },
                        y = with(density) { topPx.toDp() }
                    )
                    .size(
                        width = with(density) { cropWidthPx.toDp() },
                        height = with(density) { cropHeightPx.toDp() }
                    )
            ) {
                androidx.compose.ui.viewinterop.AndroidView(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    factory = { photoView }
                )
            }
            androidx.compose.ui.viewinterop.AndroidView(
                modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                factory = { cropOverlay }
            )
            androidx.compose.foundation.layout.Row(
                modifier = androidx.compose.ui.Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.IconButton(onClick = onCancel) {
                    androidx.compose.material3.Icon(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.ic_baseline_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = androidx.compose.ui.graphics.Color.White
                    )
                }
                androidx.compose.material3.Text(
                    text = stringResource(R.string.image_crop_hint),
                    modifier = androidx.compose.ui.Modifier.weight(1f),
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 14.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                androidx.compose.material3.IconButton(onClick = onConfirm, enabled = confirmEnabled) {
                    androidx.compose.material3.Icon(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(R.string.confirm),
                        tint = androidx.compose.ui.graphics.Color.White
                    )
                }
            }
        }
    }

    private fun loadImage() {
        val uri = intent.getStringExtra(EXTRA_URI)?.let { Uri.parse(it) }
        if (uri == null) {
            toastOnUi(getString(R.string.image_crop_failed, getString(R.string.error_image_url_empty)))
            finish()
            return
        }
        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                kotlin.runCatching {
                    decodeBitmapFromStableFile(uri)
                }.onFailure {
                    it.printOnDebug()
                }.getOrNull()
            }
            if (bitmap == null) {
                toastOnUi(getString(R.string.image_crop_failed, getString(R.string.error_decode_bitmap)))
                finish()
                return@launch
            }
            sourceBitmap = bitmap
            photoView.setImageBitmap(bitmap)
            photoView.post {
                fillPhotoViewport()
            }
        }
    }

    private suspend fun decodeBitmapFromStableFile(uri: Uri): Bitmap? {
        val tempDir = File(cacheDir, "image_crop_source").apply { mkdirs() }
        val tempFile = File.createTempFile("source_", ".img", tempDir)
        try {
            copyImageSourceToFile(uri, tempFile)
            if (!tempFile.exists() || tempFile.length() <= 0L) return null
            val metrics = resources.displayMetrics
            val expectHeight = (targetWidth * aspectHeight.toFloat() / aspectWidth)
                .roundToInt()
                .coerceAtLeast(128)
            val decodeWidth = maxOf(metrics.widthPixels, targetWidth).coerceAtLeast(128)
            val decodeHeight = maxOf(metrics.heightPixels, expectHeight).coerceAtLeast(128)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                decodeBitmapWithImageDecoder(tempFile, decodeWidth, decodeHeight, uri)?.let {
                    return it
                }
            }
            val options = decodeBounds(tempFile)
            if (options.outWidth <= 0 || options.outHeight <= 0) return null
            val sampleSize = ImageProcessUtils.calculateSampleSize(
                options.outWidth,
                options.outHeight,
                decodeWidth,
                decodeHeight
            )
            return decodeBitmapWithBitmapFactory(tempFile, sampleSize)
        } finally {
            tempFile.delete()
        }
    }

    private suspend fun copyImageSourceToFile(uri: Uri, target: File) {
        if (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) {
            val analyzeUrl = AnalyzeUrl(uri.toString(), dnsScope = DnsScope.IMAGE)
            okHttpClient.newCallResponse(0) {
                addHeaders(analyzeUrl.headerMap)
                url(analyzeUrl.urlNoQuery)
            }.use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}")
                }
                response.body.byteStream().use { input ->
                    target.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
            return
        }
        contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: error("Open input stream failed")
    }

    private fun decodeBounds(file: File): BitmapFactory.Options {
        return BitmapFactory.Options().apply {
            inJustDecodeBounds = true
            file.inputStream().use {
                BitmapFactory.decodeStream(it, null, this)
            }
        }
    }

    private fun decodeBitmapWithImageDecoder(
        file: File,
        targetDecodeWidth: Int,
        targetDecodeHeight: Int,
        sourceUri: Uri
    ): Bitmap? {
        return kotlin.runCatching {
            val source = ImageDecoder.createSource(file)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val sampleSize = ImageProcessUtils.calculateSampleSize(
                    info.size.width,
                    info.size.height,
                    targetDecodeWidth,
                    targetDecodeHeight
                )
                val width = (info.size.width / sampleSize).coerceAtLeast(1)
                val height = (info.size.height / sampleSize).coerceAtLeast(1)
                decoder.setTargetSize(width, height)
            }.copy(Bitmap.Config.ARGB_8888, false)
        }.onFailure {
            AppLog.putDebug(
                "ImageDecoder failed for crop source: uri=$sourceUri, size=${file.length()}",
                it
            )
        }.getOrNull()
    }

    private fun decodeBitmapWithBitmapFactory(file: File, sampleSize: Int): Bitmap? {
        return file.inputStream().use {
            BitmapFactory.decodeStream(
                it,
                null,
                BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            )
        }
    }

    private fun fillPhotoViewport() {
        val width = photoView.width
        val height = photoView.height
        if (width <= 0 || height <= 0) return
        photoView.fillRect(RectF(0f, 0f, width.toFloat(), height.toFloat()))
    }

    private fun saveCrop() {
        val bitmap = sourceBitmap ?: return
        val cropRect = RectF(0f, 0f, photoView.width.toFloat(), photoView.height.toFloat())
        val matrix = photoView.getDisplayMatrixCopy()
        confirmEnabled = false
        if (viewportOnly) {
            val viewport = calculateNormalizedCropRect(bitmap, cropRect, matrix)
            if (viewport == null || outputPath.isNullOrBlank()) {
                confirmEnabled = true
                toastOnUi(getString(R.string.image_crop_failed, getString(R.string.unknown)))
                return
            }
            setResult(
                Activity.RESULT_OK,
                Intent()
                    .putExtra(EXTRA_RESULT_PATH, outputPath)
                    .putExtra(EXTRA_RESULT_CROP_LEFT, viewport.left)
                    .putExtra(EXTRA_RESULT_CROP_TOP, viewport.top)
                    .putExtra(EXTRA_RESULT_CROP_RIGHT, viewport.right)
                    .putExtra(EXTRA_RESULT_CROP_BOTTOM, viewport.bottom)
            )
            finish()
            return
        }
        lifecycleScope.launch {
            val resultPath = withContext(Dispatchers.IO) {
                kotlin.runCatching {
                    val cropped = cropVisibleBitmap(bitmap, cropRect, matrix) ?: return@runCatching null
                    try {
                        ImageProcessUtils.saveBitmapToFile(
                            context = this@ImageCropActivity,
                            bitmap = cropped,
                            aspectWidth = aspectWidth,
                            aspectHeight = aspectHeight,
                            dirName = dirName,
                            prefix = prefix,
                            targetWidth = targetWidth,
                            outputPath = outputPath
                        )
                    } finally {
                        cropped.recycle()
                    }
                }.onFailure {
                    it.printOnDebug()
                }.getOrNull()
            }
            if (resultPath.isNullOrBlank()) {
                confirmEnabled = true
                toastOnUi(getString(R.string.image_crop_failed, getString(R.string.unknown)))
                return@launch
            }
            setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_RESULT_PATH, resultPath))
            finish()
        }
    }

    private fun cropVisibleBitmap(source: Bitmap, cropRect: RectF, matrix: Matrix): Bitmap? {
        if (cropRect.isEmpty) return null
        val cropWidth = cropRect.width().roundToInt().coerceAtLeast(1)
        val cropHeight = cropRect.height().roundToInt().coerceAtLeast(1)
        val output = Bitmap.createBitmap(cropWidth, cropHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.TRANSPARENT)
        val drawMatrix = Matrix(matrix).apply {
            postTranslate(-cropRect.left, -cropRect.top)
        }
        val drawable = BitmapDrawable(resources, source)
        drawable.setBounds(0, 0, source.width, source.height)
        canvas.concat(drawMatrix)
        drawable.draw(canvas)
        return output
    }

    private fun calculateNormalizedCropRect(source: Bitmap, cropRect: RectF, matrix: Matrix): RectF? {
        if (cropRect.isEmpty || source.width <= 0 || source.height <= 0) return null
        val inverse = Matrix()
        if (!matrix.invert(inverse)) return null
        val sourceRect = RectF(cropRect)
        inverse.mapRect(sourceRect)
        sourceRect.intersect(0f, 0f, source.width.toFloat(), source.height.toFloat())
        if (sourceRect.isEmpty) return null
        return RectF(
            (sourceRect.left / source.width).coerceIn(0f, 1f),
            (sourceRect.top / source.height).coerceIn(0f, 1f),
            (sourceRect.right / source.width).coerceIn(0f, 1f),
            (sourceRect.bottom / source.height).coerceIn(0f, 1f)
        ).takeIf { it.right > it.left && it.bottom > it.top }
    }
}
