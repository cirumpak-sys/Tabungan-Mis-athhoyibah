package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SemanticFinanceColors(
    val income: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val accentGold: Color,
)

val LocalSemanticFinanceColors = staticCompositionLocalOf {
    SemanticFinanceColors(
        income = IncomeGreenLight,
        incomeContainer = IncomeGreenContainerLight,
        onIncomeContainer = OnIncomeGreenContainerLight,
        expense = ExpenseRedLight,
        expenseContainer = ExpenseRedContainerLight,
        onExpenseContainer = OnExpenseRedContainerLight,
        accentGold = AmberSecondary
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = AmberSecondary,
    onSecondary = AmberOnSecondary,
    secondaryContainer = AmberSecondaryContainer,
    onSecondaryContainer = AmberOnSecondaryContainer,
    tertiary = TealTertiary,
    onTertiary = TealOnTertiary,
    tertiaryContainer = TealTertiaryContainer,
    onTertiaryContainer = TealOnTertiaryContainer,
    background = IvoryBackground,
    onBackground = DeepForestText,
    surface = IvorySurface,
    onSurface = DeepForestText,
    surfaceVariant = SoftMintSurfaceVariant,
    onSurfaceVariant = MutedForestText,
    outline = OutlineSage,
    error = ExpenseRedLight,
    onError = Color.White,
    errorContainer = ExpenseRedContainerLight,
    onErrorContainer = OnExpenseRedContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldPrimaryContainerDark,
    onPrimaryContainer = EmeraldOnPrimaryContainerDark,
    secondary = AmberSecondaryDark,
    onSecondary = AmberOnSecondaryDark,
    secondaryContainer = AmberSecondaryContainerDark,
    onSecondaryContainer = AmberOnSecondaryContainerDark,
    background = DarkForestBackground,
    onBackground = DarkForestText,
    surface = DarkForestSurface,
    onSurface = DarkForestText,
    surfaceVariant = DarkForestSurfaceVariant,
    onSurfaceVariant = DarkForestMutedText,
    outline = DarkOutlineSage,
    error = ExpenseRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = ExpenseRedContainerDark,
    onErrorContainer = OnExpenseRedContainerDark
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TabunganMiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        SemanticFinanceColors(
            income = IncomeGreenDark,
            incomeContainer = IncomeGreenContainerDark,
            onIncomeContainer = OnIncomeGreenContainerDark,
            expense = ExpenseRedDark,
            expenseContainer = ExpenseRedContainerDark,
            onExpenseContainer = OnExpenseRedContainerDark,
            accentGold = AmberSecondaryDark
        )
    } else {
        SemanticFinanceColors(
            income = IncomeGreenLight,
            incomeContainer = IncomeGreenContainerLight,
            onIncomeContainer = OnIncomeGreenContainerLight,
            expense = ExpenseRedLight,
            expenseContainer = ExpenseRedContainerLight,
            onExpenseContainer = OnExpenseRedContainerLight,
            accentGold = AmberSecondary
        )
    }

    CompositionLocalProvider(LocalSemanticFinanceColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
