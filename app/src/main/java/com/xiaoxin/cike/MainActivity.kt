package com.xiaoxin.cike

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoxin.cike.ui.CikeViewModel
import com.xiaoxin.cike.ui.components.AppTab
import com.xiaoxin.cike.ui.components.FloatingPillNav
import com.xiaoxin.cike.ui.screens.AppearanceScreen
import com.xiaoxin.cike.ui.screens.HomeScreen
import com.xiaoxin.cike.ui.screens.StudyScreen
import com.xiaoxin.cike.ui.theme.LocalVocabTokens
import com.xiaoxin.cike.ui.theme.VocabTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.US
        }

        setContent {
            val vm: CikeViewModel = viewModel()
            val theme by vm.themeConfig.collectAsState()
            val state by vm.uiState.collectAsState()
            var activeTab by remember { mutableStateOf(AppTab.HOME) }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    if (!text.isNullOrBlank()) {
                        vm.importXxtText(text) { activeTab = AppTab.STUDY }
                    }
                }
            }

            VocabTheme(
                palette = theme.palette,
                material = theme.material,
                mode = theme.mode
            ) {
                val t = LocalVocabTokens.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(t.canvas)
                        .statusBarsPadding()
                ) {
                    when (activeTab) {
                        AppTab.HOME -> HomeScreen(
                            books = state.books,
                            dueCount = state.dueCount,
                            masteredCount = state.masteredCount,
                            streakDays = (state.totalReviewsToday / 5).coerceAtLeast(1),
                            onStartStudy = { activeTab = AppTab.STUDY },
                            onImportXxt = { importLauncher.launch(arrayOf("*/*")) }
                        )
                        AppTab.STUDY -> StudyScreen(
                            card = state.allCards.getOrNull(state.currentIndex),
                            allCards = state.allCards,
                            progressIndex = (state.currentIndex + 1).coerceAtMost(state.allCards.size),
                            totalCount = state.allCards.size,
                            onRate = { vm.rateCurrentCard(it) },
                            onSpeak = { word ->
                                tts?.speak(word, TextToSpeech.QUEUE_FLUSH, null, "cike_tts")
                            }
                        )
                        AppTab.APPEARANCE -> AppearanceScreen(
                            palette = theme.palette,
                            material = theme.material,
                            mode = theme.mode,
                            onPaletteChange = { vm.setPalette(it) },
                            onMaterialChange = { vm.setMaterial(it) },
                            onModeChange = { vm.setMode(it) }
                        )
                    }

                    FloatingPillNav(
                        activeTab = activeTab,
                        onSelect = { activeTab = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 14.dp)
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
