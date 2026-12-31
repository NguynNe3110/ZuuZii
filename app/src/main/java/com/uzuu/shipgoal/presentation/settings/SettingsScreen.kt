package com.uzuu.shipgoal.presentation.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uzuu.shipgoal.domain.model.formatVnd
import com.uzuu.shipgoal.presentation.components.AppLogo
import com.uzuu.shipgoal.presentation.components.LogoMark
import com.uzuu.shipgoal.presentation.components.Glyph
import com.uzuu.shipgoal.presentation.components.Symbol
import com.uzuu.shipgoal.presentation.components.Label
import com.uzuu.shipgoal.presentation.components.FrameButton
import com.uzuu.shipgoal.presentation.components.press
import com.uzuu.shipgoal.presentation.components.rim
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.TextStyle
import com.uzuu.shipgoal.presentation.theme.*
import kotlinx.coroutines.launch
import com.uzuu.shipgoal.domain.model.GoalSettings
import com.uzuu.shipgoal.domain.model.GoalMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    earned: Long,
    target: Long,
    goals: GoalSettings,
    quickWallet: String?,
    onPreview: () -> Unit,
    onBackup: () -> Unit,
    onGoals: () -> Unit,
    onWallets: () -> Unit,
    onSuggestions: () -> Unit,
    onToast: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsContent(
        state, viewModel::onEvent, earned, target, goals, quickWallet,
        onPreview, onBackup, onGoals, onWallets, onSuggestions, onToast, modifier
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun SettingsContent(
    state: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
    earned: Long,
    target: Long,
    goals: GoalSettings,
    quickWallet: String?,
    onPreview: () -> Unit,
    onBackup: () -> Unit,
    onGoals: () -> Unit,
    onWallets: () -> Unit,
    onSuggestions: () -> Unit,
    onToast: () -> Unit,
    modifier: Modifier = Modifier
) {
    val look = state.look
    val c = ShipColors
    val scope = rememberCoroutineScope()
    val logos = remember { BringIntoViewRequester() }
    val preview: @Composable () -> Unit = {
        AppearancePreview(look, earned, target, onPreview, onToast) {
            scope.launch { logos.bringIntoView() }
        }
    }
    val options: @Composable () -> Unit = {
        val mode = when {
            !goals.enabled -> "Đang tắt"
            goals.mode == GoalMode.FIXED -> formatVnd(goals.fixedAmount) + " / ngày"
            else -> "Theo kế hoạch"
        }
        Column(Modifier.fillMaxWidth().clip(c.compact).background(c.Surface).border(1.dp, c.Border, c.compact)) {
            FeatureRow("Mục tiêu thu nhập ngày", mode + " · " + (quickWallet ?: "Chưa chọn ví nhận nhanh"), onGoals)
            HorizontalDivider(color = c.Border)
            FeatureRow("Gợi ý ngân hàng", "Mô phỏng · Không đọc thông báo thật", onSuggestions)
            HorizontalDivider(color = c.Border)
            FeatureRow("Quản lý ví", "Tạo ví, đổi biểu tượng, màu và đối soát số dư", onWallets)
        }
        Spacer(Modifier.height(16.dp))
        PaletteOptions(state, onEvent)
        Box(Modifier.bringIntoViewRequester(logos)) { LogoOptions(look, onEvent) }
        TextButton(onClick = { onEvent(SettingsUiEvent.ResetAppearance) }, modifier = Modifier.fillMaxWidth()) {
            Text("Khôi phục giao diện mặc định")
        }

        SectionTitle("Dữ liệu")
        OutlinedButton(
            onClick = onBackup, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.ImportExport, null)
            Spacer(Modifier.width(8.dp))
            Text("Sao lưu và khôi phục")
        }
        Text(
            "Xuất dữ liệu ra tệp JSON hoặc nhập lại từ bản sao lưu. Cài đặt giao diện được giữ riêng.",
            color = c.TextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)
        )
    }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val scroll = rememberScrollState()
        if (maxWidth >= 720.dp) {
            Row(
                Modifier.widthIn(max = 1040.dp).fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                Column(
                    Modifier.weight(.43f).verticalScroll(rememberScrollState()).padding(vertical = 18.dp)
                ) { preview() }
                Column(Modifier.weight(.57f).verticalScroll(scroll).padding(vertical = 20.dp)) { options() }
            }
        } else {
            Column(Modifier.widthIn(max = 544.dp).fillMaxWidth().verticalScroll(scroll).padding(14.dp)) {
                preview()
                Spacer(Modifier.height(16.dp))
                options()
            }
        }
    }
}

