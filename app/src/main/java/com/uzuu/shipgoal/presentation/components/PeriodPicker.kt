package com.uzuu.shipgoal.presentation.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.presentation.theme.*
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PeriodPicker(
    period: YearMonth, yearOnly: Boolean, onDismiss: () -> Unit,
    available: List<YearMonth>? = null, onChange: (YearMonth) -> Unit
) {
    val c = ShipColors
    val now = YearMonth.now()
    var year by rememberSaveable { mutableIntStateOf(period.year) }
    var years by rememberSaveable { mutableStateOf(yearOnly) }
    val from = if (years) year - year % 12 else year
    val step = if (years) 12 else 1
    val floor = available?.minOfOrNull { it.year } ?: 1900
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val close = { if (years && !yearOnly) years = false else onDismiss() }
    ModalBottomSheet(
        onDismissRequest = onDismiss, containerColor = c.Surface, contentColor = c.Text,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = 350.dp, shape = shape, dragHandle = null,
        scrimColor = c.Bg.copy(alpha = if (c.IsDark) .75f else .42f)
    ) {
        BackHandler(enabled = years && !yearOnly) { close() }
        Column(Modifier.fillMaxWidth().border(1.dp, c.Thread, shape).filigree(105.dp, .42f, 10.dp)
            .verticalScroll(rememberScrollState()).padding(17.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Label(if (years) "Chọn năm" else "Chọn tháng", 16, FontWeight.Bold)
                FrameButton("Hủy", weight = FontWeight.Normal, onClick = onDismiss)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                PeriodArrow(false, from > floor) { year = from - step }
                if (years) Label("$from – ${from + 11}", 15, FontWeight.Bold)
                else PeriodButton(year.toString()) { years = true }
                PeriodArrow(true, from + step - 1 < now.year) { year = from + step }
            }
            AnimatedContent(years to from, transitionSpec = {
                val forward = if (targetState.second >= initialState.second) 1 else -1
                (slideInHorizontally(tween(200)) { forward * it / 4 } + fadeIn(tween(190)))
                    .togetherWith(slideOutHorizontally(tween(140)) { -forward * it / 4 } + fadeOut(tween(120)))
            }, label = "picker") { (showYears, base) ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(4) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(3) { col ->
                                val index = row * 3 + col
                                val month = if (showYears) YearMonth.of(base + index, 1) else YearMonth.of(base, index + 1)
                                val enabled = month.year >= floor && month <= now && (available == null ||
                                    available.any { if (showYears) it.year == month.year else it == month })
                                val active = if (showYears) period.year == month.year else period == month
                                FrameButton(if (showYears) month.year.toString() else "Tháng ${month.monthValue}",
                                    Modifier.weight(1f).semantics { selected = active },
                                    active = active, enabled = enabled, height = 48.dp,
                                    padding = 3.dp, weight = FontWeight.SemiBold) {
                                    if (showYears && !yearOnly) {
                                        year = month.year
                                        years = false
                                    } else onChange(month)
                                }
                            }
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(c.compact)
                .then(if (c.Detailed) Modifier.background(c.enamel).rim(c, c.compact).flourish()
                    else Modifier.background(c.Primary))
                .press { onChange(now) }, contentAlignment = Alignment.Center) {
                Label(if (yearOnly) "Năm nay" else "Tháng này", 14, FontWeight.Bold,
                    if (c.Detailed) c.Text else c.InkOnPrimary)
            }
        }
    }
}

@Composable
internal fun PeriodArrow(next: Boolean, enabled: Boolean, click: () -> Unit) {
    val c = ShipColors
    val shape = if (c.Detailed) c.compact else RoundedCornerShape(11.dp)
    Box(Modifier.size(42.dp, if (c.Detailed) 46.dp else 42.dp)
        .background(c.SurfaceElevated.copy(alpha = if (enabled) 1f else .42f), shape)
        .then(if (enabled && c.Detailed) Modifier.rim(c, shape) else Modifier.border(1.dp, c.Border, shape))
        .clip(shape).press(enabled, if (next) "Kỳ sau" else "Kỳ trước", click),
        contentAlignment = Alignment.Center) {
        Label(if (next) "›" else "‹", 19, color = c.Text.copy(alpha = if (enabled) 1f else .35f))
    }
}
