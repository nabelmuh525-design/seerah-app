package com.dhikri.islamic.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dhikri.islamic.BuildConfig
import com.dhikri.islamic.ui.theme.EmeraldDark
import com.dhikri.islamic.ui.theme.SoftGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

data class WhatsNewEntry(
    val title: String,
    val description: String,
    val icon: ImageVector = Icons.Default.CheckCircle,
    val badge: String? = null
)

object WhatsNewTracker {
    private const val PREFS_NAME = "dhikri_whats_new_prefs"
    private const val KEY_SEEN_VERSION = "last_seen_version_name"
    private const val KEY_DYNAMIC_VERSION = "dynamic_notes_version"
    private const val KEY_DYNAMIC_NOTES = "dynamic_notes_body"
    private const val RELEASE_TAG_API =
        "https://api.github.com/repos/nabelmuh525-design/dhikri-app/releases/tags/v"

    fun shouldShowForCurrentVersion(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val seen = prefs.getString(KEY_SEEN_VERSION, null)
        return seen != BuildConfig.VERSION_NAME
    }

    fun markCurrentVersionSeen(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SEEN_VERSION, BuildConfig.VERSION_NAME).apply()
    }

    fun saveReleaseNotes(context: Context, versionName: String, rawBody: String) {
        val cleanVer = versionName.trim().removePrefix("v")
        if (cleanVer.isBlank() || rawBody.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_DYNAMIC_VERSION, cleanVer)
            .putString(KEY_DYNAMIC_NOTES, rawBody)
            .apply()
    }

    fun parseBullets(rawBody: String): List<String> {
        return rawBody.lines()
            .map { it.trim() }
            .filter { it.startsWith("- ") || it.startsWith("* ") || it.startsWith("• ") }
            .map { it.drop(2).trim() }
            .filter {
                it.length >= 8 &&
                    !it.contains("التحديث التلقائي الموثّق") &&
                    !it.startsWith("SHA-256", ignoreCase = true) &&
                    !it.startsWith("http", ignoreCase = true)
            }
            .take(10)
    }

    fun highlightsForCurrentVersion(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedVer = prefs.getString(KEY_DYNAMIC_VERSION, null)
        val savedBody = prefs.getString(KEY_DYNAMIC_NOTES, null)
        if (savedVer == BuildConfig.VERSION_NAME && !savedBody.isNullOrBlank()) {
            val parsed = parseBullets(savedBody)
            if (parsed.isNotEmpty()) return parsed
        }
        return currentHighlights()
    }

    suspend fun fetchLiveHighlightsForVersion(
        context: Context,
        versionName: String = BuildConfig.VERSION_NAME
    ): List<String>? = withContext(Dispatchers.IO) {
        val cleanVer = versionName.trim().removePrefix("v")
        runCatching {
            val conn = (URL("$RELEASE_TAG_API$cleanVer").openConnection() as? HttpsURLConnection)
                ?: return@withContext null
            conn.apply {
                connectTimeout = 7_000
                readTimeout = 7_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "DHIKRI-Android/$cleanVer")
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val body = JSONObject(text).optString("body").trim()
            val parsed = parseBullets(body)
            if (parsed.isNotEmpty()) {
                saveReleaseNotes(context, cleanVer, body)
                parsed
            } else null
        }.getOrNull()
    }

    fun currentEntries(): List<WhatsNewEntry> = listOf(
        WhatsNewEntry(
            title = "تحسين نافذة «ما الجديد»",
            description = "عرض منظم ببطاقات واضحة تبرز أحدث التغييرات أولاً مع قسم اختياري للتحديثات السابقة.",
            icon = Icons.Default.AutoAwesome,
            badge = "جديد"
        ),
        WhatsNewEntry(
            title = "إعادة تصميم صفحات القرآن",
            description = "فهرس مطوّر ببطاقة آخر قراءة وبحث فوري، ومصحف بإطار ذهبي وشريط سريع للخط ولون الصفحة.",
            icon = Icons.Default.MenuBook,
            badge = "مُحسَّن"
        ),
        WhatsNewEntry(
            title = "تبويب الختمة وخطة الأسبوع",
            description = "تبويب مباشر للختمة في الشريط السفلي بدلاً من «آخر استماع» مع خطة 7 أيام ومتابعة التقدم.",
            icon = Icons.Default.AutoStories
        ),
        WhatsNewEntry(
            title = "استقرار وأمان أفضل",
            description = "إزالة تكرار أزرار الخط في المصحف وتحسين الأمان البرمجي في شاشة البودكاست.",
            icon = Icons.Default.Verified
        )
    )

    fun previousEntries(): List<WhatsNewEntry> = listOf(
        WhatsNewEntry(
            title = "أذكار حصن المسلم (134 باباً)",
            description = "إعادة ترتيب وتصميم صفحة الأذكار مع اقتراح ذكي حسب الوقت وفلاتر تصنيف سريعة.",
            icon = Icons.Default.VolunteerActivism
        ),
        WhatsNewEntry(
            title = "قراء متعددون ومشاركة الآيات",
            description = "التبديل بين 4 قراء داخل مشغل الآية ومشاركة الآية كصورة كحلية وذهبية بدقة عالية.",
            icon = Icons.Default.CheckCircle
        ),
        WhatsNewEntry(
            title = "أوفلاين وويدجت وتنبيهات",
            description = "تحميل جزء عمّ بالكامل، ويدجت الصلاة القادمة، وتنبيهات اختيارية للورد والكهف والملك.",
            icon = Icons.Default.CheckCircle
        ),
        WhatsNewEntry(
            title = "تسريع التحديث والمشغّل المصغّر",
            description = "تثبيت أسرع للتحديث مع إظهار سبب الخطأ، وسحب المشغّل المصغّر في الرئيسية لإيقافه.",
            icon = Icons.Default.CheckCircle
        )
    )

    fun currentHighlights(): List<String> =
        currentEntries().map { "${it.title}: ${it.description}" }
}

