package com.uzuu.shipgoal.presentation.entry

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uzuu.shipgoal.domain.model.DEFAULT_WALLETS
import com.uzuu.shipgoal.domain.model.MoneyEntry
import com.uzuu.shipgoal.domain.model.Wallet
import com.uzuu.shipgoal.presentation.app.AppOverlay
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.*
import java.util.UUID

private val reveal = CubicBezierEasing(.2f, .82f, .22f, 1f)

/** Sits above the whole scaffold. Keeping the host alive through exit preserves the list beneath it. */
@Composable
internal fun EntryHost(
    entry: AppOverlay.Entry?, onSave: (MoneyEntry) -> Unit,
    onDelete: (MoneyEntry) -> Unit, onDismiss: () -> Unit
) {
    AnimatedContent(
        targetState = entry, contentKey = { it != null }, label = "transaction-screen",
        transitionSpec = {
            if (targetState != null) {
                (slideInVertically(tween(330, easing = reveal)) { it } + fadeIn(tween(130)))
                    .togetherWith(ExitTransition.None)
            } else {
                EnterTransition.None.togetherWith(
                    slideOutVertically(tween(230, easing = FastOutLinearInEasing)) { it } + fadeOut(tween(170)))
            }.using(null)
        }
    ) { overlay ->
        if (overlay == null) Spacer(Modifier.fillMaxSize())
        else EntryRoute(overlay, onSave, onDelete, onDismiss)
    }
}

@Composable
private fun EntryRoute(
    entry: AppOverlay.Entry, onSave: (MoneyEntry) -> Unit, onDelete: (MoneyEntry) -> Unit,
    onDismiss: () -> Unit, vm: EntryViewModel = hiltViewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val token = rememberSaveable(entry.initial?.id, entry.income) { UUID.randomUUID().toString() }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(token) {
        focus.clearFocus()
        keyboard?.hide()
        vm.onEvent(EntryUiEvent.Open(token, entry.initial, entry.income, entry.defaultWallet))
    }
    fun dispatch(event: EntryUiEvent) {
        if (entry.saving || vm.uiState.value.session != token) return
        val result = vm.onEvent(event) ?: return
        focus.clearFocus()
        keyboard?.hide()
        when (result) {
            is EntryResult.Save -> onSave(result.entry)
            is EntryResult.Delete -> onDelete(result.entry)
            EntryResult.Cancel -> onDismiss()
        }
    }
    BackHandler { dispatch(EntryUiEvent.RequestClose) }
    if (state.session == token) EntryScreen(
        state.copy(error = if (entry.saving) "Đang lưu…" else state.error ?: entry.saveError),
        entry.entries, entry.wallets, ::dispatch
    )
    else Box(Modifier.fillMaxSize().background(ShipColors.Surface))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EntryScreen(
    state: EntryUiState,
    entries: List<MoneyEntry>,
    wallets: List<Wallet> = DEFAULT_WALLETS,
    event: (EntryUiEvent) -> Unit
) {
    val c = ShipColors
    val selected = state.category.isNotEmpty()
    val accent by animateColorAsState(if (state.incoming) c.Income else c.Expense, tween(220), label = "entry-ink")
    val categories = remember(entries, state.incoming, state.category) {
        val standard = if (state.incoming) incomeCategories else spendingCategories
        (standard + entries.filter { it.income == state.incoming }.map { it.category } + state.category)
            .filter { it.isNotBlank() }.distinct()
    }
    val title = if (state.original == null) "Thêm giao dịch" else "Sửa giao dịch"
    val focus = LocalFocusManager.current
    val keyboardOpen = WindowInsets.isImeVisible
    BoxWithConstraints(
        Modifier.fillMaxSize().background(c.Surface)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .semantics { paneTitle = title; isTraversalGroup = true }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .navigationBarsPadding().imePadding().padding(horizontal = 14.dp)
    ) {
        val split = maxWidth >= 620.dp && maxWidth > maxHeight
        val compact = maxHeight < 690.dp
        val editorHeight = (maxHeight - 166.dp).coerceAtLeast(96.dp)
        val keyHeight = (maxHeight * .06f).coerceIn(if (compact) 40.dp else 44.dp, 54.dp)
        val header: @Composable () -> Unit = {
            EntryHeader(title, state, accent, event)
        }
        val catalog: @Composable (Modifier) -> Unit = { modifier ->
            AnimatedContent(
                targetState = state.incoming, modifier = modifier, label = "category-page",
                transitionSpec = {
                    val side = if (targetState) 1 else -1
                    (fadeIn(tween(220)) + slideInHorizontally(tween(260, easing = reveal)) { side * it / 3 })
                        .togetherWith(fadeOut(tween(120)) + slideOutHorizontally(tween(160)) { -side * it / 4 })
                }
            ) { income ->
                // Outgoing and incoming grids retain independent scroll positions.
                val rows =
                    if (income == state.incoming) categories else if (income) incomeCategories else spendingCategories
                CategoryGrid(rows, state.category, accent, compact || selected, event)
            }
        }
        val editor: @Composable (Modifier) -> Unit = { modifier ->
            EntryEditor(state, wallets, accent, keyHeight, keyboardOpen, modifier, event)
        }
        if (split) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(Modifier.weight(1f)) {
                    header()
                    catalog(Modifier.weight(1f))
                }
                if (selected) editor(Modifier.weight(1f).align(Alignment.Bottom).verticalScroll(rememberScrollState()))
            }
        } else {
            Column(Modifier.fillMaxSize().widthIn(max = 680.dp).align(Alignment.TopCenter)) {
                header()
                catalog(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(10.dp)))
                AnimatedVisibility(
                    visible = selected,
                    enter = expandVertically(tween(280, easing = reveal), expandFrom = Alignment.Bottom) +
                            fadeIn(tween(200, delayMillis = 45)),
                    exit = shrinkVertically(tween(180), shrinkTowards = Alignment.Bottom) + fadeOut(tween(100))
                ) {
                    editor(
                        Modifier.fillMaxWidth().heightIn(max = editorHeight)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }
        }
    }
    BackHandler(enabled = keyboardOpen && state.dialog == null) { focus.clearFocus() }
    EntryDialogs(state, event)
}

