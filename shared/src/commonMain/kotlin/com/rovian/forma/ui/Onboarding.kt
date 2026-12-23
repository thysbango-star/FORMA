package com.rovian.forma.ui

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.rovian.forma.design.GlassRole
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rovian.forma.design.BuiltInThemes
import com.rovian.forma.design.LocalEffects
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.shapeLg
import com.rovian.forma.model.CentreMode
import com.rovian.forma.model.IconAppearance
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.model.PlatformKind
import com.rovian.forma.model.RenderProfile
import com.rovian.forma.model.SwipeDownAction
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.delay

/**
 * First run. Introduces Rovian without overwhelming: every step has a sensible default and can
 * be skipped, and making Rovian the Home screen is explained before Android is asked.
 */
@Composable
fun Onboarding(store: FormaStore, images: WallpaperImages) {
    var step by remember { mutableStateOf(0) }
    // Soreno, Rovian's app store, comes with Forma: on a phone that can install apps, setup offers it before the end.
    val pages = remember(store.platform.canInstallApps) {
        buildList { add(0); add(1); add(2); add(3); add(4); if (store.platform.canInstallApps) add(SORENO_PAGE); add(5) }
    }
    val steps = pages.size
    // On Wi-Fi, Soreno downloads quietly while you choose a look, so it's ready when you reach it.
    LaunchedEffect(Unit) { store.prefetchSoreno() }
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize()) {
        Wallpaper(store, images, p, LocalEffects.current)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(Space.s5)) {
            if (step > 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(steps - 1) { i -> Box(Modifier.weight(1f).height(4.dp).then(if (i < step) Modifier.clip(CircleShape).background(LocalPalette.current.ink) else Modifier.glass(CircleShape, GlassRole.SOLID))) }
            }
            AnimatedContent(step, Modifier.weight(1f), transitionSpec = {
                (fadeIn(tween(320)) + scaleIn(Motion.rise(), initialScale = 0.94f)) togetherWith fadeOut(tween(160))
            }, label = "onboarding") { s ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                    when (pages.getOrElse(s) { 5 }) {
                        0 -> Hello()
                        1 -> ChooseTheme(store)
                        2 -> ChooseIcons(store)
                        3 -> ChooseNavigation(store)
                        4 -> ChooseProfile(store)
                        SORENO_PAGE -> SorenoStep(store)
                        else -> MakeDefault(store)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (step in 1 until steps - 1) PillButton("Skip") { step = steps - 1 }
                if (step > 0) { Spacer(Modifier.width(Space.s2)); PillButton("Back", Icons.Rounded.ArrowBack) { step-- } }
                Spacer(Modifier.weight(1f))
                if (step < steps - 1) PillButton(if (step == 0) "Get started" else "Continue", Icons.Rounded.ArrowForward, primary = true) { step++ }
                else PillButton("Start using Rovian", Icons.Rounded.Check, primary = true) {
                    store.updatePrefs { it.copy(onboarded = true) }
                    store.createPresetProfiles()
                }
            }
        }
    }
}

private const val SORENO_PAGE = 50

@Composable
private fun Hello() {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(400); show = true }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // No orb, no glow: the horizon behind is the identity; the words carry the moment.
        if (show) TextReveal("Hello", TypeScale.display.copy(fontSize = 64.sp, fontWeight = FontWeight.SemiBold), LocalPalette.current.ink, 900)
        Spacer(Modifier.height(Space.s3))
        if (show) TextReveal("Your new Home screen takes a minute to set up. One UI stays installed, one tap away.", TypeScale.body, LocalPalette.current.inkMuted, 1400)
    }
}

@Composable
private fun StepTitle(title: String, body: String) {
    T(title, TypeScale.title1)
    Muted(body, TypeScale.body, modifier = Modifier.padding(top = Space.s2, bottom = Space.s5))
}

@Composable
private fun ChooseTheme(store: FormaStore) {
    StepTitle("Choose your look", "You can change it, customise it or make your own any time.")
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
        items(BuiltInThemes.all) { t ->
            val on = store.prefs.themeId == t.id
            Column(Modifier.width(150.dp).pressable { store.applyTheme(t.id) }) {
                ThemePreview(t, store, Modifier.fillMaxWidth().aspectRatio(0.6f)
                    .then(if (on) Modifier.border(2.dp, LocalPalette.current.ink, RoundedCornerShape(24.dp)) else Modifier))
                T(t.name, TypeScale.callout, modifier = Modifier.padding(top = Space.s2), maxLines = 1)
            }
        }
    }
}

