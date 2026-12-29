package id.neotica.forumpublisher.ui.composer

import android.graphics.Color as AndroidColor
import android.net.Uri
import android.text.method.LinkMovementMethod
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import id.neotica.forumpublisher.data.local.DraftImageEntity
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.Markwon
import io.noties.markwon.core.MarkwonTheme
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.image.ImagesPlugin
import io.noties.markwon.image.file.FileSchemeHandler
import io.noties.markwon.image.network.NetworkSchemeHandler
import java.io.File

/**
 * Replaces queued local image paths (`/forum/<name>`) with `file://` URIs and resolves remaining
 * site-relative `/forum/...` references against https://neotica.id for the in-app preview.
 */
fun resolvePreviewImagePaths(markdown: String, localImages: List<DraftImageEntity>): String {
    var result = markdown
    localImages.forEach { image ->
        if (image.markdownPath.isNotBlank()) {
            val fileUri = Uri.fromFile(File(image.localPath)).toString()
            result = result.replace(image.markdownPath, fileUri)
        }
    }
    result = result.replace("](/forum/", "](https://neotica.id/forum/")
    result = result.replace("src=\"/forum/", "src=\"https://neotica.id/forum/")
    return result
}

@Composable
fun MarkdownPreview(
    markdown: String,
    localImages: List<DraftImageEntity>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val markwon = remember(context) {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val imagesPlugin = ImagesPlugin.create { plugin ->
            plugin.addSchemeHandler(FileSchemeHandler.create())
            plugin.addSchemeHandler(NetworkSchemeHandler.create())
        }
        Markwon.builder(context)
            .usePlugin(imagesPlugin)
            .usePlugin(TablePlugin.create(context))
            .usePlugin(object : AbstractMarkwonPlugin() {
                override fun configureTheme(builder: MarkwonTheme.Builder) {
                    builder
                        .linkColor(0xFF8C9AE8.toInt())
                        .isLinkUnderlined(true)
                        .blockMargin(dp(12))
                        .blockQuoteWidth(dp(4))
                        .blockQuoteColor(0xFF5D6EE0.toInt())
                        .headingBreakColor(0xFF3A437A.toInt())
                        .headingBreakHeight(dp(1))
                        .codeTextColor(0xFFFFD7A8.toInt())
                        .codeBackgroundColor(0xFF232850.toInt())
                        .codeBlockTextColor(0xFFE6E9FF.toInt())
                        .codeBlockBackgroundColor(0xFF1B2040.toInt())
                        .bulletListItemStrokeWidth(dp(2))
                        .bulletWidth(dp(6))
                        .thematicBreakColor(0xFF3A437A.toInt())
                        .thematicBreakHeight(dp(1))
                }
            })
            .build()
    }
    val rendered = remember(markdown, localImages) { resolvePreviewImagePaths(markdown, localImages) }

    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            TextView(ctx).apply {
                setTextColor(AndroidColor.WHITE)
                textSize = 16f
                setLineSpacing(0f, 1.25f)
                includeFontPadding = false
                linksClickable = true
                movementMethod = LinkMovementMethod.getInstance()
                setBackgroundColor(AndroidColor.TRANSPARENT)
            }
        },
        update = { textView ->
            markwon.setMarkdown(textView, rendered)
        },
    )
}