@Composable
private fun EntryHeader(title: String, state: EntryUiState, ink: Color, event: (EntryUiEvent) -> Unit) {
    val c = ShipColors
    val focus = LocalFocusManager.current
    Box(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).filigree(100.dp, .36f, 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.align(Alignment.CenterStart).size(49.dp, 46.dp).clip(c.compact)
            .press { event(EntryUiEvent.RequestClose) }, contentAlignment = Alignment.Center
        ) {
            Label("Hủy", 14, FontWeight.Medium, c.Text)
        }
        Label(title, 16, FontWeight.Bold, c.Text)
        if (state.original != null) {
            Box(
                Modifier.align(Alignment.CenterEnd).size(46.dp).clip(c.compact)
                    .press(description = "Xóa giao dịch") { event(EntryUiEvent.ShowDialog(EntryDialog.DELETE)) },
                contentAlignment = Alignment.Center
            ) { Symbol(Glyph.Trash, 20.dp, c.Danger) }
        }
    }
    val outer = RoundedCornerShape(13.dp)
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(outer).background(c.SurfaceElevated)
            .border(1.dp, if (c.Detailed) c.Faint else c.Border, outer).padding(4.dp)
    ) {
        val half = maxWidth / 2
        val x by animateDpAsState(if (state.incoming) half else 0.dp, tween(245, easing = reveal), label = "type")
        Box(
            Modifier.offset { IntOffset(x.roundToPx(), 0) }.width(half).height(36.dp)
                .background(ink, RoundedCornerShape(10.dp))
        )
        Row(Modifier.fillMaxWidth()) {
            listOf(false, true).forEach { type ->
                val active = type == state.incoming
                Box(
                    Modifier.weight(1f).heightIn(min = 36.dp)
                    .selectable(active, role = Role.Tab) {
                        focus.clearFocus()
                        event(EntryUiEvent.SelectType(type))
                    }, contentAlignment = Alignment.Center
                ) {
                    Label(
                        if (type) "Thu nhập" else "Chi tiêu", 14, FontWeight.SemiBold,
                        if (active) c.InkOnPrimary else c.Text
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}