@Composable
fun WhatsNewDialog(
    version: String = BuildConfig.VERSION_NAME,
    highlights: List<String>? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var liveBullets by remember(version, highlights) {
        mutableStateOf(highlights)
    }
    var showPrevious by remember { mutableStateOf(false) }

    LaunchedEffect(version, highlights) {
        if (highlights == null) {
            val savedVer = context.getSharedPreferences("dhikri_whats_new_prefs", Context.MODE_PRIVATE)
                .getString("dynamic_notes_version", null)
            if (savedVer == version.trim().removePrefix("v")) {
                val cached = WhatsNewTracker.highlightsForCurrentVersion(context)
                if (cached != WhatsNewTracker.currentHighlights()) {
                    liveBullets = cached
                }
            }
            val live = WhatsNewTracker.fetchLiveHighlightsForVersion(context, version)
            if (!live.isNullOrEmpty()) {
                liveBullets = live
            }
        }
    }

    val latestEntries = remember { WhatsNewTracker.currentEntries() }
    val earlierEntries = remember { WhatsNewTracker.previousEntries() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF0B1F3B),
            border = BorderStroke(1.4.dp, SoftGold.copy(alpha = 0.75f)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header banner with Navy gradient & Gold version pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF14345E), Color(0xFF0B1F3B))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(SoftGold.copy(alpha = 0.16f))
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = SoftGold,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "ما الجديد في ذِكري",
                                    color = SoftGold,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = SoftGold.copy(alpha = 0.18f),
                                    border = BorderStroke(0.8.dp, SoftGold.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = "v$version",
                                        color = SoftGold,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "أحدث التحسينات والإضافات في هذا الإصدار",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                HorizontalDivider(color = SoftGold.copy(alpha = 0.22f))

                // Scrollable cards body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val customBullets = liveBullets
                    if (!customBullets.isNullOrEmpty()) {
                        customBullets.forEach { item ->
                            WhatsNewCard(
                                entry = WhatsNewEntry(
                                    title = item,
                                    description = "",
                                    icon = Icons.Default.CheckCircle
                                )
                            )
                        }
                    } else {
                        latestEntries.forEach { entry ->
                            WhatsNewCard(entry = entry)
                        }

                        // Collapsible earlier updates
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.04f),
                            border = BorderStroke(0.8.dp, SoftGold.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPrevious = !showPrevious }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "تحديثات سابقة مميزة (${earlierEntries.size})",
                                    color = SoftGold.copy(alpha = 0.9f),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    imageVector = if (showPrevious) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = SoftGold.copy(alpha = 0.9f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = showPrevious) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                earlierEntries.forEach { entry ->
                                    WhatsNewCard(entry = entry, compact = true)
                                }
                            }
                        }
                    }
                }

                // Footer action button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 18.dp, top = 4.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftGold,
                            contentColor = Color(0xFF1F1604)
                        )
                    ) {
                        Text(
                            text = "رائع، ابدأ الاستخدام",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatsNewCard(
    entry: WhatsNewEntry,
    compact: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (compact) EmeraldDark.copy(alpha = 0.55f) else Color(0xFF14345E).copy(alpha = 0.65f),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (compact) Color.White.copy(alpha = 0.08f) else SoftGold.copy(alpha = 0.28f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (compact) 10.dp else 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 30.dp else 36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SoftGold.copy(alpha = if (compact) 0.12f else 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = SoftGold,
                    modifier = Modifier.size(if (compact) 16.dp else 20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.title,
                        color = Color.White,
                        fontSize = if (compact) 13.sp else 13.8.sp,
                        fontWeight = if (entry.description.isEmpty()) FontWeight.Normal else FontWeight.Bold,
                        lineHeight = 19.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!entry.badge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SoftGold.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = entry.badge,
                                color = SoftGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                if (entry.description.isNotBlank()) {
                    Text(
                        text = entry.description,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.3.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}
