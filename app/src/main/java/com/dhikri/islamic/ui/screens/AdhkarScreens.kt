package com.dhikri.islamic.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhikri.islamic.ui.components.DhikriCompactTopBar
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.EmeraldPrimary
import com.dhikri.islamic.ui.theme.SoftGold
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

private data class DisplayDhikrCard(
    val uniqueKey: String,
    val dbItemId: Int,
    val titleBadge: String? = null,
    val textArabic: String,
    val repeatCount: Int,
    val sourceReference: String,
    val isFavorite: Int
)

private data class AdhkarGroupFilter(
    val key: String,
    val label: String
)

private val adhkarGroupFilters = listOf(
    AdhkarGroupFilter("all", "الكل"),
    AdhkarGroupFilter("sleep", "النوم والاستيقاظ"),
    AdhkarGroupFilter("prayer", "الصلاة والمسجد"),
    AdhkarGroupFilter("quranic_duas", "الأدعية القرآنية"),
    AdhkarGroupFilter("home", "المنزل واللباس"),
    AdhkarGroupFilter("food", "الطعام والصيام"),
    AdhkarGroupFilter("travel", "السفر"),
    AdhkarGroupFilter("ruqyah", "الرقية والكرب"),
    AdhkarGroupFilter("hajj", "الحج والعمرة"),
    AdhkarGroupFilter("daily", "آداب وحياة")
)

private val adhkarTitleFixes = mapOf(
    2 to "دعاء لبس الثوب",
    3 to "دعاء لبس الثوب الجديد",
    4 to "الدعاء لمن لبس ثوباً جديداً",
    15 to "أذكار الأذان",
    24 to "الدعاء بعد التشهد الأخير قبل السلام",
    46 to "الدعاء حينما يقع ما لا يرضاه أو غُلب على أمره",
    47 to "تهنئة المولود له وجوابه",
    84 to "ما يقال في المجلس",
    85 to "كفارة المجلس",
    99 to "الدعاء إذا تعثّر المركوب",
    104 to "الدعاء إذا نزل منزلاً في سفر أو غيره",
    107 to "فضل الصلاة على النبي صلى الله عليه وسلم",
    110 to "الدعاء عند سماع صياح الديك ونهيق الحمار",
    115 to "كيف يلبي المحرم في الحج أو العمرة",
    129 to "الاستغفار والتوبة",
    130 to "فضل التسبيح والتحميد والتهليل والتكبير"
)

private val adhkarPriorityOrder = listOf(28, 1, 25, 10, 11, 12, 13, 14, 15, 8, 9, 69, 70, 96, 95, 34, 35, 201, 202)

private fun cleanCategoryTitle(id: Int, raw: String): String = adhkarTitleFixes[id] ?: raw.trim()

private fun resolvedAdhkarGroup(id: Int, dbGroup: String): String = when (id) {
    27 -> "morning"
    1, 28, 29, 30, 31 -> "sleep"
    8, 9, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 32, 33, 42, 55, 56, 107 -> "prayer"
    2, 3, 4, 5, 6, 7, 10, 11 -> "home"
    68, 69, 70, 71, 72, 73, 74, 75, 76 -> "food"
    95, 96, 97, 98, 99, 100, 101, 102, 103, 104, 105 -> "travel"
    34, 35, 40, 45, 48, 50, 51, 124, 125, 126 -> "ruqyah"
    115, 116, 117, 118, 119, 120, 121 -> "hajj"
    201, 202 -> "quranic_duas"
    else -> if (dbGroup in listOf("sleep", "prayer", "home", "food", "travel", "ruqyah", "hajj", "quranic_duas")) dbGroup else "daily"
}

