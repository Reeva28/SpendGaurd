package com.spendguard.ui

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * "Mocha" palette (from colour_inspo*.jpg): Balsamico, Wood Bark, Espresso, Coffee, Mocha,
 * Baker's Dream, Biscuit. Dark smoky glass over warm browns, cream text, biscuit accents.
 */
object Mocha {
    val Balsamico = Color(0xFF160C06)
    val WoodBark = Color(0xFF332116)
    val Espresso = Color(0xFF3B211A)
    val EspressoBar = Color(0xFF5C402F)
    val Coffee = Color(0xFF80513A)
    val MochaDelight = Color(0xFF91664A)
    val BakersDream = Color(0xFFC89674)
    val Biscuit = Color(0xFFD8B28F)
    val Cream = Color(0xFFF3E9DD)
}

object GlassColors {
    val BgTop = Mocha.Balsamico
    val BgMid = Mocha.WoodBark
    val BgBottom = Mocha.Espresso
    val Text = Mocha.Cream
    val TextDim = Color(0xB3F3E9DD)
    val Accent = Mocha.Biscuit
    /** Ink on the cream "hero" card. */
    val InkOnCream = Mocha.Balsamico
    val InkOnCreamDim = Color(0xA6332116)
    // Status colours, warmed up to sit with the browns.
    val Green = Color(0xFFA9C79A)
    val Amber = Color(0xFFE9B872)
    val Red = Color(0xFFE58B73)
}

val GlassColorScheme = darkColorScheme(
    primary = GlassColors.Accent,
    onPrimary = Mocha.Balsamico,
    secondary = Mocha.BakersDream,
    onSecondary = Mocha.Balsamico,
    background = GlassColors.BgTop,
    surface = Mocha.WoodBark,
    onSurface = GlassColors.Text,
    onBackground = GlassColors.Text,
    surfaceVariant = Color(0x33D8B28F),
    onSurfaceVariant = GlassColors.TextDim,
    outline = Color(0x59F3E9DD),
    error = GlassColors.Red,
    errorContainer = Color(0x40E58B73),
    onErrorContainer = GlassColors.Text,
)

/**
 * Espresso gradient with soft blurred mocha/biscuit orbs and a diagonal "window light" streak,
 * like afternoon sun on a wooden table (ui_inspo.jpg). Gives the glass panels something warm to refract.
 */
@Composable
fun GlassBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(GlassColors.BgTop, GlassColors.BgMid, GlassColors.BgBottom)))
    ) {
        val soft = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(90.dp) else Modifier
        Canvas(Modifier.fillMaxSize().then(soft)) {
            val r = size.minDimension
            drawCircle(Mocha.BakersDream.copy(alpha = 0.45f), radius = r * 0.45f, center = Offset(size.width * 0.10f, size.height * 0.10f))
            drawCircle(Mocha.MochaDelight.copy(alpha = 0.45f), radius = r * 0.42f, center = Offset(size.width * 0.98f, size.height * 0.48f))
            drawCircle(Mocha.Coffee.copy(alpha = 0.50f), radius = r * 0.38f, center = Offset(size.width * 0.15f, size.height * 0.90f))
            val beam = Path().apply {
                moveTo(size.width * 0.55f, 0f)
                lineTo(size.width * 0.85f, 0f)
                lineTo(size.width * 0.25f, size.height)
                lineTo(-size.width * 0.05f, size.height)
                close()
            }
            drawPath(beam, Mocha.Biscuit.copy(alpha = 0.10f))
        }
        content()
    }
}

/**
 * Frosted pane.
 * - default: smoky espresso glass with a warm cream rim (the dark cards in ui_inspo.jpg)
 * - [strong]: nearly opaque, for sheets over other apps
 * - [cream]: the light "latte" card with dark ink, for the headline number
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    cream: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    val fill = when {
        cream -> Brush.linearGradient(listOf(Color(0xF5F3E9DD), Color(0xEBE2CDB6)))
        strong -> Brush.linearGradient(listOf(Color(0xEB3B211A), Color(0xEB160C06)))
        else -> Brush.linearGradient(listOf(Color(0x33D8B28F), Color(0x1A5C402F), Color(0x26160C06)))
    }
    val rim = if (cream) {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0x33C89674)))
    } else {
        Brush.verticalGradient(listOf(Color(0x66F3E9DD), Color(0x14F3E9DD)))
    }
    Box(
        modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, rim, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        if (cream) {
            CompositionLocalProvider(LocalContentColor provides GlassColors.InkOnCream) { content() }
        } else {
            content()
        }
    }
}

/**
 * Pill button. [filled] = cream pill with espresso text (main action on dark glass).
 * [dark] = near-black pill with cream text, for a cream card (like "Pay" in ui_inspo.jpg).
 */
@Composable
fun GlassButton(
    label: String,
    filled: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    dark: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    val bg = when {
        !enabled -> Color(0x1AF3E9DD)
        dark -> Mocha.Balsamico
        filled -> Mocha.Cream
        else -> Color(0x1FF3E9DD)
    }
    val fg = when {
        !enabled -> GlassColors.TextDim
        dark -> Mocha.Cream
        filled -> Mocha.Balsamico
        else -> GlassColors.Text
    }
    Box(
        modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, if (dark) Color(0x33F3E9DD) else Color(0x59F3E9DD), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun glassFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = GlassColors.Accent,
    unfocusedBorderColor = Color(0x59F3E9DD),
    focusedContainerColor = Color(0x14F3E9DD),
    unfocusedContainerColor = Color(0x0DF3E9DD),
    focusedTextColor = GlassColors.Text,
    unfocusedTextColor = GlassColors.Text,
    focusedLabelColor = GlassColors.Accent,
    unfocusedLabelColor = GlassColors.TextDim,
    cursorColor = GlassColors.Accent,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassTopBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = Color.Transparent,
    titleContentColor = GlassColors.Text,
    navigationIconContentColor = GlassColors.Text,
    actionIconContentColor = GlassColors.Text,
)

val GlassDialogColor = Color(0xF2332116)

/** Floating action button: cream circle, espresso icon. */
val FabContainer = Mocha.Cream
val FabContent = Mocha.Balsamico