@Composable
private fun ChooseIcons(store: FormaStore) {
    val apps by store.platform.apps.collectAsState()
    StepTitle("Icon appearance", "Original keeps every app's branding. Glass and Spatial turn icons into crafted objects.")
    val sample = apps.filter { !it.isSystem }.ifEmpty { apps }.take(4)
    OptionList(
        IconAppearance.entries, store.globalAppearance, { it.label }, { it.blurb },
        leading = { a -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { sample.take(3).forEachIndexed { i, app -> AppIcon(app, a, 32.dp, i) } } },
    ) { a -> store.updatePrefs { it.copy(iconAppearance = a) } }
}

@Composable
private fun ChooseNavigation(store: FormaStore) {
    StepTitle("How you get around", "Swipe up for all apps. Choose what swiping down does.")
    GroupCard {
        Column(Modifier.padding(Space.s4)) {
            Muted("Swipe down on Home opens", TypeScale.caption)
            Spacer(Modifier.height(Space.s2))
            ChoiceChips(SwipeDownAction.entries, store.prefs.swipeDown, { it.label }) { v -> store.updatePrefs { it.copy(swipeDown = v) } }
        }
    }
    Spacer(Modifier.height(Space.s3))
    OptionList(CentreMode.entries, store.prefs.centreMode, { it.label }, { it.blurb }) { m -> store.updatePrefs { it.copy(centreMode = m) } }
}

@Composable
private fun ChooseProfile(store: FormaStore) {
    StepTitle("Effects and performance", "Rovian adapts its glass and motion to your device. Balanced suits most phones, including the Galaxy A series.")
    OptionList(RenderProfile.entries, store.prefs.renderProfile, { it.label }, { it.blurb }) { rp -> store.updatePrefs { it.copy(renderProfile = rp) } }
}

@Composable
private fun MakeDefault(store: FormaStore) {
    val platform = store.platform
    val tick by platform.permissionChanges.collectAsState()
    if (platform.kind != PlatformKind.ANDROID) {
        StepTitle("You're set", "Rovian opens as a full desktop experience. Close it any time to return to Windows.")
        return
    }
    val isDefault = remember(tick) { platform.isDefaultHome() == true }
    StepTitle("Make Rovian your Home screen?", "Pressing Home will open Rovian instead of One UI Home. Nothing is removed: One UI stays installed, and Settings › Experience Manager › Switch to Samsung One UI takes you back in one tap.")
    GroupCard {
        SettingRow(if (isDefault) "Rovian is your Home screen" else "Make Rovian my Home screen", "Android asks you to confirm", if (isDefault) Icons.Rounded.CheckCircle else Icons.Rounded.Home,
            onClick = if (isDefault) null else ({ platform.requestHomeRole() }))
        SettingRow("Not now", "Open Rovian like any other app and decide later", Icons.Rounded.Schedule)
    }
    Spacer(Modifier.height(Space.s4))
    T("Optional access", TypeScale.headline)
    Muted("Each one turns on a feature. Skip any of them.", TypeScale.caption, modifier = Modifier.padding(bottom = Space.s2))
    GroupCard {
        listOf(PermissionKind.NOTIFICATIONS, PermissionKind.CALENDAR, PermissionKind.CONTACTS).forEach { k ->
            val granted = remember(tick) { platform.hasPermission(k) }
            SettingRow(k.label, k.why, if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, onClick = { platform.requestPermission(k) })
        }
    }
}

/** Shown after an unexpected stop: a guaranteed, one-tap way back to One UI. */
@Composable
fun RecoveryScreen(store: FormaStore, onRecovered: () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize()) {
        ThemeBackdrop(p, LocalEffects.current.copy(ambientLight = false))
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(Space.s6), verticalArrangement = Arrangement.Center) {
            Icon(Icons.Rounded.HealthAndSafety, null, tint = p.ink, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(Space.s4))
            T("Rovian stopped unexpectedly", TypeScale.title1)
            Muted("Your apps and files are fine. Choose what to do.", TypeScale.body, modifier = Modifier.padding(top = Space.s2, bottom = Space.s6))
            GroupCard {
                SettingRow("Switch to Samsung One UI", "Opens Android's Home app setting", Icons.Rounded.SwapHoriz, onClick = { store.platform.openHomeSettings() })
                SettingRow("Continue with Rovian", "Try again with your current setup", Icons.Rounded.Refresh, onClick = onRecovered)
                SettingRow("Continue with lighter effects", "Switches to the Essential profile", Icons.Rounded.Speed, onClick = {
                    store.updatePrefs { it.copy(renderProfile = RenderProfile.ESSENTIAL) }; onRecovered()
                })
                SettingRow("Reset the Home layout", "Keeps your theme and settings", Icons.Rounded.RestartAlt, onClick = { store.resetLayout(); onRecovered() })
            }
        }
    }
    @Suppress("UNUSED_VARIABLE") val k = Color.Transparent to MaterialKind.GLASS
}