@Composable
private fun FeatureRow(title: String, subtitle: String, open: () -> Unit) {
    val c = ShipColors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Label(title, 14, FontWeight.SemiBold, c.Text, lines = 2)
            Label(subtitle, 12, color = c.TextMuted, lines = 3)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = c.TextMuted)
    }
}

@Composable
private fun AppearancePreview(
    look: Appearance, earned: Long, target: Long,
    onPreview: () -> Unit, onToast: () -> Unit, pickLogo: () -> Unit
) {
    val c = ShipColors
    val palette = ShipPalettes.getValue(c.ThemeKey)
    val ratio = if (target > 0) earned.toFloat() / target else if (earned > 0) 1f else 0f
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.Surface)
            .then(
                if (c.Detailed) Modifier.shipLandscape(cover = true)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                c.Surface,
                                c.Surface.copy(alpha = .86f),
                                c.Surface.copy(alpha = .32f)
                            )
                        )
                    )
                else Modifier.background(Brush.horizontalGradient(listOf(c.Surface, c.PrimarySoft)))
            )
            .border(1.dp, c.Thread, shape).padding(13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label("ShipGoal", 16, FontWeight.Bold, c.Text)
                Label(palette.label, 12, color = c.TextMuted)
            }
            Row(
                Modifier.heightIn(min = 40.dp).clip(CircleShape).background(c.Surface)
                    .border(1.dp, c.Thread, CircleShape).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                if (palette.premium) Symbol(Glyph.Crown, 16.dp, c.Primary)
                Label(if (palette.premium) "Premium" else "Basic", 12, FontWeight.Bold, c.Primary)
            }
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 99.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Label("Đã kiếm hôm nay", 12, FontWeight.SemiBold, c.TextMuted)
                BasicText(
                    formatVnd(earned), maxLines = 1, autoSize = TextAutoSize.StepBased(15.sp, 28.sp, .5.sp),
                    style = TextStyle(
                        fontFamily = ShipFont, color = c.Income, fontWeight = FontWeight.Bold,
                        letterSpacing = (-.84).sp, lineHeight = 38.sp
                    )
                )
                Label("Mục tiêu · " + formatVnd(target), 12, color = c.TextMuted, lines = 2)
            }
            Box(
                Modifier.size(98.dp).clip(CircleShape).background(c.Surface.copy(alpha = .86f))
                    .press(description = "Chọn logo", action = pickLogo), contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                    val line = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(c.Text.copy(alpha = .12f), 135f, 270f, false, style = line)
                    if (ratio > 0f) drawArc(c.Primary, 135f, 270f * ratio.coerceAtMost(1f), false, style = line)
                }
                val photo = look.logo == "photo" && look.photo.isNotBlank()
                val outline = if (c.Detailed) CircleShape else RoundedCornerShape(12.dp)
                Box(
                    Modifier.offset(y = (-4).dp).size(46.dp)
                        .then(
                            if (photo) Modifier.clip(RoundedCornerShape(12.dp)) else Modifier.shipBezel(1.28f)
                                .background(c.PrimarySoft, outline).border(1.dp, c.Thread, outline)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AppLogo(look, Modifier.size(if (photo) 46.dp else 28.dp))
                }
                Label(
                    "${(ratio * 100).roundToInt()}%", 12, FontWeight.Bold, c.Primary,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val corners = RoundedCornerShape(14.dp)
            val decorated = if (c.Detailed) Modifier.flourish().rim(c, c.compact)
                .clip(c.compact).background(c.enamel) else Modifier.clip(corners).background(c.Primary)
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).then(decorated).press(action = onPreview)
                    .padding(horizontal = 15.dp, vertical = 4.dp), contentAlignment = Alignment.Center
            ) {
                Label(
                    "Thử trên toàn app", 14, FontWeight.Bold, if (c.Detailed) c.Text else c.InkOnPrimary,
                    align = TextAlign.Center, lines = 2
                )
            }
            Box(
                Modifier.size(46.dp, 48.dp).clip(corners).background(c.SurfaceElevated)
                    .border(1.dp, c.Thread, corners).press(description = "Thử thông báo", action = onToast),
                contentAlignment = Alignment.Center
            ) { Symbol(Glyph.Bell, 21.dp, c.Primary) }
        }
        Label(
            "Giao dịch lúc thử sẽ không được lưu.", 11, color = c.TextMuted, align = TextAlign.Center,
            lines = 2, modifier = Modifier.fillMaxWidth().padding(top = 9.dp)
        )
    }
}

