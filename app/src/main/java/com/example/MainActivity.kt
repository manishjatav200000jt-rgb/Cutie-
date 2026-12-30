package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.ui.CutieViewModel
import com.example.ui.components.CutieCosmicBackground
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.HomeVoiceScreen
import com.example.ui.screens.MindScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.AlertRed
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CutieTheme
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidNavy

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Required Firebase App Check init with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            CutieTheme {
                CutieAppRoot()
            }
        }
    }
}

@Composable
private fun CutieAppRoot(viewModel: CutieViewModel = viewModel()) {
    val mood by viewModel.currentMood.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var studioSubTab by remember { mutableIntStateOf(0) }
    var isListening by remember { mutableStateOf(false) }

    LaunchedEffect(toastMsg) {
        val msg = toastMsg
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    CutieCosmicBackground(mood = mood) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                CutieOrbBottomBar(
                    selectedTab = selectedTab,
                    isActive = isSpeaking || isListening,
                    onSelectTab = { selectedTab = it },
                    onCenterOrbClick = {
                        viewModel.stopSpeaking()
                        isListening = false
                        viewModel.showToast("Voice stopped — Cutie standing by.")
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    0 -> HomeVoiceScreen(
                        viewModel = viewModel,
                        isListeningExternal = isListening,
                        onListeningChange = { isListening = it },
                        onNavigateTab = { tab, sub ->
                            studioSubTab = sub
                            selectedTab = tab
                        }
                    )
                    1 -> StudioScreen(
                        viewModel = viewModel,
                        selectedTab = studioSubTab,
                        onSelectTab = { studioSubTab = it }
                    )
                    2 -> CallsScreen(viewModel = viewModel)
                    3 -> MindScreen(viewModel = viewModel)
                    else -> SettingsScreen(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun CutieOrbBottomBar(
    selectedTab: Int,
    isActive: Boolean,
    onSelectTab: (Int) -> Unit,
    onCenterOrbClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .background(VoidNavy.copy(alpha = 0.96f))
            .border(width = 0.5.dp, color = NeonCyan.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            OrbNavItem("Home", Icons.Default.Home, selectedTab == 0, "nav_home", Modifier.weight(1f)) { onSelectTab(0) }
            OrbNavItem("Vision", Icons.Default.CenterFocusStrong, selectedTab == 1, "nav_vision", Modifier.weight(1f)) { onSelectTab(1) }

            // Center spacer reserved for the floating glowing Stop/Voice orb
            Spacer(modifier = Modifier.size(64.dp))

            OrbNavItem("Calls", Icons.Default.Call, selectedTab == 2, "nav_calls", Modifier.weight(1f)) { onSelectTab(2) }
            OrbNavItem("Memory", Icons.Default.Psychology, selectedTab == 3, "nav_memory", Modifier.weight(1f)) { onSelectTab(3) }
            OrbNavItem("Settings", Icons.Default.Settings, selectedTab == 4, "nav_settings", Modifier.weight(1f)) { onSelectTab(4) }
        }

        // Floating glowing red/orange orb matching user's uploaded photo!
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp)
                .size(68.dp)
                .shadow(elevation = 16.dp, shape = CircleShape, ambientColor = EmberOrange, spotColor = AlertRed)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            EmberOrange,
                            AlertRed,
                            Color(0xFF9E1B14)
                        )
                    )
                )
                .border(
                    width = if (isActive) 3.dp else 2.dp,
                    color = if (isActive) NeonCyan else Color(0xFFFF9A76),
                    shape = CircleShape
                )
                .clickable { onCenterOrbClick() }
                .testTag("center_glow_orb_button"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                    .background(TextPrimary)
            )
        }
    }
}

@Composable
private fun OrbNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(56.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) NeonCyan else TextMuted,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (selected) NeonCyan else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
