package com.uzuu.shipgoal.presentation.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.uzuu.shipgoal.presentation.backup.BackupDialog
import com.uzuu.shipgoal.domain.model.formatShortK
import com.uzuu.shipgoal.domain.model.MoneyEntry
import com.uzuu.shipgoal.presentation.components.FlyingChipOverlay
import com.uzuu.shipgoal.presentation.components.rememberFlyingChipController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.uzuu.shipgoal.core.navigation.Destination
import com.uzuu.shipgoal.core.navigation.ShipBottomNav
import com.uzuu.shipgoal.core.navigation.ShipHeader
import com.uzuu.shipgoal.core.navigation.ShipRail
import com.uzuu.shipgoal.core.navigation.TransactionMenuState
import com.uzuu.shipgoal.core.navigation.TransactionMenu
import com.uzuu.shipgoal.presentation.expenses.*
import com.uzuu.shipgoal.presentation.cockpit.*
import com.uzuu.shipgoal.presentation.ledger.*
import com.uzuu.shipgoal.presentation.overview.OverviewScreen
import com.uzuu.shipgoal.presentation.entry.EntryHost
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.uzuu.shipgoal.presentation.settings.*
import com.uzuu.shipgoal.presentation.theme.*

@Composable
fun ShipGoalApp(viewModel: ShipGoalViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val cockpit: CockpitViewModel = hiltViewModel()
    val expenses: ExpensesViewModel = hiltViewModel()
    val ledger: LedgerViewModel = hiltViewModel()
    val ledgerState by ledger.uiState.collectAsStateWithLifecycle()
    val cockpitState by cockpit.uiState.collectAsStateWithLifecycle()
    fun openTool(dialog: LedgerToolDialog) = ledger.onEvent(LedgerUiEvent.OpenTool(dialog))
    val event = viewModel::onEvent
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    val page = Destination.entries.firstOrNull { it.name == current?.destination?.route } ?: Destination.Today
    val settings = page == Destination.Settings
    val look = uiState.draft ?: uiState.appearance
    var source by rememberSaveable { mutableStateOf(Destination.Today) }
    val flyingChipController = rememberFlyingChipController()
    var earnedTargetOffset by remember { mutableStateOf(Offset.Zero) }
    var impactTrigger by remember { mutableIntStateOf(0) }

    fun go(to: Destination) {
        if (to == page || uiState.isLoading) return
        nav.navigate(to.name) {
            launchSingleTop = true
            if (to != Destination.Settings) {
                popUpTo(Destination.Today.name) { saveState = true }
                restoreState = true
            }
        }
    }

    fun openSettings() {
        if (uiState.previewing) event(ShipGoalUiEvent.EndPreview) else source = page
        go(Destination.Settings)
    }

    fun back() {
        if (settings) {
            event(ShipGoalUiEvent.Discard)
            nav.popBackStack()
        } else if (uiState.previewing) openSettings()
    }

    fun edit(row: MoneyEntry) = event(ShipGoalUiEvent.EditEntry(row))
    val addEntry: (Boolean) -> Unit = { event(ShipGoalUiEvent.NewEntry(it)) }
    val dismissOverlay = { event(ShipGoalUiEvent.DismissOverlay) }

    ShipGoalTheme(look) {
        val colors = ShipColors
        val entry = uiState.overlay as? AppOverlay.Entry
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .background(colors.Bg)
                .drawBehind {
                    val origin = if (colors.Detailed) Offset(size.width * .96f, size.height * .08f)
                    else Offset(size.width * .5f, 0f)
                    drawRect(
                        Brush.radialGradient(
                            listOf(colors.PrimarySoft, Color.Transparent),
                            center = origin, radius = size.height * .55f
                        )
                    )
                }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        ) {
            val wide = maxWidth >= 840.dp && maxHeight >= 480.dp
            val menu = remember(page, wide) { TransactionMenuState() }
            Row(
                Modifier.fillMaxSize()
                    .then(if (entry == null && !menu.open) Modifier else Modifier.clearAndSetSemantics { })
            ) {
                if (wide && !settings) ShipRail(page, ::go, addEntry, menu)
                Scaffold(
                    modifier = Modifier.weight(1f),
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    containerColor = Color.Transparent,
                    contentColor = colors.Text,
                    topBar = {
                        ShipHeader(
                            page,
                            look,
                            uiState,
                            ::openSettings,
                            ::back,
                            onApply = {
                                event(ShipGoalUiEvent.Apply)
                                if (settings) nav.popBackStack() else go(source)
                            },
                            onPickPreview = { event(ShipGoalUiEvent.OpenPreviewPalette) },
                            onClear = { event(ShipGoalUiEvent.ClearOrders) },
                            onReset = { event(ShipGoalUiEvent.ResetSample) })
                    },
                    bottomBar = {
                        if (!wide && !settings) ShipBottomNav(page, ::go, addEntry, menu)
                        else Spacer(Modifier.navigationBarsPadding())
                    }
                ) { innerPadding ->
                    Box(Modifier.fillMaxSize().consumeWindowInsets(innerPadding).imePadding()) {
                        val body = Modifier.fillMaxSize().padding(innerPadding)
                        NavHost(
                            navController = nav, startDestination = Destination.Today.name,
                            enterTransition = { fadeIn(tween(180)) },
                            exitTransition = { fadeOut(tween(120)) }
                        ) {
                            composable(Destination.Today.name) {
                                CockpitRoute(
                                    cockpit, wide, innerPadding, impactTrigger,
                                    onTarget = { earnedTargetOffset = it },
                                    animate = { amount, origin ->
                                        flyingChipController.launch(
                                            origin,
                                            earnedTargetOffset,
                                            "+" + formatShortK(amount)
                                        )
                                    },
                                    openPlan = {
                                        expenses.onEvent(ExpensesUiEvent.Filter(it))
                                        go(Destination.Plan)
                                    }
                                )
                            }
                            composable(Destination.Plan.name) {
                                ExpensesRoute(expenses, wide, innerPadding)
                            }
                            composable(Destination.Ledger.name) { LedgerScreen(::edit, body, ledger) }
                            composable(Destination.Overview.name) {
                                OverviewScreen(::edit, body, onLedger = { month, wallet ->
                                    ledger.onEvent(LedgerUiEvent.SelectWallet(wallet))
                                    ledger.onEvent(LedgerUiEvent.SelectPeriod(month))
                                    go(Destination.Ledger)
                                })
                            }
                            composable(Destination.Settings.name) {
                                SettingsScreen(
                                    uiState.metrics.earned, uiState.metrics.dailyTarget,
                                    goals = uiState.data.goalSettings,
                                    quickWallet = uiState.data.wallets.find { it.id == uiState.data.goalSettings.driverWalletId }?.name,
                                    onPreview = {
                                        event(ShipGoalUiEvent.StartPreview)
                                        nav.popBackStack()
                                        if (nav.currentDestination?.route != source.name) {
                                            nav.navigate(source.name) {
                                                popUpTo(Destination.Today.name) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    onGoals = { cockpit.onEvent(CockpitUiEvent.ToggleGoalModeDialog) },
                                    onWallets = { openTool(LedgerToolDialog.Wallets) },
                                    onSuggestions = { openTool(LedgerToolDialog.Suggestions) },
                                    onBackup = { event(ShipGoalUiEvent.OpenBackup) },
                                    onToast = { event(ShipGoalUiEvent.PreviewToast) }, modifier = body
                                )
                            }
                        }
                        BackHandler(enabled = entry == null && (settings || uiState.previewing)) { back() }
                        if (!menu.open && entry == null) {
                            ToastHost(
                                uiState.toast, Modifier.align(Alignment.BottomCenter)
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = innerPadding.calculateBottomPadding() + if (wide || settings) 14.dp else 24.dp)
                            ) { event(ShipGoalUiEvent.Undo) }
                        }
                    }
                }
            }
            FlyingChipOverlay(controller = flyingChipController, onImpact = { impactTrigger++ })
            TransactionMenu(menu, wide, addEntry) { openTool(LedgerToolDialog.Transfer) }
            LedgerToolDialogs(ledgerState, ledger::onEvent)
            GoalModeDialog(cockpitState) { cockpit.onEvent(it) }
            EntryHost(
                entry,
                onSave = { event(ShipGoalUiEvent.SaveEntry(it)) },
                onDelete = { event(ShipGoalUiEvent.DeleteEntry(it)) },
                onDismiss = dismissOverlay
            )
        }
        when (uiState.overlay) {
            AppOverlay.Backup -> BackupDialog(onDismiss = dismissOverlay)
            AppOverlay.PreviewPalette -> PreviewPaletteSheet(onDismiss = dismissOverlay)
            else -> Unit
        }
    }
}
