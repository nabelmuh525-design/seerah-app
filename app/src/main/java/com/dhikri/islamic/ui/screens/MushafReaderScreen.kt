package com.dhikri.islamic.ui.screens

import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dhikri.islamic.data.local.entity.AyahEntity
import com.dhikri.islamic.data.local.entity.TafsirEntryEntity
import com.dhikri.islamic.domain.util.AyahImageShareHelper
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.HafsFontFamily
import com.dhikri.islamic.ui.theme.ReadingThemes
import com.dhikri.islamic.ui.theme.SoftGold
import com.dhikri.islamic.ui.theme.readingThemeByKey
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private data class AyahReciter(
    val id: String,
    val nameArabic: String,
    val shortLabel: String
)

private val ayahReciters = listOf(
    AyahReciter("husary", "الشيخ محمود خليل الحصري", "الحصري"),
    AyahReciter("minshawy", "الشيخ محمد صديق المنشاوي", "المنشاوي"),
    AyahReciter("alafasy", "الشيخ مشاري راشد العفاسي", "العفاسي"),
    AyahReciter("abdulbasit", "الشيخ عبد الباسط عبد الصمد", "عبد الباسط")
)

private fun ayahAudioCandidates(reciterId: String, s3: String, a3: String, globalAyahId: Int): List<String> = when (reciterId) {
    "minshawy" -> listOf(
        "https://everyayah.com/data/Minshawy_Murattal_128kbps/$s3$a3.mp3",
        "https://cdn.islamic.network/quran/audio/128/ar.minshawi/$globalAyahId.mp3"
    )
    "alafasy" -> listOf(
        "https://everyayah.com/data/Alafasy_128kbps/$s3$a3.mp3",
        "https://cdn.islamic.network/quran/audio/128/ar.alafasy/$globalAyahId.mp3"
    )
    "abdulbasit" -> listOf(
        "https://everyayah.com/data/Abdul_Basit_Murattal_64kbps/$s3$a3.mp3",
        "https://cdn.islamic.network/quran/audio/64/ar.abdulbasitmurattal/$globalAyahId.mp3"
    )
    else -> listOf(
        "https://verses.quran.foundation/Husary/mp3/$s3$a3.mp3",
        "https://cdn.islamic.network/quran/audio/128/ar.husary/$globalAyahId.mp3",
        "https://cdn.islamic.network/quran/audio/64/ar.husary/$globalAyahId.mp3",
        "https://everyayah.com/data/Husary_64kbps/$s3$a3.mp3"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafReaderScreen(
    initialPage: Int,
    initialSurahId: Int = 0,
    initialAyahNumber: Int = 0,
    viewModel: DhikriViewModel,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    var currentPage by remember { mutableIntStateOf(initialPage.coerceIn(1, 604)) }
    var pendingSurahId by remember { mutableIntStateOf(initialSurahId) }
    var pendingAyahNumber by remember { mutableIntStateOf(initialAyahNumber) }
    var selectedSurahOverride by remember { mutableIntStateOf(initialSurahId) }
    var hasScrolledToTarget by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val cachedInitial = remember(currentPage) { viewModel.getCachedPageAyahs(currentPage) }
    val ayahs by viewModel.observePageAyahs(currentPage).collectAsState(initial = cachedInitial)
    val surahs by viewModel.surahs.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val favoriteAyahs by viewModel.favoriteAyahs.collectAsState()

    var selectedAyah by remember { mutableStateOf<AyahEntity?>(null) }
    var selectedTafsirEntries by remember { mutableStateOf<List<TafsirEntryEntity>>(emptyList()) }
    var showThemePicker by remember { mutableStateOf(false) }
    var isFullScreen by remember { mutableStateOf(false) }
    var showAyahPlayer by remember { mutableStateOf(false) }
    var isPlayingAyahAudio by remember { mutableStateOf(false) }
    var isPausedAyahAudio by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(0) } // 0=إيقاف, 1=مرة, 2=3 مرات, 3=مستمر
    var selectedReciterId by remember { mutableStateOf("husary") }
    var remainingRepeats by remember { mutableIntStateOf(0) }
    var pendingPlayerEdge by remember { mutableIntStateOf(0) } // 1=first on next page, -1=last on prev page
    var audioStatusText by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var audioJob by remember { mutableStateOf<Job?>(null) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val currentView = LocalView.current
    val palette = readingThemeByKey(settings.readingThemeKey)

    DisposableEffect(currentView) {
        currentView.keepScreenOn = true
        onDispose { currentView.keepScreenOn = false }
    }

    DisposableEffect(context) {
        onDispose {
            audioJob?.cancel()
            audioJob = null
            runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
            runCatching { tts?.stop(); tts?.shutdown() }
        }
    }

    fun speakArabicMeaning(text: String) {
        val existing = tts
        if (existing != null) {
            existing.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word_meaning")
            return
        }
        var created: TextToSpeech? = null
        created = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                created?.language = Locale("ar")
                created?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word_meaning")
            }
        }
        tts = created
    }

    fun stopAllAudio(clearStatus: Boolean = true) {
        audioJob?.cancel()
        audioJob = null
        runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
        mediaPlayer = null
        isPlayingAyahAudio = false
        isPausedAyahAudio = false
        remainingRepeats = 0
        if (clearStatus) audioStatusText = null
        runCatching { tts?.stop() }
    }

    fun repeatCountForMode(mode: Int): Int = when (mode) {
        1 -> 1
        2 -> 2
        else -> 0
    }

    // Fast cached single-ayah pronunciation (64kbps -> ~35KB, downloads in ~0.3s and plays from local cache!)
    fun playAyahPronunciation(surahId: Int, ayahNumber: Int, globalAyahId: Int) {
        stopAllAudio()
        remainingRepeats = repeatCountForMode(repeatMode)
        val s3 = "%03d".format(surahId)
        val a3 = "%03d".format(ayahNumber)
        audioStatusText = "جاري تجهيز النطق المجوّد..."

        val reciter = ayahReciters.firstOrNull { it.id == selectedReciterId } ?: ayahReciters.first()
        audioJob = scope.launch {
            val cacheDir = File(context.cacheDir, "ayah_audio/${reciter.id}").apply { mkdirs() }
            val localFile = File(cacheDir, "${s3}_${a3}.mp3")

            val ready = if (localFile.exists() && localFile.length() > 1500L) {
                true
            } else {
                withContext(Dispatchers.IO) {
                    val candidates = ayahAudioCandidates(reciter.id, s3, a3, globalAyahId)
                    var success = false
                    for (urlStr in candidates) {
                        val downloaded = runCatching {
                            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                                connectTimeout = 7_000
                                readTimeout = 9_000
                                instanceFollowRedirects = true
                                setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
                            }
                            if (conn.responseCode == 200) {
                                val tmpFile = File(cacheDir, "${s3}_${a3}.mp3.tmp")
                                val expectedLen = conn.contentLengthLong
                                conn.inputStream.use { inp ->
                                    tmpFile.outputStream().use { out -> inp.copyTo(out) }
                                }
                                conn.disconnect()
                                val validSize = tmpFile.length() > 1500L && (expectedLen <= 0L || tmpFile.length() >= expectedLen)
                                if (validSize) {
                                    if (localFile.exists()) localFile.delete()
                                    tmpFile.renameTo(localFile)
                                } else {
                                    tmpFile.delete()
                                    false
                                }
                            } else {
                                conn.disconnect()
                                false
                            }
                        }.getOrDefault(false)
                        if (downloaded) {
                            success = true
                            break
                        }
                    }
                    success
                }
            }

            if (!ready) {
                isPlayingAyahAudio = false
                audioStatusText = "تحتاج اتصال إنترنت سريع لسماع نطق الآية"
                return@launch
            }

            runCatching {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(localFile.absolutePath)
                    prepare()
                    setOnCompletionListener { player ->
                        if (repeatMode == 3) {
                            runCatching {
                                player.seekTo(0)
                                player.start()
                            }.onFailure {
                                isPlayingAyahAudio = false
                                isPausedAyahAudio = false
                                audioStatusText = null
                            }
                        } else if (remainingRepeats > 0) {
                            remainingRepeats--
                            runCatching {
                                player.seekTo(0)
                                player.start()
                            }.onFailure {
                                isPlayingAyahAudio = false
                                isPausedAyahAudio = false
                                audioStatusText = null
                            }
                        } else {
                            isPlayingAyahAudio = false
                            isPausedAyahAudio = false
                            audioStatusText = "انتهت تلاوة الآية"
                        }
                    }
                    start()
                }
                mediaPlayer = mp
                isPlayingAyahAudio = true
                isPausedAyahAudio = false
                audioStatusText = "يُقرأ الآن بصوت ${reciter.shortLabel}"
            }.onFailure {
                isPlayingAyahAudio = false
                isPausedAyahAudio = false
                audioStatusText = "تعذّر تشغيل الصوت"
            }
        }
    }

    fun togglePlayPause(ayah: AyahEntity) {
        val mp = mediaPlayer
        if (isPlayingAyahAudio && mp != null) {
            runCatching { mp.pause() }
            isPlayingAyahAudio = false
            isPausedAyahAudio = true
            audioStatusText = "متوقف مؤقتًا"
        } else if (isPausedAyahAudio && mp != null) {
            runCatching { mp.start() }
            isPlayingAyahAudio = true
            isPausedAyahAudio = false
            audioStatusText = "يُقرأ الآن بصوت ${(ayahReciters.firstOrNull { it.id == selectedReciterId } ?: ayahReciters.first()).shortLabel}"
        } else {
            playAyahPronunciation(ayah.surahId, ayah.ayahNumber, ayah.id)
        }
    }

    fun movePlayerAyah(step: Int) {
        val current = selectedAyah ?: return
        val idx = ayahs.indexOfFirst { it.id == current.id }
        if (idx >= 0) {
            val targetIdx = idx + step
            if (targetIdx in ayahs.indices) {
                val nextAyah = ayahs[targetIdx]
                selectedAyah = nextAyah
                playAyahPronunciation(nextAyah.surahId, nextAyah.ayahNumber, nextAyah.id)
            } else if (step > 0 && currentPage < 604) {
                stopAllAudio()
                pendingPlayerEdge = 1
                pendingSurahId = 0
                pendingAyahNumber = 0
                selectedSurahOverride = 0
                hasScrolledToTarget = false
                currentPage++
            } else if (step < 0 && currentPage > 1) {
                stopAllAudio()
                pendingPlayerEdge = -1
                pendingSurahId = 0
                pendingAyahNumber = 0
                selectedSurahOverride = 0
                hasScrolledToTarget = false
                currentPage--
            }
        }
    }

    LaunchedEffect(currentPage) {
        if (pendingSurahId <= 0) {
            listState.scrollToItem(0)
        }
        viewModel.prefetchAdjacentPages(currentPage)
    }

    LaunchedEffect(currentPage, ayahs, pendingPlayerEdge) {
        if (pendingPlayerEdge != 0 && ayahs.isNotEmpty() && showAyahPlayer) {
            val edgeAyah = if (pendingPlayerEdge > 0) ayahs.first() else ayahs.last()
            pendingPlayerEdge = 0
            selectedAyah = edgeAyah
            playAyahPronunciation(edgeAyah.surahId, edgeAyah.ayahNumber, edgeAyah.id)
        }
    }

    LaunchedEffect(currentPage, ayahs, pendingSurahId, pendingAyahNumber) {
        if (pendingSurahId > 0 && ayahs.isNotEmpty() && !hasScrolledToTarget) {
            val targetIdx = ayahs.indexOfFirst { ayah ->
                ayah.surahId == pendingSurahId && (pendingAyahNumber <= 0 || ayah.ayahNumber == pendingAyahNumber)
            }.takeIf { it >= 0 } ?: ayahs.indexOfFirst { it.surahId == pendingSurahId }
            if (targetIdx >= 0) {
                listState.scrollToItem(targetIdx)
            }
            hasScrolledToTarget = true
            pendingSurahId = 0
            pendingAyahNumber = 0
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .collect { scrolling ->
                if (scrolling && hasScrolledToTarget) {
                    selectedSurahOverride = 0
                }
            }
    }

    LaunchedEffect(currentPage, ayahs, pendingSurahId, selectedSurahOverride) {
        if (pendingSurahId <= 0) {
            val targetToSave = if (selectedSurahOverride > 0) {
                ayahs.firstOrNull { it.surahId == selectedSurahOverride } ?: ayahs.firstOrNull()
            } else {
                ayahs.firstOrNull()
            }
            targetToSave?.let { first ->
                viewModel.saveLastRead(first.surahId, first.ayahNumber, currentPage)
            }
        }
    }

    LaunchedEffect(selectedAyah) {
        val a = selectedAyah
        selectedTafsirEntries = if (a != null) {
            viewModel.getTafsirForAyah(a.surahId, a.ayahNumber)
        } else {
            emptyList()
        }
    }

    BackHandler(enabled = showAyahPlayer || selectedAyah != null || showThemePicker || isFullScreen) {
        when {
            showAyahPlayer -> {
                stopAllAudio()
                showAyahPlayer = false
            }
            showThemePicker -> showThemePicker = false
            selectedAyah != null -> {
                stopAllAudio()
                selectedAyah = null
            }
            isFullScreen -> isFullScreen = false
        }
    }

    val visibleAyah by remember(ayahs) {
        derivedStateOf {
            if (ayahs.isEmpty()) null
            else ayahs.getOrNull(listState.firstVisibleItemIndex.coerceIn(0, ayahs.lastIndex))
        }
    }
    val activeAyah = visibleAyah ?: ayahs.firstOrNull()
    val displaySurahId = if (selectedSurahOverride > 0) selectedSurahOverride else (activeAyah?.surahId ?: 1)
    val headerSurah = surahs.firstOrNull { it.id == displaySurahId }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            if (!isFullScreen) {
                DhikriCompactTopBar(
                    title = headerSurah?.let { "سورة ${it.nameArabic}" } ?: "المصحف الشريف",
                    subtitle = "صفحة $currentPage / 604 • الجزء ${activeAyah?.juzNumber ?: 1} • الحزب ${activeAyah?.hizbNumber ?: 1}",
                    onBack = onBack,
                    actions = {
                        IconButton(onClick = { showThemePicker = true }) {
                            Icon(Icons.Default.Palette, contentDescription = "ألوان القراءة لراحة العين")
                        }
                        IconButton(onClick = { isFullScreen = true }) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "ملء الشاشة")
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (!isFullScreen) {
                Surface(color = palette.surface, tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (currentPage > 1) {
                                    pendingSurahId = 0
                                    pendingAyahNumber = 0
                                    selectedSurahOverride = 0
                                    hasScrolledToTarget = false
                                    currentPage--
                                }
                            },
                            enabled = currentPage > 1
                        ) { Text("الصفحة السابقة") }

                        Text("$currentPage / 604", fontWeight = FontWeight.Bold, color = palette.textColor)

                        Button(
                            onClick = {
                                if (currentPage < 604) {
                                    pendingSurahId = 0
                                    pendingAyahNumber = 0
                                    selectedSurahOverride = 0
                                    hasScrolledToTarget = false
                                    currentPage++
                                }
                            },
                            enabled = currentPage < 604
                        ) { Text("الصفحة التالية") }
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (!isFullScreen) {
                Surface(
                    color = palette.surface.copy(alpha = 0.92f),
                    border = BorderStroke(0.6.dp, palette.accentColor.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text("لون الصفحة:", fontSize = 11.sp, color = palette.textColor.copy(alpha = 0.72f))
                            ReadingThemes.forEach { theme ->
                                val isSel = theme.key == palette.key
                                Box(
                                    modifier = Modifier
                                        .size(if (isSel) 24.dp else 20.dp)
                                        .clip(CircleShape)
                                        .background(theme.background)
                                        .clickable { viewModel.setReadingTheme(theme.key) }
                                ) {
                                    Surface(
                                        modifier = Modifier.fillMaxSize(),
                                        shape = CircleShape,
                                        color = theme.background,
                                        border = BorderStroke(
                                            if (isSel) 2.2.dp else 1.dp,
                                            if (isSel) SoftGold else theme.dividerColor
                                        )
                                    ) {}
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                modifier = Modifier.clickable { viewModel.setMushafFontSize(settings.mushafFontSizeSp - 2f) },
                                shape = RoundedCornerShape(8.dp),
                                color = palette.accentColor.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, palette.accentColor.copy(alpha = 0.45f))
                            ) {
                                Text("أ-", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.accentColor, modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp))
                            }
                            Surface(
                                modifier = Modifier.clickable { viewModel.setMushafFontSize(settings.mushafFontSizeSp + 2f) },
                                shape = RoundedCornerShape(8.dp),
                                color = palette.accentColor.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, palette.accentColor.copy(alpha = 0.45f))
                            ) {
                                Text("أ+", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.accentColor, modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp))
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = if (isFullScreen) 8.dp else 12.dp, vertical = if (isFullScreen) 8.dp else 10.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(18.dp),
                    color = palette.background,
                    border = BorderStroke(1.5.dp, SoftGold.copy(alpha = 0.65f))
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                items(ayahs, key = { it.id }) { ayah ->
                    val surah = surahs.firstOrNull { it.id == ayah.surahId }
                    if (ayah.ayahNumber == 1 && surah != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = palette.surface),
                            border = BorderStroke(1.dp, palette.accentColor.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("سورة ${surah.nameArabic}", style = MaterialTheme.typography.titleLarge, color = palette.accentColor)
                                Text(
                                    "${surah.revelationType} • ${surah.ayahCount} آية",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textColor.copy(alpha = 0.75f)
                                )
                            }
                        }
                        if (ayah.surahId != 1 && ayah.surahId != 9) {
                            Text(
                                text = "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ",
                                fontFamily = HafsFontFamily,
                                fontSize = (settings.mushafFontSizeSp - 2f).sp,
                                color = palette.accentColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            )
                        }
                    }

                    val isFav = favoriteAyahs.any { it.ayahId == ayah.id }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedAyah = ayah }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "${ayah.textHafsV20} ﴿${ayah.ayahNumber}﴾" + if (ayah.isSajdah == 1) " ۩" else "",
                            fontFamily = HafsFontFamily,
                            fontSize = settings.mushafFontSizeSp.sp,
                            lineHeight = (settings.mushafFontSizeSp * 1.9f).sp,
                            color = palette.textColor,
                            textAlign = TextAlign.Justify,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (isFav || ayah.isSajdah == 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (ayah.isSajdah == 1) {
                                    Text("۩ موضع سجدة", style = MaterialTheme.typography.labelMedium, color = palette.accentColor)
                                }
                                if (isFav) {
                                    Text("★ في المفضلة", style = MaterialTheme.typography.labelMedium, color = palette.accentColor)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = palette.dividerColor.copy(alpha = 0.55f))
                }
            }

                    }

                if (isFullScreen) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(10.dp)
                            .clickable { isFullScreen = false },
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldDark.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.FullscreenExit, contentDescription = "إظهار الأشرطة", tint = SoftGold, modifier = Modifier.size(16.dp))
                            Text("إظهار الأشرطة", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showThemePicker) {
        ModalBottomSheet(onDismissRequest = { showThemePicker = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("اختر لون القراءة لراحة العين", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                ReadingThemes.forEach { theme ->
                    val isSelected = theme.key == palette.key
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            viewModel.setReadingTheme(theme.key)
                            showThemePicker = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = theme.background),
                        border = BorderStroke(if (isSelected) 2.5.dp else 1.dp, if (isSelected) theme.accentColor else theme.dividerColor)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.size(22.dp).clip(CircleShape).background(theme.accentColor))
                                Text(theme.labelArabic, color = theme.textColor, fontWeight = FontWeight.Bold)
                            }
                            if (isSelected) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = theme.accentColor)
                        }
                    }
                }
            }
        }
    }

    selectedAyah?.let { ayah ->
        val surahName = surahs.firstOrNull { it.id == ayah.surahId }?.nameArabic ?: ""
        val isFav = favoriteAyahs.any { it.ayahId == ayah.id }

        ModalBottomSheet(
            onDismissRequest = {
                stopAllAudio()
                selectedAyah = null
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("سورة $surahName — آية ${ayah.ayahNumber}", style = MaterialTheme.typography.titleLarge, color = SoftGold)
                Text(ayah.textHafsV20, fontFamily = HafsFontFamily, fontSize = 22.sp, lineHeight = 38.sp)

                // Open Dedicated Ayah Player Button
                Button(
                    onClick = {
                        showAyahPlayer = true
                        playAyahPronunciation(ayah.surahId, ayah.ayahNumber, ayah.id)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark, contentColor = SoftGold)
                ) {
                    Icon(Icons.Default.PlayCircleFilled, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("فتح مشغل الآية والاستماع", fontWeight = FontWeight.Bold)
                }

                audioStatusText?.let { msg ->
                    Text(msg, fontSize = 12.sp, color = SoftGold, fontWeight = FontWeight.SemiBold)
                }

                // Sleek Icon + 1-Line Label Quick Actions Row (zero broken Arabic text)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AyahActionChip(
                        icon = Icons.Default.BookmarkAdd,
                        label = "علامة",
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.addBookmark(ayah.surahId, ayah.ayahNumber, currentPage, "سورة $surahName (آية ${ayah.ayahNumber})") }
                    )
                    AyahActionChip(
                        icon = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        label = if (isFav) "محفوظة" else "مفضلة",
                        highlighted = isFav,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.toggleFavoriteAyah(ayah, isFav) }
                    )
                    AyahActionChip(
                        icon = Icons.Default.ContentCopy,
                        label = "نسخ",
                        modifier = Modifier.weight(1f),
                        onClick = { clipboard.setText(AnnotatedString("${ayah.textHafsV20} [سورة $surahName: ${ayah.ayahNumber}]")) }
                    )
                    AyahActionChip(
                        icon = Icons.Default.Image,
                        label = "صورة",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            AyahImageShareHelper.shareAyahAsImage(
                                context = context,
                                surahName = surahName,
                                ayahNumber = ayah.ayahNumber,
                                ayahText = ayah.textHafsV20
                            )
                        }
                    )
                    AyahActionChip(
                        icon = Icons.Default.Share,
                        label = "نص",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "﴿${ayah.textHafsV20}﴾ [سورة $surahName: ${ayah.ayahNumber}]\nعبر تطبيق ذِكري")
                            }
                            context.startActivity(Intent.createChooser(share, "مشاركة الآية"))
                        }
                    )
                }

                HorizontalDivider()

                if (selectedTafsirEntries.isEmpty()) {
                    Text("التفسير غير محمّل لهذه الآية. يمكنك تنزيله من مركز التنزيلات.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        stopAllAudio()
                        selectedAyah = null
                        onOpenDownloads()
                    }) { Text("فتح مركز التنزيلات") }
                } else {
                    selectedTafsirEntries.forEach { entry ->
                        val label = when (entry.bookKey) {
                            "arabic_moyassar" -> "التفسير الميسر"
                            "arabic_seraj" -> "معاني الكلمات (السراج)"
                            "arabic_mokhtasar" -> "المختصر في التفسير"
                            else -> entry.bookKey
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(0.8.dp, SoftGold.copy(alpha = 0.3f))
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, fontWeight = FontWeight.Bold, color = SoftGold)
                                    IconButton(onClick = { speakArabicMeaning(entry.textContent) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.RecordVoiceOver, contentDescription = "نطق الشرح", tint = SoftGold, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(entry.textContent, lineHeight = 24.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    val currentPlayerAyah = selectedAyah
    if (showAyahPlayer && currentPlayerAyah != null) {
        val playerAyah = currentPlayerAyah
        val playerSurah = surahs.firstOrNull { it.id == playerAyah.surahId }
        val playerSurahName = playerSurah?.nameArabic ?: ""
        val totalAyahsInSurah = playerSurah?.ayahCount ?: 0
        val idxInPage = ayahs.indexOfFirst { it.id == playerAyah.id }
        val canGoPrev = idxInPage > 0 || currentPage > 1
        val canGoNext = (idxInPage >= 0 && idxInPage < ayahs.lastIndex) || currentPage < 604
        val repeatLabel = when (repeatMode) {
            1 -> "مرة"
            2 -> "3 مرات"
            3 -> "مستمر ∞"
            else -> "إيقاف"
        }

        Dialog(
            onDismissRequest = {
                stopAllAudio()
                showAyahPlayer = false
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = EmeraldDark
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مشغل الآية — سورة $playerSurahName",
                                color = SoftGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = (ayahReciters.firstOrNull { it.id == selectedReciterId } ?: ayahReciters.first()).nameArabic,
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SoftGold.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = if (totalAyahsInSurah > 0) "آية ${playerAyah.ayahNumber} / $totalAyahsInSurah" else "آية ${playerAyah.ayahNumber}",
                                color = SoftGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                stopAllAudio()
                                showAyahPlayer = false
                            }
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق المشغل", tint = Color.White)
                        }
                    }

                    // Center Ayah Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 18.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF122B4F),
                        border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "﴿ الآية ${playerAyah.ayahNumber} ﴾",
                                color = SoftGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = playerAyah.textHafsV20,
                                fontFamily = HafsFontFamily,
                                fontSize = 25.sp,
                                lineHeight = 44.sp,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Status + Controls
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ayahReciters.forEach { rec ->
                                val isSel = rec.id == selectedReciterId
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (selectedReciterId != rec.id) {
                                                selectedReciterId = rec.id
                                                playAyahPronunciation(playerAyah.surahId, playerAyah.ayahNumber, playerAyah.id)
                                            }
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSel) SoftGold else Color(0xFF193764),
                                    border = BorderStroke(1.dp, if (isSel) SoftGold else SoftGold.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = rec.shortLabel,
                                        color = if (isSel) EmeraldDark else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(if (isPlayingAyahAudio) Color(0xFF34D399) else SoftGold)
                                    )
                                    Text(
                                        text = audioStatusText ?: "جاهز للتشغيل",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "التكرار: $repeatLabel",
                                    color = SoftGold,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF122B4F),
                            border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        FilledTonalIconButton(
                                            onClick = { movePlayerAyah(-1) },
                                            enabled = canGoPrev,
                                            modifier = Modifier.size(54.dp),
                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = Color(0xFF193764),
                                                contentColor = Color.White
                                            )
                                        ) {
                                            Icon(Icons.Default.SkipPrevious, contentDescription = "الآية السابقة", modifier = Modifier.size(28.dp))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text("السابقة", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                    }

                                    FilledIconButton(
                                        onClick = { togglePlayPause(playerAyah) },
                                        modifier = Modifier.size(72.dp),
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = SoftGold,
                                            contentColor = EmeraldDark
                                        )
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingAyahAudio) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isPlayingAyahAudio) "إيقاف مؤقت" else "تشغيل",
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        FilledTonalIconButton(
                                            onClick = { movePlayerAyah(1) },
                                            enabled = canGoNext,
                                            modifier = Modifier.size(54.dp),
                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = Color(0xFF193764),
                                                contentColor = Color.White
                                            )
                                        ) {
                                            Icon(Icons.Default.SkipNext, contentDescription = "الآية التالية", modifier = Modifier.size(28.dp))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text("التالية", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            repeatMode = (repeatMode + 1) % 4
                                            remainingRepeats = repeatCountForMode(repeatMode)
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (repeatMode != 0) SoftGold.copy(alpha = 0.2f) else Color(0xFF193764),
                                            contentColor = if (repeatMode != 0) SoftGold else Color.White
                                        ),
                                        border = BorderStroke(1.dp, if (repeatMode != 0) SoftGold else SoftGold.copy(alpha = 0.35f))
                                    ) {
                                        Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تكرار: $repeatLabel", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            stopAllAudio(clearStatus = false)
                                            audioStatusText = "تم الإيقاف"
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color(0xFF3B1D2A),
                                            contentColor = Color(0xFFFCA5A5)
                                        ),
                                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f))
                                    ) {
                                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("إيقاف", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        AyahImageShareHelper.shareAyahAsImage(
                                            context = context,
                                            surahName = playerSurahName,
                                            ayahNumber = playerAyah.ayahNumber,
                                            ayahText = playerAyah.textHafsV20
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = SoftGold.copy(alpha = 0.14f),
                                        contentColor = SoftGold
                                    ),
                                    border = BorderStroke(1.dp, SoftGold.copy(alpha = 0.6f))
                                ) {
                                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("مشاركة الآية كصورة", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AyahActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) SoftGold.copy(alpha = 0.22f) else EmeraldDark.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (highlighted) SoftGold else SoftGold.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = SoftGold, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