private fun groupLabelArabic(groupKey: String): String = when (groupKey) {
    "sleep" -> "النوم والاستيقاظ"
    "prayer" -> "الصلاة والمسجد"
    "quranic_duas" -> "الأدعية القرآنية"
    "home" -> "المنزل واللباس"
    "food" -> "الطعام والصيام"
    "travel" -> "السفر"
    "ruqyah" -> "الرقية والكرب"
    "hajj" -> "الحج والعمرة"
    else -> "آداب وحياة"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdhkarListScreen(
    viewModel: DhikriViewModel,
    onOpenCategory: (Int, String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val categories by viewModel.adhkarCategories.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var activeGroup by remember { mutableStateOf("all") }

    val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val suggestionTitle = when {
        currentHour in 4..11 -> "اقتراح الآن: أذكار الصباح"
        currentHour >= 22 || currentHour < 4 -> "اقتراح الآن: أذكار النوم"
        else -> "اقتراح الآن: أذكار المساء"
    }
    val suggestionSubtitle = when {
        currentHour in 4..11 -> "ابدأ يومك بحفظ الله وطمأنينة القلب"
        currentHour >= 22 || currentHour < 4 -> "نم على ذكر الله وسكينته"
        else -> "الوقت مناسب لتحصين نفسك بذكر الله"
    }

    val filteredCategories = remember(categories, searchQuery, activeGroup) {
        val q = searchQuery.trim()
        categories
            .filterNot { it.id == 27 }
            .filter { cat ->
                val grp = resolvedAdhkarGroup(cat.id, cat.groupKey)
                val cleanTitle = cleanCategoryTitle(cat.id, cat.titleArabic)
                val matchGroup = activeGroup == "all" || grp == activeGroup
                val matchQuery = q.isBlank() ||
                    cleanTitle.contains(q, ignoreCase = true) ||
                    cat.titleArabic.contains(q, ignoreCase = true) ||
                    groupLabelArabic(grp).contains(q, ignoreCase = true)
                matchGroup && matchQuery
            }
            .sortedBy { cat ->
                val prio = adhkarPriorityOrder.indexOf(cat.id)
                if (prio >= 0) prio else 100 + cat.id
            }
    }

    Scaffold(
        topBar = {
            DhikriCompactTopBar(
                title = "الأذكار وحصن المسلم",
                subtitle = "مرتّبة حسب أبواب حصن المسلم — دون إنترنت",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Time-Smart Suggestion Banner
            if (searchQuery.isBlank() && activeGroup == "all") {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                when {
                                    currentHour in 4..11 -> onOpenCategory(27, "morning")
                                    currentHour >= 22 || currentHour < 4 -> onOpenCategory(28, "all")
                                    else -> onOpenCategory(27, "evening")
                                }
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = EmeraldDark,
                        border = BorderStroke(1.2.dp, SoftGold)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(SoftGold)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = suggestionTitle,
                                    color = SoftGold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                                Text(
                                    text = suggestionSubtitle,
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.5.sp
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SoftGold
                            ) {
                                Text(
                                    text = "ابدأ",
                                    color = EmeraldDark,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // 2. Compact Side-by-Side Morning & Evening Hero Cards
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CompactPinnedBanner(
                            modifier = Modifier.weight(1f),
                            title = "أذكار الصباح",
                            subtitle = "بداية يومك بحفظ الله",
                            icon = Icons.Default.WbSunny,
                            gradient = listOf(Color(0xFFE09F3E), Color(0xFFB56E18)),
                            iconTint = Color(0xFFFFF7D6),
                            onClick = { onOpenCategory(27, "morning") }
                        )
                        CompactPinnedBanner(
                            modifier = Modifier.weight(1f),
                            title = "أذكار المساء",
                            subtitle = "طمأنينة وحصن للمساء",
                            icon = Icons.Default.NightsStay,
                            gradient = listOf(Color(0xFF1A3C6E), EmeraldDark),
                            iconTint = SoftGold,
                            onClick = { onOpenCategory(27, "evening") }
                        )
                    }
                }
            }

            // 3. Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث في أبواب حصن المسلم والأدعية...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "مسح")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 4. Horizontal Quick Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(adhkarGroupFilters, key = { it.key }) { filter ->
                        val selected = activeGroup == filter.key
                        Surface(
                            modifier = Modifier.clickable { activeGroup = filter.key },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) SoftGold else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (selected) SoftGold else SoftGold.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = filter.label,
                                color = if (selected) EmeraldDark else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // 5. Most-Used Daily 2x2 Quick Grid
            if (searchQuery.isBlank() && activeGroup == "all") {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "الأكثر استخداماً يومياً",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SoftGold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickAdhkarTile(
                                modifier = Modifier.weight(1f),
                                title = "أذكار النوم",
                                subtitle = "قبل النوم",
                                icon = Icons.Default.Bedtime,
                                onClick = { onOpenCategory(28, "all") }
                            )
                            QuickAdhkarTile(
                                modifier = Modifier.weight(1f),
                                title = "بعد الصلاة",
                                subtitle = "عقب الفرائض",
                                icon = Icons.Default.Mosque,
                                onClick = { onOpenCategory(25, "all") }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickAdhkarTile(
                                modifier = Modifier.weight(1f),
                                title = "الاستيقاظ",
                                subtitle = "بداية اليوم",
                                icon = Icons.Default.WbTwilight,
                                onClick = { onOpenCategory(1, "all") }
                            )
                            QuickAdhkarTile(
                                modifier = Modifier.weight(1f),
                                title = "الهمّ والحزن",
                                subtitle = "تفريج الكرب",
                                icon = Icons.Default.VolunteerActivism,
                                onClick = { onOpenCategory(34, "all") }
                            )
                        }
                    }
                }
            }

            // 6. Section Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeGroup == "all") "جميع أبواب حصن المسلم" else groupLabelArabic(activeGroup),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${filteredCategories.size} باب",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SoftGold
                    )
                }
            }

            // 7. Categorized Clean List
            if (filteredCategories.isEmpty()) {
                item {
                    Text(
                        text = "لا توجد أبواب مطابقة لبحثك.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                items(filteredCategories, key = { it.id }) { cat ->
                    val cleanTitle = cleanCategoryTitle(cat.id, cat.titleArabic)
                    val grpKey = resolvedAdhkarGroup(cat.id, cat.groupKey)
                    val grpLabel = groupLabelArabic(grpKey)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenCategory(cat.id, "all") },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.8.dp, SoftGold.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldDark),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = categoryIconFor(cleanTitle, grpKey),
                                    contentDescription = null,
                                    tint = SoftGold,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = cleanTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = grpLabel,
                                    fontSize = 11.sp,
                                    color = SoftGold.copy(alpha = 0.85f)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronLeft,
                                contentDescription = null,
                                tint = SoftGold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactPinnedBanner(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    iconTint: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .shadow(5.dp, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, SoftGold.copy(alpha = 0.7f)),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(gradient))
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(23.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickAdhkarTile(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(15.dp),
        color = EmeraldDark.copy(alpha = 0.85f),
        border = BorderStroke(0.9.dp, SoftGold.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SoftGold.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = SoftGold,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 10.5.sp,
                    maxLines = 1
                )
            }
        }
    }
}

