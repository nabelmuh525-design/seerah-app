package com.dhikri.islamic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.SoftGold
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranIndexScreen(
    viewModel: DhikriViewModel,
    onOpenPage: (Int, Int, Int) -> Unit,
    onOpenSearch: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val surahs by viewModel.surahs.collectAsState()
    val juzs by viewModel.juzs.collectAsState()
    val hizbs by viewModel.hizbQuarters.collectAsState()
    val sajdahs by viewModel.sajdahs.collectAsState()
    val lastRead by viewModel.lastRead.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpInput by remember { mutableStateOf("") }
    var surahFilter by remember { mutableStateOf("") }

    val tabTitles = listOf("السور (114)", "الأجزاء (30)", "الأحزاب", "السجدات")
    val filteredSurahs = remember(surahs, surahFilter) {
        val q = surahFilter.trim()
        if (q.isBlank()) surahs
        else surahs.filter {
            it.nameArabic.contains(q, ignoreCase = true) ||
                it.id.toString() == q ||
                it.startPage.toString() == q
        }
    }

    BackHandler(enabled = showJumpDialog) { showJumpDialog = false }

    Scaffold(
        topBar = {
            DhikriCompactTopBar(
                title = "القرآن الكريم",
                subtitle = "114 سورة • 30 جزءاً • يعمل دون إنترنت",
                onBack = onBack,
                actions = {
                    TextButton(onClick = { showJumpDialog = true }) {
                        Text("انتقال لصفحة", color = SoftGold, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Default.Search, contentDescription = "بحث في آيات القرآن", tint = SoftGold)
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // Hero Last Read Banner
            lastRead?.let { lr ->
                val surahName = surahs.firstOrNull { it.id == lr.surahId }?.nameArabic ?: "الفاتحة"
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clickable { onOpenPage(lr.pageNumber, lr.surahId, lr.ayahNumber) },
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.2.dp, SoftGold.copy(alpha = 0.85f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(Color(0xFF1B4275), EmeraldDark)))
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(SoftGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = SoftGold, modifier = Modifier.size(22.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("آخر قراءة: سورة $surahName", color = SoftGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("الآية ${lr.ayahNumber} • صفحة ${lr.pageNumber} من 604", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = SoftGold) {
                            Text(
                                text = "تابع",
                                color = EmeraldDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Quick Surah Filter (shown on Surahs tab)
            if (selectedTab == 0) {
                OutlinedTextField(
                    value = surahFilter,
                    onValueChange = { surahFilter = it },
                    placeholder = { Text("ابحث باسم السورة أو رقم الصفحة...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SoftGold) },
                    trailingIcon = {
                        if (surahFilter.isNotBlank()) {
                            IconButton(onClick = { surahFilter = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "مسح")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp)
                )
            }

            // Sleek Pill Tabs
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tabTitles.indices.toList()) { idx ->
                    val active = selectedTab == idx
                    Surface(
                        modifier = Modifier.clickable { selectedTab = idx },
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) SoftGold else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (active) SoftGold else SoftGold.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = tabTitles[idx],
                            color = if (active) EmeraldDark else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            when (selectedTab) {
                0 -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredSurahs.isEmpty()) {
                        item {
                            Text(
                                text = "لا توجد سورة مطابقة لبحثك.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                            )
                        }
                    } else {
                        items(filteredSurahs, key = { it.id }) { surah ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenPage(surah.startPage, surah.id, 1) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.8.dp, SoftGold.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // Rotated Diamond Number Badge
                                    Box(
                                        modifier = Modifier.size(40.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .rotate(45f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(EmeraldDark)
                                                .padding(1.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .rotate(45f)
                                        ) {
                                            Surface(
                                                modifier = Modifier.fillMaxSize(),
                                                shape = RoundedCornerShape(8.dp),
                                                color = EmeraldDark,
                                                border = BorderStroke(1.2.dp, SoftGold)
                                            ) {}
                                        }
                                        Text(
                                            text = "${surah.id}",
                                            color = SoftGold,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp
                                        )
                                    }

                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "سورة ${surah.nameArabic}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = SoftGold.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = surah.revelationType,
                                                    color = SoftGold,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = "${surah.ayahCount} آية",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "ص ${surah.startPage}",
                                            color = SoftGold,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.5.sp
                                        )
                                        Text(
                                            text = "فتح",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(juzs, key = { it.juzNumber }) { juz ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPage(juz.startPage, juz.startSurahId, juz.startAyahNumber) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.8.dp, SoftGold.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("الجزء ${juz.juzNumber}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("صفحة ${juz.startPage}", color = SoftGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                2 -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(hizbs, key = { "${it.hizbNumber}_${it.quarterInHizb}" }) { q ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPage(q.startPage, q.startSurahId, q.startAyahNumber) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.8.dp, SoftGold.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("الحزب ${q.hizbNumber} — الربع ${q.quarterInHizb}", fontWeight = FontWeight.SemiBold)
                                Text("صفحة ${q.startPage}", color = SoftGold, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                3 -> LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sajdahs, key = { it.id }) { ayah ->
                        val sName = surahs.firstOrNull { it.id == ayah.surahId }?.nameArabic ?: ""
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPage(ayah.pageNumber, ayah.surahId, ayah.ayahNumber) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.8.dp, SoftGold.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("سورة $sName — آية ${ayah.ayahNumber} ۩", fontWeight = FontWeight.Bold)
                                Text("صفحة ${ayah.pageNumber}", color = SoftGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("الانتقال إلى صفحة (1 - 604)", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = jumpInput,
                    onValueChange = { jumpInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("رقم الصفحة") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val p = jumpInput.toIntOrNull()
                    if (p != null && p in 1..604) {
                        showJumpDialog = false
                        jumpInput = ""
                        onOpenPage(p, 0, 0)
                    }
                }) { Text("انتقال") }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) { Text("إلغاء") }
            }
        )
    }
}