@Composable
internal fun SectionTitle(title: String, premium: Boolean = false, trailing: String = "") {
    val c = ShipColors
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Label(title, 16, FontWeight.Bold, c.Text, modifier = Modifier.weight(1f, fill = false), lines = 2)
            if (premium) Symbol(Glyph.Crown, 18.dp, c.Amber, Modifier.padding(start = 6.dp))
        }
        if (trailing.isNotEmpty()) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = c.Primary)
        }
    }
}

private val modes = listOf(
    Triple("system", "Theo thiết bị", Glyph.Device),
    Triple("light", "Sáng", Glyph.Sun),
    Triple("dark", "Tối", Glyph.Moon)
)
private val inks = linkedMapOf(
    "auto" to "Theo giao diện", "blue" to "Xanh dương", "jade" to "Xanh ngọc",
    "lagoon" to "Xanh lam ngọc", "iris" to "Tím diên vĩ"
)

@Composable
private fun PaletteGrid(look: Appearance, hasPremium: Boolean, onEvent: (SettingsUiEvent) -> Unit) {
    val c = ShipColors
    val shape = RoundedCornerShape(14.dp)
    val large = LocalDensity.current.fontScale > 1.2f
    Row(
        Modifier.fillMaxWidth().clip(shape).background(c.Surface).border(1.dp, c.Border, shape)
            .padding(5.dp).selectableGroup()
    ) {
        modes.forEach { (key, title, icon) ->
            val selected = key == look.mode
            val ink = if (selected) c.Primary else c.TextMuted
            Row(
                Modifier.weight(if (key == "system") 1.38f else 1f).heightIn(min = 44.dp)
                .then(if (selected) Modifier.border(1.dp, c.Thread, RoundedCornerShape(10.dp)) else Modifier)
                .clip(RoundedCornerShape(10.dp)).background(if (selected) c.PrimarySoft else Color.Transparent)
                .selectable(selected, role = Role.RadioButton) { onEvent(SettingsUiEvent.SelectMode(key)) }
                .padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center) {
                if (!large) Symbol(icon, 16.dp, ink, Modifier.padding(end = 5.dp))
                Label(title, 12, FontWeight.SemiBold, ink, align = TextAlign.Center, lines = 2)
            }
        }
    }
    for (premium in listOf(false, true)) {
        if (premium && !hasPremium) continue
        SectionTitle(if (premium) "Bộ sưu tập Premium" else "Màu Basic", premium)
        val columns = if (large) 2 else if (premium) 3 else 4
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShipPalettes.entries.filter { it.value.premium == premium }.chunked(columns).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    group.forEach { (key, palette) ->
                        val active = key == look.theme
                        Column(Modifier.weight(1f).selectable(active, role = Role.RadioButton) {
                            onEvent(SettingsUiEvent.SelectTheme(key))
                        }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Swatch(key, palette, active)
                            Label(
                                palette.label, 11, FontWeight.SemiBold, if (active) c.Text else c.TextMuted,
                                Modifier.padding(top = 4.dp), 2, TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
    if (ShipPalettes.getValue(c.ThemeKey).premium) {
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Checkbox) {
            onEvent(SettingsUiEvent.SetSimpleArt(!look.simpleArt))
        }, verticalAlignment = Alignment.CenterVertically) {
            Text("Giảm họa tiết", color = c.Text, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Checkbox(checked = look.simpleArt, onCheckedChange = null)
        }
    }
}

@Composable
private fun PaletteOptions(state: SettingsUiState, onEvent: (SettingsUiEvent) -> Unit) {
    val c = ShipColors
    val look = state.look
    val shape = RoundedCornerShape(14.dp)
    PaletteGrid(look, state.premium, onEvent)
    HorizontalDivider(color = c.Border)
    val accent = look.accent.removePrefix("#").toIntOrNull(16)?.let { Color(it or 0xff000000.toInt()) }
        ?: ShipPalettes.getValue(c.ThemeKey).accent
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Màu nhấn", color = c.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        TextButton(onClick = { onEvent(SettingsUiEvent.SelectAccent("")) }, enabled = look.accent.isNotEmpty()) {
            Text("Theo bộ màu", style = MaterialTheme.typography.labelMedium)
        }
        Box(
            Modifier.size(48.dp)
            .clickable(role = Role.Button) { onEvent(SettingsUiEvent.OpenDialog(SettingsDialog.ACCENT)) }
            .semantics { contentDescription = "Chọn màu nhấn" }.padding(6.dp)
            .background(accent, shape).border(1.dp, c.BorderStrong, shape)
        )
    }
    HorizontalDivider(color = c.Border)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(role = Role.Button) { onEvent(SettingsUiEvent.OpenDialog(SettingsDialog.INCOME)) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Màu thu nhập", color = c.Text, fontWeight = FontWeight.SemiBold)
            Text(inks[look.income] ?: "Theo giao diện", color = c.TextMuted, style = MaterialTheme.typography.bodySmall)
        }
        Text("+48.000đ", color = c.Income, fontWeight = FontWeight.Bold)
        Icon(Icons.Rounded.ChevronRight, null, tint = c.TextMuted)
    }
    HorizontalDivider(color = c.Border)
    val cancel = { onEvent(SettingsUiEvent.CloseDialog) }
    when (state.dialog) {
        SettingsDialog.ACCENT -> AccentDialog(accent, onCancel = cancel) {
            onEvent(SettingsUiEvent.SelectAccent(it))
        }

        SettingsDialog.INCOME -> IncomeSheet(look, onCancel = cancel) {
            onEvent(SettingsUiEvent.SelectIncome(it))
        }

        null -> Unit
    }
}