private fun categoryIconFor(title: String, groupKey: String): ImageVector = when {
    groupKey == "sleep" || title.contains("النوم") || title.contains("الاستيقاظ") -> Icons.Default.Bedtime
    groupKey == "prayer" || title.contains("المسجد") || title.contains("الصلاة") || title.contains("الأذان") -> Icons.Default.Mosque
    groupKey == "travel" || title.contains("السفر") || title.contains("الركوب") -> Icons.Default.FlightTakeoff
    groupKey == "food" || title.contains("الطعام") || title.contains("الصائم") -> Icons.Default.Restaurant
    groupKey == "home" || title.contains("المنزل") || title.contains("الثوب") -> Icons.Default.Home
    groupKey == "hajj" -> Icons.Default.Explore
    groupKey == "quranic_duas" -> Icons.Default.MenuBook
    groupKey == "ruqyah" -> Icons.Default.Shield
    else -> Icons.Default.VolunteerActivism
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdhkarDetailScreen(
    categoryId: Int,
    mode: String = "all",
    viewModel: DhikriViewModel,
    onBack: () -> Unit
) {
    val categories by viewModel.adhkarCategories.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val rawItems by viewModel.observeAdhkarItems(categoryId).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    // Filter Morning/Evening & split combined Mu'awwidhat (Al-Ikhlas, Al-Falaq, An-Nas) into 3 separate cards
    val displayCards = remember(rawItems, categoryId, mode) {
        val filtered = if (categoryId == 27 && mode == "morning") {
            rawItems.filterNot { it.textArabic.contains("إذا أمسى)") || it.textArabic.contains("إذا أمسى).") }
        } else if (categoryId == 27 && mode == "evening") {
            rawItems.filterNot { it.textArabic.contains("إذا أصبحَ") || it.textArabic.contains("إذا أصبح)") }
        } else {
            rawItems
        }

        buildList {
            filtered.forEach { item ->
                val cleaned = if (categoryId == 27 && mode == "morning") {
                    item.textArabic.replace(Regex("""\[\s*و?إذا أمسى.*?\]"""), "").trim()
                } else {
                    item.textArabic
                }

                // Detect combined 3 Quls (Al-Ikhlas + Al-Falaq + An-Nas) and split into 3 individual cards
                val hasIkhlas = cleaned.contains("قُلْ هُوَ") || cleaned.contains("قل هو")
                val hasFalaq = cleaned.contains("بِرَبِّ الْفَلَقِ") || cleaned.contains("بِرَبِّ الْفَلَقِ") || cleaned.contains("الفلق")
                val hasNas = cleaned.contains("بِرَبِّ النَّاسِ") || cleaned.contains("بِرَبِّ النَّاسِ") || cleaned.contains("الناس")

                if (hasIkhlas && hasFalaq && hasNas) {
                    val parts = cleaned.split(Regex("""(?=بسم الله الرحمن الرحيم)"""))
                        .map { it.trim().replace(Regex("""\(ثلاث\s+مر[ّٰ]?اتٍ?\)\.?"""), "").trim() }
                        .filter { it.isNotBlank() }

                    if (parts.size == 3) {
                        val surahLabels = listOf("سورة الإخلاص", "سورة الفلق", "سورة الناس")
                        parts.forEachIndexed { idx, surahText ->
                            add(
                                DisplayDhikrCard(
                                    uniqueKey = "${item.id}_qul_$idx",
                                    dbItemId = item.id,
                                    titleBadge = surahLabels[idx],
                                    textArabic = surahText,
                                    repeatCount = item.repeatCount.coerceAtLeast(3),
                                    sourceReference = item.sourceReference,
                                    isFavorite = item.isFavorite
                                )
                            )
                        }
                    } else {
                        add(
                            DisplayDhikrCard(
                                uniqueKey = "${item.id}",
                                dbItemId = item.id,
                                textArabic = cleaned,
                                repeatCount = item.repeatCount,
                                sourceReference = item.sourceReference,
                                isFavorite = item.isFavorite
                            )
                        )
                    }
                } else {
                    add(
                        DisplayDhikrCard(
                            uniqueKey = "${item.id}",
                            dbItemId = item.id,
                            textArabic = cleaned,
                            repeatCount = item.repeatCount,
                            sourceReference = item.sourceReference,
                            isFavorite = item.isFavorite
                        )
                    )
                }
            }
        }.let { cards ->
            if (categoryId == 27 && mode == "morning") {
                val subhanIdx = cards.indexOfFirst { c ->
                    val plain = c.textArabic.replace(Regex("[\u064B-\u065F\u0670]"), "")
                    plain.contains("سبحان الله وبحمده") && plain.length < 120
                }
                if (subhanIdx != -1) {
                    cards.take(subhanIdx + 1)
                } else {
                    cards + DisplayDhikrCard(
                        uniqueKey = "morning_subhanallah_end",
                        dbItemId = 999100,
                        textArabic = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ.",
                        repeatCount = 100,
                        sourceReference = "من قالها حين يصبح وحين يمسي مائة مرة لم يأتِ أحدٌ يوم القيامة بأفضل مما جاء به — رواه مسلم",
                        isFavorite = 0
                    )
                }
            } else {
                cards
            }
        }
    }

    val screenTitle = when {
        categoryId == 27 && mode == "morning" -> "أذكار الصباح"
        categoryId == 27 && mode == "evening" -> "أذكار المساء"
        else -> categories.firstOrNull { it.id == categoryId }?.titleArabic ?: "الأذكار"
    }

    val progressMap = remember { mutableStateMapOf<String, Int>() }
    val hiddenMap = remember { mutableStateMapOf<String, Boolean>() }
    var adhkarFontSizeSp by remember { mutableFloatStateOf(20f) }
    var isFullScreen by remember { mutableStateOf(false) }

    val completedCount = displayCards.count { (progressMap[it.uniqueKey] ?: 0) >= it.repeatCount }
    val allCompleted = displayCards.isNotEmpty() && displayCards.all { hiddenMap[it.uniqueKey] == true }
    val context = LocalContext.current
    val currentView = LocalView.current

    DisposableEffect(currentView) {
        currentView.keepScreenOn = true
        onDispose { currentView.keepScreenOn = false }
    }
    BackHandler(enabled = isFullScreen) { isFullScreen = false }

    fun vibrateDhikr(completed: Boolean) {
        if (!settings.vibrationEnabled) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val ms = if (completed) 55L else 22L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        }
    }

    fun handleCardTap(card: DisplayDhikrCard) {
        val currentTapped = progressMap[card.uniqueKey] ?: 0
        if (currentTapped >= card.repeatCount) return
        val nextTapped = currentTapped + 1
        val isDone = nextTapped >= card.repeatCount
        vibrateDhikr(isDone)
        progressMap[card.uniqueKey] = nextTapped
        if (isDone) {
            scope.launch {
                delay(130)
                hiddenMap[card.uniqueKey] = true
            }
        }
    }

    Scaffold(
        topBar = {
            if (!isFullScreen) {
                DhikriCompactTopBar(
                    title = screenTitle,
                    subtitle = if (displayCards.isNotEmpty()) "المتبقي ${displayCards.size - completedCount} من ${displayCards.size}" else null,
                    onBack = onBack,
                    actions = {
                        IconButton(onClick = { adhkarFontSizeSp = (adhkarFontSizeSp - 2f).coerceAtLeast(15f) }) {
                            Icon(Icons.Default.TextDecrease, contentDescription = "تصغير الخط")
                        }
                        IconButton(onClick = { adhkarFontSizeSp = (adhkarFontSizeSp + 2f).coerceAtMost(34f) }) {
                            Icon(Icons.Default.TextIncrease, contentDescription = "تكبير الخط")
                        }
                        IconButton(onClick = {
                            progressMap.clear()
                            hiddenMap.clear()
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "إعادة التصفير")
                        }
                        IconButton(onClick = { isFullScreen = true }) {
                            Icon(Icons.Default.Fullscreen, contentDescription = "ملء الشاشة")
                        }
                    }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(Modifier.fillMaxSize()) {
                if (displayCards.isNotEmpty() && !isFullScreen) {
                    LinearProgressIndicator(
                        progress = { completedCount.toFloat() / displayCards.size.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                        color = SoftGold,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                if (allCompleted) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = EmeraldDark,
                            border = BorderStroke(1.5.dp, SoftGold),
                            shadowElevation = 8.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = SoftGold,
                                    modifier = Modifier.size(64.dp)
                                )
                                Text(
                                    text = "تقبّل الله ذكرك!",
                                    color = SoftGold,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "أتممت جميع $screenTitle بنجاح.",
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                Button(
                                    onClick = {
                                        progressMap.clear()
                                        hiddenMap.clear()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SoftGold,
                                        contentColor = Color(0xFF1F1604)
                                    )
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إعادة القراءة من البداية", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)
                    ) {
                        items(displayCards, key = { it.uniqueKey }) { card ->
                            val tapped = progressMap[card.uniqueKey] ?: 0
                            val remaining = (card.repeatCount - tapped).coerceAtLeast(0)
                            val isVisible = hiddenMap[card.uniqueKey] != true

                            // Silky-smooth disappear motion + upward placement animation for remaining cards
                            androidx.compose.animation.AnimatedVisibility(
                                modifier = Modifier.animateItem(),
                                    visible = isVisible,
                                    exit = slideOutHorizontally(
                                        targetOffsetX = { -it },
                                        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                                    ) + scaleOut(
                                        targetScale = 0.92f,
                                        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                                    ) + fadeOut(
                                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                                    ) + shrinkVertically(
                                        shrinkTowards = Alignment.Top,
                                        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
                                    )
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 14.dp)
                                            .shadow(4.dp, RoundedCornerShape(20.dp))
                                            .clickable { handleCardTap(card) },
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            if (remaining == 0) 1.5.dp else 1.dp,
                                            if (remaining == 0) Color(0xFF4ADE80) else SoftGold.copy(alpha = 0.45f)
                                        )
                                    ) {
                                        Column(Modifier.fillMaxWidth()) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                card.titleBadge?.let { badge ->
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = SoftGold.copy(alpha = 0.18f),
                                                        border = BorderStroke(0.8.dp, SoftGold.copy(alpha = 0.65f))
                                                    ) {
                                                        Text(
                                                            text = badge,
                                                            color = SoftGold,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 13.sp,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = card.textArabic,
                                                    fontSize = adhkarFontSizeSp.sp,
                                                    lineHeight = (adhkarFontSizeSp * 1.75f).sp,
                                                    textAlign = TextAlign.Center,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                if (card.sourceReference.isNotBlank()) {
                                                    Text(
                                                        text = card.sourceReference,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            listOf(Color(0xFF163A69), EmeraldDark)
                                                        )
                                                    )
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable { handleCardTap(card) }
                                                ) {
                                                    Text(
                                                        text = "التكرار",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape)
                                                            .background(if (remaining == 0) Color(0xFF4ADE80) else SoftGold),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (remaining == 0) {
                                                            Icon(
                                                                Icons.Default.Check,
                                                                contentDescription = "مكتمل",
                                                                tint = Color(0xFF062814),
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        } else {
                                                            Text(
                                                                text = "$remaining",
                                                                color = Color(0xFF1F1604),
                                                                fontWeight = FontWeight.ExtraBold,
                                                                fontSize = 15.sp
                                                            )
                                                        }
                                                    }
                                                }

                                                Box(
                                                    modifier = Modifier
                                                        .width(1.dp)
                                                        .height(24.dp)
                                                        .background(Color.White.copy(alpha = 0.25f))
                                                )

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.padding(start = 10.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .clickable {
                                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                                    type = "text/plain"
                                                                    putExtra(
                                                                        Intent.EXTRA_TEXT,
                                                                        "${card.textArabic}\n\nالمصدر: ${card.sourceReference}\nعبر تطبيق ذِكري"
                                                                    )
                                                                }
                                                                context.startActivity(Intent.createChooser(shareIntent, "مشاركة الذكر"))
                                                            }
                                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Text(
                                                            text = "مشاركة",
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 14.sp
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Default.Share,
                                                            contentDescription = "مشاركة",
                                                            tint = SoftGold,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { viewModel.toggleAdhkarFavorite(card.dbItemId, card.isFavorite == 0) },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (card.isFavorite == 1) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                            contentDescription = "مفضلة",
                                                            tint = if (card.isFavorite == 1) SoftGold else Color.White.copy(alpha = 0.8f),
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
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
                        Icon(
                            Icons.Default.FullscreenExit,
                            contentDescription = "إظهار الأشرطة",
                            tint = SoftGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("إظهار الأشرطة", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
