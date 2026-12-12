package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GreedySlot
import com.example.data.ZikuCatalog
import com.example.data.formatGameChip
import com.example.data.formatIndianCoins
import com.example.ui.CrashPhase
import com.example.ui.GreedyGameState
import com.example.ui.GreedyPhase
import com.example.ui.LuckyFruitGameState
import com.example.ui.RocketCrashState
import com.example.ui.RoomGameMode
import com.example.ui.theme.ZikuCardSurface
import com.example.ui.theme.ZikuCyan
import com.example.ui.theme.ZikuEmerald
import com.example.ui.theme.ZikuGold
import com.example.ui.theme.ZikuMagenta
import com.example.ui.theme.ZikuMidnight
import com.example.ui.theme.ZikuObsidian
import com.example.ui.theme.ZikuRuby
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.ln

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomGamesBottomSheet(
    userCoins: Long,
    selectedGameModeFlow: StateFlow<RoomGameMode>,
    luckyFruitStateFlow: StateFlow<LuckyFruitGameState>,
    greedyStateFlow: StateFlow<GreedyGameState>,
    crashStateFlow: StateFlow<RocketCrashState>,
    onSelectGameMode: (RoomGameMode) -> Unit,
    onDismiss: () -> Unit,
    onOpenWallet: () -> Unit,
    onSelectLuckyFruitChip: (amount: Long, isAllIn: Boolean) -> Unit,
    onPlaceLuckyFruitBet: (GreedySlot) -> Unit,
    onDoubleLuckyFruitBets: () -> Unit,
    onClearLuckyFruitBets: () -> Unit,
    onSelectGreedyChip: (amount: Long, isAllIn: Boolean) -> Unit,
    onPlaceGreedyBet: (GreedySlot) -> Unit,
    onPlaceGreedyFruitBasket: () -> Unit,
    onDoubleGreedyBets: () -> Unit,
    onClearGreedyBets: () -> Unit,
    onSelectCrashChip: (amount: Long, isAllIn: Boolean) -> Unit,
    onSelectCrashAutoCashout: (Double?) -> Unit,
    onPlaceCrashBet: () -> Unit,
    onDoubleCrashBet: () -> Unit,
    onClearCrashBet: () -> Unit,
    onCashOutCrash: () -> Unit
) {
    val selectedMode by selectedGameModeFlow.collectAsStateWithLifecycle()
    val luckyFruitState by luckyFruitStateFlow.collectAsStateWithLifecycle()
    val greedyState by greedyStateFlow.collectAsStateWithLifecycle()
    val crashState by crashStateFlow.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val luckyPending = if (luckyFruitState.phase == GreedyPhase.BETTING || luckyFruitState.phase == GreedyPhase.SPINNING) {
        luckyFruitState.bets.values.sum()
    } else 0L

    val greedyPending = if (greedyState.phase == GreedyPhase.BETTING || greedyState.phase == GreedyPhase.SPINNING) {
        greedyState.bets.values.sum()
    } else 0L

    val crashPending = if (crashState.phase == CrashPhase.BETTING || (crashState.phase == CrashPhase.FLYING && crashState.cashedOutMultiplier == null)) {
        crashState.betCoins
    } else 0L

    val availableCoins = remember(
        userCoins,
        luckyFruitState.displayCoinsOverride,
        greedyState.displayCoinsOverride,
        crashState.displayCoinsOverride,
        luckyPending,
        greedyPending,
        crashPending,
        selectedMode
    ) {
        when (selectedMode) {
            RoomGameMode.LUCKY_FRUIT ->
                (luckyFruitState.effectiveAvailableCoins(userCoins) - greedyPending - crashPending).coerceAtLeast(0L)
            RoomGameMode.GREEDY ->
                (greedyState.effectiveAvailableCoins(userCoins) - luckyPending - crashPending).coerceAtLeast(0L)
            RoomGameMode.ROCKET_CRASH ->
                (crashState.effectiveAvailableCoins(userCoins) - luckyPending - greedyPending).coerceAtLeast(0L)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZikuMidnight,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 3-Game Switcher: Lucky Fruit (30s) | Greedy Wheel (30s) | Rocket Crash (10s)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ZikuCardSurface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val luckySelected = selectedMode == RoomGameMode.LUCKY_FRUIT
                GameModeTab(
                    selected = luckySelected,
                    selectedBg = ZikuEmerald,
                    selectedText = ZikuObsidian,
                    icon = Icons.Default.LocalFlorist,
                    iconTint = if (luckySelected) ZikuObsidian else ZikuEmerald,
                    label = "Fruit ${
                        when (luckyFruitState.phase) {
                            GreedyPhase.BETTING -> "${luckyFruitState.remainingSeconds}s"
                            GreedyPhase.SPINNING -> "SPIN"
                            GreedyPhase.RESULT -> "WIN"
                        }
                    }",
                    tag = "game_tab_lucky_fruit",
                    onClick = { onSelectGameMode(RoomGameMode.LUCKY_FRUIT) },
                    modifier = Modifier.weight(1f)
                )

                val greedySelected = selectedMode == RoomGameMode.GREEDY
                GameModeTab(
                    selected = greedySelected,
                    selectedBg = ZikuGold,
                    selectedText = ZikuObsidian,
                    icon = Icons.Default.Casino,
                    iconTint = if (greedySelected) ZikuObsidian else ZikuGold,
                    label = "Wheel ${
                        when (greedyState.phase) {
                            GreedyPhase.BETTING -> "${greedyState.remainingSeconds}s"
                            GreedyPhase.SPINNING -> "SPIN"
                            GreedyPhase.RESULT -> "WIN"
                        }
                    }",
                    tag = "game_tab_greedy",
                    onClick = { onSelectGameMode(RoomGameMode.GREEDY) },
                    modifier = Modifier.weight(1f)
                )

                val crashSelected = selectedMode == RoomGameMode.ROCKET_CRASH
                GameModeTab(
                    selected = crashSelected,
                    selectedBg = ZikuMagenta,
                    selectedText = Color.White,
                    icon = Icons.Default.RocketLaunch,
                    iconTint = if (crashSelected) Color.White else ZikuMagenta,
                    label = "Crash ${
                        when (crashState.phase) {
                            CrashPhase.BETTING -> "${crashState.remainingSeconds}s"
                            CrashPhase.FLYING -> String.format(Locale.US, "%.1fx", crashState.currentMultiplier)
                            CrashPhase.CRASHED -> "BOOM"
                        }
                    }",
                    tag = "game_tab_crash",
                    onClick = { onSelectGameMode(RoomGameMode.ROCKET_CRASH) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (selectedMode) {
                RoomGameMode.LUCKY_FRUIT -> LuckyFruitGameContent(
                    availableCoins = availableCoins,
                    luckyState = luckyFruitState,
                    onSelectChip = onSelectLuckyFruitChip,
                    onPlaceBet = onPlaceLuckyFruitBet,
                    onDoubleBets = onDoubleLuckyFruitBets,
                    onClearBets = onClearLuckyFruitBets,
                    onOpenWallet = onOpenWallet,
                    onDismiss = onDismiss
                )
                RoomGameMode.GREEDY -> GreedyWheelGameContent(
                    availableCoins = availableCoins,
                    greedyState = greedyState,
                    onSelectChip = onSelectGreedyChip,
                    onPlaceBet = onPlaceGreedyBet,
                    onPlaceFruitBasket = onPlaceGreedyFruitBasket,
                    onDoubleBets = onDoubleGreedyBets,
                    onClearBets = onClearGreedyBets,
                    onOpenWallet = onOpenWallet,
                    onDismiss = onDismiss
                )
                RoomGameMode.ROCKET_CRASH -> RocketCrashGameContent(
                    availableCoins = availableCoins,
                    crashState = crashState,
                    onSelectChip = onSelectCrashChip,
                    onSelectAutoCashout = onSelectCrashAutoCashout,
                    onPlaceBet = onPlaceCrashBet,
                    onDoubleBet = onDoubleCrashBet,
                    onClearBet = onClearCrashBet,
                    onCashOut = onCashOutCrash
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun GameModeTab(
    selected: Boolean,
    selectedBg: Color,
    selectedText: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) selectedBg else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) selectedText else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RocketCrashGameContent(
    availableCoins: Long,
    crashState: RocketCrashState,
    onSelectChip: (amount: Long, isAllIn: Boolean) -> Unit,
    onSelectAutoCashout: (Double?) -> Unit,
    onPlaceBet: () -> Unit,
    onDoubleBet: () -> Unit,
    onClearBet: () -> Unit,
    onCashOut: () -> Unit
) {
    val canBet = crashState.phase == CrashPhase.BETTING && crashState.remainingSeconds > 0
    val betEndProgress by animateFloatAsState(
        targetValue = (crashState.remainingSeconds / 10f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 850, easing = LinearEasing),
        label = "crashCountdownProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Ziku Rocket Crash 🚀",
                    style = MaterialTheme.typography.titleLarge,
                    color = ZikuGold,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Round #${crashState.roundNumber} • 10s Timer • Peak 20x–50x",
                    style = MaterialTheme.typography.labelSmall,
                    color = ZikuCyan
                )
            }
            WalletBalanceChip(availableCoins = availableCoins)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            color = ZikuCardSurface.copy(alpha = 0.85f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Crashes:",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZikuCyan,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(crashState.recentCrashes) { mult ->
                        val pillColor = if (mult >= 35.0) ZikuGold else ZikuMagenta
                        Surface(
                            color = pillColor.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, pillColor.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "${String.format(Locale.US, "%.2f", mult)}x",
                                fontSize = 11.sp,
                                color = pillColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val arenaBorder = when (crashState.phase) {
            CrashPhase.BETTING -> if (crashState.remainingSeconds <= 3) ZikuRuby else ZikuCyan
            CrashPhase.FLYING -> if (crashState.cashedOutMultiplier != null) ZikuEmerald else ZikuGold
            CrashPhase.CRASHED -> ZikuRuby
        }

        Surface(
            color = ZikuObsidian,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, arenaBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val curvePath = remember { Path() }
                val fillPath = remember { Path() }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    val gridColor = Color.White.copy(alpha = 0.08f)
                    for (i in 1..3) {
                        val yLine = h * (i / 4f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, yLine),
                            end = Offset(w, yLine),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    if (crashState.phase == CrashPhase.FLYING || crashState.phase == CrashPhase.CRASHED) {
                        val normalized = (ln(crashState.currentMultiplier.coerceIn(1.0, 50.0)) / ln(50.0))
                            .toFloat()
                            .coerceIn(0.02f, 0.96f)

                        val startX = w * 0.06f
                        val startY = h * 0.88f
                        val endX = startX + (w * 0.84f * normalized)
                        val endY = startY - (h * 0.72f * (normalized * normalized * 0.65f + normalized * 0.35f))

                        val ctrlX = startX + (endX - startX) * 0.55f
                        val ctrlY = startY - (startY - endY) * 0.12f

                        curvePath.reset()
                        curvePath.moveTo(startX, startY)
                        curvePath.quadraticTo(ctrlX, ctrlY, endX, endY)

                        fillPath.reset()
                        fillPath.moveTo(startX, startY)
                        fillPath.quadraticTo(ctrlX, ctrlY, endX, endY)
                        fillPath.lineTo(endX, startY)
                        fillPath.close()

                        val lineColor = if (crashState.phase == CrashPhase.CRASHED) ZikuRuby else ZikuGold
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                listOf(lineColor.copy(alpha = 0.32f), Color.Transparent),
                                startY = endY,
                                endY = startY
                            )
                        )
                        drawPath(
                            path = curvePath,
                            color = lineColor,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )

                        drawCircle(
                            color = lineColor.copy(alpha = 0.35f),
                            radius = if (crashState.phase == CrashPhase.CRASHED) 22.dp.toPx() else 14.dp.toPx(),
                            center = Offset(endX, endY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 5.dp.toPx(),
                            center = Offset(endX, endY)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    when (crashState.phase) {
                        CrashPhase.BETTING -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = "10s Rocket Timer",
                                    tint = arenaBorder,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "NEXT LAUNCH IN",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = arenaBorder,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${crashState.remainingSeconds}s",
                                fontSize = 44.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (crashState.remainingSeconds <= 3) ZikuRuby else Color.White,
                                modifier = Modifier.testTag("crash_timer_text")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { betEndProgress },
                                color = arenaBorder,
                                trackColor = ZikuCardSurface,
                                modifier = Modifier
                                    .fillMaxWidth(0.7f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (crashState.betCoins > 0L) {
                                    "🚀 Bet Ready: ${formatIndianCoins(crashState.betCoins)} Coins"
                                } else {
                                    "Place bet before liftoff! Crash target: 20x–50x"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = ZikuGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        CrashPhase.FLYING -> {
                            Text(text = "🚀", fontSize = 30.sp)
                            Text(
                                text = "${String.format(Locale.US, "%.2f", crashState.currentMultiplier)}x",
                                fontSize = 44.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (crashState.cashedOutMultiplier != null) ZikuEmerald else Color.White,
                                modifier = Modifier.testTag("crash_multiplier_text")
                            )
                            val liveSub = when {
                                crashState.cashedOutMultiplier != null ->
                                    "✅ Cashed Out @ ${String.format(Locale.US, "%.2f", crashState.cashedOutMultiplier)}x (+${formatIndianCoins(crashState.wonCoins)})"
                                crashState.betCoins > 0L ->
                                    "Win Now: 🪙 ${formatIndianCoins((crashState.betCoins * crashState.currentMultiplier).toLong())}"
                                else ->
                                    "Rocket Climbing • Crash Range 20x–50x"
                            }
                            Text(
                                text = liveSub,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (crashState.cashedOutMultiplier != null) ZikuEmerald else ZikuGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        CrashPhase.CRASHED -> {
                            Text(text = "💥", fontSize = 32.sp)
                            Text(
                                text = "CRASHED @ ${String.format(Locale.US, "%.2f", crashState.currentMultiplier)}x",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ZikuRuby,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("crash_crashed_text")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val outcome = when {
                                crashState.wonCoins > 0L ->
                                    "🎉 You Won ${formatIndianCoins(crashState.wonCoins)} Coins!"
                                crashState.lostCoins > 0L ->
                                    "💔 Lost ${formatIndianCoins(crashState.lostCoins)} Coins — Next round in 2s"
                                else ->
                                    "Next 10s countdown starting..."
                            }
                            Text(
                                text = outcome,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (crashState.wonCoins > 0L) ZikuEmerald else Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (crashState.phase == CrashPhase.BETTING) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bet: ${formatIndianCoins(crashState.betCoins)} Coins",
                    style = MaterialTheme.typography.labelLarge,
                    color = ZikuGold,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDoubleBet,
                        enabled = canBet && crashState.betCoins > 0L && availableCoins >= crashState.betCoins,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            ZikuGold.copy(alpha = if (canBet && crashState.betCoins > 0L && availableCoins >= crashState.betCoins) 0.85f else 0.25f)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("crash_double_button")
                    ) {
                        Text(
                            text = "2x",
                            color = ZikuGold,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    OutlinedButton(
                        onClick = onClearBet,
                        enabled = canBet && crashState.betCoins > 0L,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            ZikuRuby.copy(alpha = if (canBet && crashState.betCoins > 0L) 0.85f else 0.25f)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("crash_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear crash bet",
                            tint = ZikuRuby,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Clear",
                            color = ZikuRuby,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(ZikuCatalog.greedyChipOptions) { chip ->
                    val selected = !crashState.isAllInSelected && crashState.selectedChip == chip
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectChip(chip, false) },
                        label = { Text(formatGameChip(chip), fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ZikuGold,
                            selectedLabelColor = ZikuObsidian,
                            containerColor = ZikuCardSurface,
                            labelColor = Color.White
                        ),
                        modifier = Modifier.testTag("crash_chip_$chip")
                    )
                }
                item {
                    FilterChip(
                        selected = crashState.isAllInSelected,
                        onClick = { onSelectChip(availableCoins, true) },
                        label = { Text("ALL-IN", fontWeight = FontWeight.ExtraBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ZikuMagenta,
                            selectedLabelColor = Color.White,
                            containerColor = ZikuCardSurface,
                            labelColor = ZikuMagenta
                        ),
                        modifier = Modifier.testTag("crash_chip_all_in")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Auto:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.width(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ZikuCatalog.crashAutoCashoutOptions) { target ->
                        val isSel = crashState.autoCashout == target
                        FilterChip(
                            selected = isSel,
                            onClick = { onSelectAutoCashout(target) },
                            label = {
                                Text(
                                    text = if (target == null) "Manual" else "${target.toInt()}x",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ZikuCyan,
                                selectedLabelColor = ZikuObsidian,
                                containerColor = ZikuCardSurface,
                                labelColor = Color.White
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val stakeLabel = if (crashState.isAllInSelected) {
                "Bet ALL-IN (${formatIndianCoins(availableCoins)})"
            } else {
                "Add Bet (+${formatGameChip(crashState.selectedChip)})"
            }
            Button(
                onClick = onPlaceBet,
                enabled = canBet && availableCoins > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = ZikuMagenta, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("crash_place_bet_button")
            ) {
                Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stakeLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        } else if (crashState.phase == CrashPhase.FLYING) {
            if (crashState.betCoins > 0L && crashState.cashedOutMultiplier == null) {
                val livePayout = (crashState.betCoins * crashState.currentMultiplier).toLong()
                Button(
                    onClick = onCashOut,
                    colors = ButtonDefaults.buttonColors(containerColor = ZikuEmerald, contentColor = ZikuObsidian),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("crash_cashout_button")
                ) {
                    Text(
                        text = "CASH OUT  🪙 ${formatIndianCoins(livePayout)} (${String.format(Locale.US, "%.2f", crashState.currentMultiplier)}x)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else if (crashState.cashedOutMultiplier != null) {
                Button(
                    onClick = {},
                    enabled = false,
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = ZikuEmerald.copy(alpha = 0.25f),
                        disabledContentColor = ZikuEmerald
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = "✅ Cashed Out @ ${String.format(Locale.US, "%.2f", crashState.cashedOutMultiplier)}x (+${formatIndianCoins(crashState.wonCoins)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = {},
                    enabled = false,
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = ZikuCardSurface,
                        disabledContentColor = ZikuCyan
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Text(
                        text = "🚀 Flying (${String.format(Locale.US, "%.2f", crashState.currentMultiplier)}x) — Next round soon",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            Button(
                onClick = {},
                enabled = false,
                colors = ButtonDefaults.buttonColors(
                    disabledContainerColor = ZikuRuby.copy(alpha = 0.2f),
                    disabledContentColor = ZikuRuby
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(
                    text = "💥 Crashed at ${String.format(Locale.US, "%.2f", crashState.currentMultiplier)}x — Starting 10s timer...",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun WalletBalanceChip(availableCoins: Long) {
    Surface(
        color = ZikuCardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ZikuGold.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = "Available Coins",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "🪙 ${formatIndianCoins(availableCoins)}",
                style = MaterialTheme.typography.titleSmall,
                color = ZikuGold,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
