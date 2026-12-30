package com.uzuu.shipgoal.presentation.settings

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.domain.model.Appearance
import com.uzuu.shipgoal.presentation.components.AppLogo
import com.uzuu.shipgoal.presentation.components.LogoMark
import com.uzuu.shipgoal.presentation.components.logoMarks
import com.uzuu.shipgoal.presentation.theme.ShipColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.roundToInt

@Composable
internal fun LogoOptions(look: Appearance, onEvent: (SettingsUiEvent) -> Unit) {
    val c = ShipColors
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            error = false
            try {
                bitmap = withContext(Dispatchers.IO) { readLogo(resolver, uri) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                error = true
            } finally {
                busy = false
            }
        }
    }
    val pick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    Column {
        SectionTitle("Logo trong ứng dụng", premium = true, trailing = logoMarks[look.logo]?.name ?: "Ảnh riêng")
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            logoMarks.entries.chunked(5).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.forEach { (id, mark) ->
                        LogoCell(look.logo == id, { onEvent(SettingsUiEvent.SelectLogo(id)) },
                            Modifier.weight(1f).semantics { contentDescription = mark.name }) {
                            LogoMark(id, if (look.logo == id) c.Primary else c.TextMuted, Modifier.size(30.dp))
                        }
                    }
                    if (group.size < 5) {
                        LogoCell(look.logo == "photo", {
                            if (look.photo.isNotEmpty()) onEvent(SettingsUiEvent.SelectLogo("photo"))
                            else if (!busy) pick()
                        }, Modifier.weight(2f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                when {
                                    busy -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    look.photo.isNotEmpty() -> AppLogo(look.copy(logo = "photo"), Modifier.size(28.dp))
                                    else -> Icon(Icons.Rounded.AddPhotoAlternate, null, tint = c.TextMuted)
                                }
                                Text("Ảnh riêng", color = c.Text, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (error) "Không đọc được ảnh. Hãy chọn ảnh PNG, JPG hoặc WebP tối đa 5 MB."
                else "PNG, JPG hoặc WebP, tối đa 5 MB.", modifier = Modifier.weight(1f),
                color = if (error) c.Danger else c.TextMuted, style = MaterialTheme.typography.bodySmall)
            if (look.photo.isNotEmpty()) TextButton(onClick = pick, enabled = !busy) { Text("Đổi ảnh") }
        }
    }
    bitmap?.let { image ->
        PhotoDialog(image, busy, { bitmap = null }) { crop, zoom ->
            scope.launch {
                busy = true
                try {
                    val photo = withContext(Dispatchers.Default) { encodeLogo(image, crop, zoom) }
                    onEvent(SettingsUiEvent.ConfirmPhoto(photo, crop))
                    bitmap = null
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    bitmap = null
                    error = true
                } finally {
                    busy = false
                }
            }
        }
    }
}

@Composable
private fun LogoCell(selected: Boolean, onClick: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val c = ShipColors
    val shape = RoundedCornerShape(13.dp)
    Box(modifier.heightIn(min = 52.dp).clip(shape)
        .background(if (selected) c.PrimarySoft else c.Surface)
        .border(if (selected) 2.dp else 1.dp, if (selected) c.Primary else c.Border, shape)
        .selectable(selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun PhotoDialog(
    image: Bitmap, busy: Boolean, cancel: () -> Unit, confirm: (Boolean, Float) -> Unit
) {
    val c = ShipColors
    var crop by rememberSaveable { mutableStateOf(false) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    AlertDialog(
        onDismissRequest = { if (!busy) cancel() },
        title = { Text("Căn logo") }, containerColor = c.Surface,
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(154.dp).clip(RoundedCornerShape(14.dp)).background(c.SurfaceHover)) {
                    Image(image.asImageBitmap(), "Xem trước logo",
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            scaleX = if (crop) zoom else 1f
                            scaleY = scaleX
                        }, contentScale = if (crop) ContentScale.Crop else ContentScale.Fit)
                }
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(false, true).forEach { fill ->
                        Text(if (fill) "Lấp đầy" else "Trọn ảnh", color = if (crop == fill) c.Primary else c.TextMuted,
                            textAlign = TextAlign.Center, modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .background(if (crop == fill) c.PrimarySoft else c.Surface)
                                .selectable(crop == fill, role = Role.RadioButton) { crop = fill }
                                .padding(vertical = 14.dp))
                    }
                }
                if (crop) {
                    Text("Cắt từ giữa ảnh để lấp đầy khung.", style = MaterialTheme.typography.bodySmall)
                    Slider(zoom, { zoom = it }, valueRange = 1f..3f,
                        modifier = Modifier.semantics { contentDescription = "Thu phóng" })
                } else {
                    Text("Giữ đúng tỷ lệ và hiển thị đủ bốn cạnh.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = { confirm(crop, zoom) }, enabled = !busy) { Text("Chọn ảnh này") } },
        dismissButton = { TextButton(onClick = cancel, enabled = !busy) { Text("Hủy") } }
    )
}

// Bound both the input size and decoded dimensions. ImageDecoder applies EXIF orientation.
internal fun readLogo(resolver: ContentResolver, uri: Uri): Bitmap {
    val data = requireNotNull(resolver.openInputStream(uri)).use { stream ->
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            require(out.size() + count <= 5 * 1024 * 1024)
            out.write(buffer, 0, count)
        }
        out.toByteArray()
    }
    return ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(data))) { decoder, info, _ ->
        require(info.mimeType in setOf("image/jpeg", "image/png", "image/webp"))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val scale = minOf(1f, 512f / maxOf(info.size.width, info.size.height))
        decoder.setTargetSize((info.size.width * scale).roundToInt().coerceAtLeast(1),
            (info.size.height * scale).roundToInt().coerceAtLeast(1))
    }
}

internal fun encodeLogo(bitmap: Bitmap, crop: Boolean, zoom: Float): String {
    val side = (minOf(bitmap.width, bitmap.height) / zoom).roundToInt().coerceAtLeast(1)
    val result = if (!crop) bitmap else Bitmap.createBitmap(
        bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side
    )
    val out = ByteArrayOutputStream()
    check(result.compress(Bitmap.CompressFormat.PNG, 100, out))
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}