@Composable
private fun Swatch(key: String, palette: ShipPalette, active: Boolean) {
    val c = ShipColors
    val corner = RoundedCornerShape(if (palette.premium) 15.dp else 11.dp)
    val bg = if (c.IsDark) palette.darkSurface else Color.White.mix(palette.wash, .6f)
    val ink = if (c.IsDark) palette.accent else palette.lightInk
    val edge = ornamentPalettes[key]?.gilt ?: c.Border
    val thumbHeight = with(LocalDensity.current) {
        androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height.toDp() * .077f
    }.coerceIn(56.dp, 80.dp)
    Box(
        Modifier.fillMaxWidth().height(if (palette.premium) thumbHeight else 44.dp)
            .then(if (active) Modifier.border(2.dp, c.Primary, corner) else Modifier)
            .border(1.dp, if (active) c.Primary else edge, corner).clip(corner).background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (palette.premium) {
            Box(
                Modifier.matchParentSize().shipLandscape(theme = key)
                    .filigree(fraction = .88f, theme = key, bottom = true, y = (-2).dp)
            )
        } else {
            val samples = if (c.IsDark) listOf(ink, c.SurfaceElevated.mix(ink, .5f), c.SurfaceElevated.mix(ink, .19f))
            else listOf(ink, palette.wash.mix(ink, .42f), palette.wash.mix(ink, .14f))
            Row(Modifier.fillMaxWidth(.65f), horizontalArrangement = Arrangement.spacedBy((-2).dp)) {
                samples.forEach { tone ->
                    Box(Modifier.weight(1f).rotate(-12f).height(24.dp).background(tone, RoundedCornerShape(6.dp)))
                }
            }
        }
        if (active) {
            val dot = if (palette.premium) Color(0xff20192f) else ink
            val check = if (palette.premium || !c.IsDark) Color.White else c.Bg
            Box(
                Modifier.align(Alignment.TopEnd).padding(3.dp).size(19.dp).background(dot, CircleShape)
                    .border(1.dp, if (palette.premium || !c.IsDark) Color.White else c.Bg, CircleShape),
                contentAlignment = Alignment.Center
            ) { Symbol(Glyph.Check, 14.dp, check, stroke = 2.3f) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PreviewPaletteSheet(onDismiss: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = ShipColors
    ModalBottomSheet(
        onDismissRequest = onDismiss, containerColor = c.Surface, contentColor = c.Text,
        sheetMaxWidth = 520.dp, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = null
    ) {
        Column(
            Modifier.fillMaxWidth().filigree(110.dp, .38f, 8.dp).verticalScroll(rememberScrollState()).padding(17.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Label("Đổi giao diện thử", 16, FontWeight.Bold, c.Text, Modifier.weight(1f), lines = 2)
                FrameButton("Xong", onClick = onDismiss)
            }
            PaletteGrid(state.look, state.premium) { event ->
                viewModel.onEvent(event)
                if (event is SettingsUiEvent.SelectTheme) onDismiss()
            }
            Label(
                "Dữ liệu nhập trong lúc thử sẽ không được lưu.", 12, color = c.TextMuted,
                modifier = Modifier.padding(top = 12.dp), lines = 2
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IncomeSheet(look: Appearance, onCancel: () -> Unit, onSelect: (String) -> Unit) {
    val c = ShipColors
    ModalBottomSheet(
        onDismissRequest = onCancel, containerColor = c.Surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp).padding(bottom = 18.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Màu thu nhập",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.Text,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onCancel) { Text("Hủy") }
            }
            Text(
                "Chọn “Theo giao diện” để tự phối màu. Màu bạn chọn riêng sẽ được giữ khi đổi giao diện.",
                style = MaterialTheme.typography.bodySmall,
                color = c.TextMuted,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            inks.forEach { (id, title) ->
                val chosen = look.income == id
                val tone = resolveColors(look.copy(income = id), c.IsDark).Income
                val shape = RoundedCornerShape(14.dp)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(shape)
                    .border(1.dp, if (chosen) c.Primary else c.Border, shape)
                    .background(if (chosen) c.PrimarySoft else c.Surface)
                    .selectable(chosen, role = Role.RadioButton) { onSelect(id) }
                    .padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (chosen) Icon(Icons.Rounded.Check, null, tint = c.Primary, modifier = Modifier.size(19.dp))
                    else Spacer(Modifier.width(19.dp))
                    Text(
                        title, modifier = Modifier.weight(1f).padding(horizontal = 8.dp), color = c.Text,
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold
                    )
                    Text("+48.000đ", color = tone, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AccentDialog(accent: Color, onCancel: () -> Unit, onSelect: (String) -> Unit) {
    val c = ShipColors
    var rgb by rememberSaveable { mutableIntStateOf(accent.toArgb()) }
    val hex = "#%06X".format(rgb and 0xffffff)
    AlertDialog(
        onDismissRequest = onCancel, containerColor = c.Surface, title = { Text("Màu nhấn") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(48.dp).background(Color(rgb), RoundedCornerShape(12.dp)))
                    Text(hex, modifier = Modifier.padding(start = 12.dp), color = c.Text)
                }
                listOf("Đỏ", "Lục", "Lam").forEachIndexed { index, label ->
                    val shift = 16 - index * 8
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = c.Text, modifier = Modifier.width(48.dp))
                        Slider(
                            value = ((rgb shr shift) and 255).toFloat(), valueRange = 0f..255f,
                            modifier = Modifier.weight(1f).semantics { contentDescription = label },
                            onValueChange = { value ->
                                rgb = (rgb and (255 shl shift).inv()) or (value.roundToInt() shl shift)
                            })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSelect(hex) }) { Text("Chọn màu") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Hủy") } })
}
