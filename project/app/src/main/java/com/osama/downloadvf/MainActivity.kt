package com.osama.downloadvf

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.osama.downloadvf.data.AudioExtractor
import com.osama.downloadvf.data.AudioLibrary
import com.osama.downloadvf.data.AudioOption
import com.osama.downloadvf.data.DownloadCenter
import com.osama.downloadvf.data.CookiesStore
import com.osama.downloadvf.data.YtDlpMaintenance
import com.osama.downloadvf.data.DownloadItem
import com.osama.downloadvf.data.DownloadStatus
import com.osama.downloadvf.data.FacebookVideo
import com.osama.downloadvf.data.FacebookVideoResolver
import com.osama.downloadvf.data.LocalAudioTrack
import com.osama.downloadvf.data.QualityOption
import com.osama.downloadvf.service.FacebookDownloadService
import com.osama.downloadvf.service.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private data class AppPalette(
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val text: Color,
    val muted: Color,
    val green: Color,
    val greenBright: Color,
    val button: Color,
    val buttonText: Color
)

private val LightPalette = AppPalette(
    background = Color(0xFFF3F6F3), surface = Color(0xFFFFFFFF), surfaceAlt = Color(0xFFEAF0EB),
    text = Color(0xFF102018), muted = Color(0xFF65736A), green = Color(0xFF147A43),
    greenBright = Color(0xFF19A45A), button = Color(0xFF147A43), buttonText = Color.White
)
private val DarkPalette = AppPalette(
    background = Color(0xFF080E0A), surface = Color(0xFF111A14), surfaceAlt = Color(0xFF1B2920),
    text = Color(0xFFF2F7F3), muted = Color(0xFFA0ADA4), green = Color(0xFF15934B),
    greenBright = Color(0xFF2BC66B), button = Color(0xFF15934B), buttonText = Color.White
)
private val LocalPalette = staticCompositionLocalOf { DarkPalette }
private val LocalArabic = staticCompositionLocalOf { false }

private enum class AppPage { HOME, DOWNLOADS, PLAYER, MUSIC, SETTINGS }
private enum class ButtonAccent { GREEN, BLUE, WHITE, YELLOW }

@Composable
private fun tr(english: String, arabic: String): String = if (LocalArabic.current) arabic else english

class MainActivity : ComponentActivity() {
    @Volatile private var splashAnimationFinished = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { !splashAnimationFinished }
        android.os.Handler(mainLooper).postDelayed({ splashAnimationFinished = true }, 850L)
        super.onCreate(savedInstanceState)
        setContent { DownloadVFApp(initialLink = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()) }
    }
}

@Composable
private fun DownloadVFApp(initialLink: String = "") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember { context.getSharedPreferences("download_vf_preferences", 0) }

    var page by remember { mutableStateOf(AppPage.HOME) }
    var video by remember { mutableStateOf<FacebookVideo?>(null) }
    var selectedQuality by remember { mutableStateOf<QualityOption?>(null) }
    var selectedAudio by remember { mutableStateOf<AudioOption?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var playerUri by remember { mutableStateOf<Uri?>(null) }

    var darkTheme by remember { mutableStateOf(preferences.getBoolean("dark_theme", false)) }
    var accent by remember {
        mutableStateOf(runCatching { ButtonAccent.valueOf(preferences.getString("button_accent", "GREEN") ?: "GREEN") }.getOrDefault(ButtonAccent.GREEN))
    }
    var arabic by remember { mutableStateOf(preferences.getBoolean("arabic", false)) }
    val openVideoWithText = if (arabic) "فتح الفيديو باستخدام" else "Open video with"
    val noExternalPlayerText = if (arabic) "لا يوجد مشغل فيديو خارجي متاح." else "No external video player is available."

    LaunchedEffect(darkTheme, accent, arabic) {
        preferences.edit()
            .putBoolean("dark_theme", darkTheme)
            .putString("button_accent", accent.name)
            .putBoolean("arabic", arabic)
            .apply()
    }

    val base = if (darkTheme) DarkPalette else LightPalette
    val actionColor = when (accent) {
        ButtonAccent.GREEN -> if (darkTheme) Color(0xFF16A34A) else Color(0xFF168443)
        ButtonAccent.BLUE -> Color(0xFF2563EB)
        ButtonAccent.WHITE -> Color(0xFFE5E7EB)
        ButtonAccent.YELLOW -> Color(0xFFFACC15)
    }
    val actionText = if (accent == ButtonAccent.WHITE || accent == ButtonAccent.YELLOW) Color(0xFF152019) else Color.White
    val palette = base.copy(button = actionColor, buttonText = actionText)
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = actionColor, onPrimary = actionText, secondary = palette.greenBright,
            background = palette.background, surface = palette.surface, onBackground = palette.text,
            onSurface = palette.text, surfaceVariant = palette.surfaceAlt, onSurfaceVariant = palette.muted
        )
    } else {
        lightColorScheme(
            primary = actionColor, onPrimary = actionText, secondary = palette.green,
            background = palette.background, surface = palette.surface, onBackground = palette.text,
            onSurface = palette.text, surfaceVariant = palette.surfaceAlt, onSurfaceVariant = palette.muted
        )
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val downloads by DownloadCenter.items.collectAsState()

    fun startDownload(
        selector: String,
        label: String,
        size: Long?,
        audioOnly: Boolean
    ) {
        val current = video ?: return
        val id = UUID.randomUUID().toString()
        val intent = Intent(context, FacebookDownloadService::class.java).apply {
            putExtra(FacebookDownloadService.EXTRA_URL, current.webpageUrl)
            putExtra(FacebookDownloadService.EXTRA_SELECTOR, selector)
            putExtra(FacebookDownloadService.EXTRA_TITLE, current.title)
            putExtra(FacebookDownloadService.EXTRA_QUALITY, label)
            putExtra(FacebookDownloadService.EXTRA_ID, id)
            putExtra(FacebookDownloadService.EXTRA_THUMBNAIL, current.thumbnailUrl)
            putExtra(FacebookDownloadService.EXTRA_SIZE_BYTES, size ?: -1L)
            putExtra(FacebookDownloadService.EXTRA_AUDIO_ONLY, audioOnly)
        }
        ContextCompat.startForegroundService(context, intent)
        page = AppPage.DOWNLOADS
    }

    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalPalette provides palette,
            LocalArabic provides arabic,
            LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            val p = LocalPalette.current
            androidx.compose.runtime.SideEffect {
                val window = (context as? ComponentActivity)?.window
                window?.statusBarColor = p.background.toArgbInt()
                window?.navigationBarColor = p.background.toArgbInt()
                window?.decorView?.systemUiVisibility = if (!darkTheme) {
                    android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                } else 0
            }
            Surface(Modifier.fillMaxSize(), color = p.background) {
                Scaffold(
                    containerColor = p.background,
                    bottomBar = {
                        if (page != AppPage.SETTINGS) {
                            NavigationBar(containerColor = p.surface, contentColor = p.greenBright) {
                                val tabs = listOf(AppPage.MUSIC, AppPage.PLAYER, AppPage.DOWNLOADS, AppPage.HOME)
                                tabs.forEach { tab ->
                                    val icon = when (tab) {
                                        AppPage.MUSIC -> Icons.Filled.AudioFile
                                        AppPage.PLAYER -> Icons.Filled.MusicNote
                                        AppPage.DOWNLOADS -> Icons.Filled.Download
                                        else -> Icons.Filled.Home
                                    }
                                    val label = when (tab) {
                                        AppPage.MUSIC -> tr("Music", "الصوت")
                                        AppPage.PLAYER -> tr("Audio", "الصوت")
                                        AppPage.DOWNLOADS -> tr("Downloads", "التنزيلات")
                                        else -> tr("Home", "الرئيسية")
                                    }
                                    NavigationBarItem(
                                        selected = page == tab,
                                        onClick = { page = tab },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = { Text(label, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding)) {
                        when (page) {
                            AppPage.HOME -> HomeScreen(
                                initialLink = initialLink,
                                video = video,
                                selectedQuality = selectedQuality,
                                selectedAudio = selectedAudio,
                                isAnalyzing = isAnalyzing,
                                errorMessage = errorMessage,
                                onSettings = { page = AppPage.SETTINGS },
                                onQualitySelected = { selectedQuality = it },
                                onAudioSelected = { selectedAudio = it },
                                onAnalyze = { url ->
                                    isAnalyzing = true
                                    errorMessage = null
                                    video = null
                                    selectedQuality = null
                                    selectedAudio = null
                                    scope.launch {
                                        try {
                                            val result = withContext(Dispatchers.IO) {
                                                FacebookVideoResolver(context.applicationContext).resolve(url)
                                            }
                                            video = result
                                            selectedQuality = result.qualities.maxByOrNull { it.height ?: 0 }
                                            selectedAudio = result.audioQualities.firstOrNull()
                                        } catch (error: Exception) {
                                            errorMessage = error.message ?: if (arabic) "تعذر تحليل هذا الرابط." else "Could not analyze this link."
                                        } finally {
                                            isAnalyzing = false
                                        }
                                    }
                                },
                                onDownloadVideo = { option ->
                                    startDownload(option.formatSelector, "${option.label} • ${option.extension.uppercase()}", option.sizeBytes, false)
                                },
                                onDownloadAudio = { option ->
                                    startDownload(option.formatSelector, "Audio • ${option.label} • ${option.extension.uppercase()}", option.sizeBytes, true)
                                }
                            )
                            AppPage.DOWNLOADS -> DownloadsScreen(downloads) { uri, audioOnly ->
                                if (audioOnly) {
                                    playerUri = uri
                                    page = AppPage.PLAYER
                                } else {
                                    val videoIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, "video/*")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(videoIntent, openVideoWithText)) }
                                        .onFailure { android.widget.Toast.makeText(context, noExternalPlayerText, android.widget.Toast.LENGTH_LONG).show() }
                                }
                            }
                            AppPage.PLAYER -> PlayerScreen(initialUri = playerUri)
                            AppPage.MUSIC -> MusicScreen()
                            AppPage.SETTINGS -> SettingsScreen(
                                darkTheme = darkTheme,
                                onDarkThemeChanged = { darkTheme = it },
                                accent = accent,
                                onAccentChanged = { accent = it },
                                arabic = arabic,
                                onArabicChanged = { arabic = it },
                                onBack = { page = AppPage.HOME }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    initialLink: String,
    video: FacebookVideo?,
    selectedQuality: QualityOption?,
    selectedAudio: AudioOption?,
    isAnalyzing: Boolean,
    errorMessage: String?,
    onSettings: () -> Unit,
    onQualitySelected: (QualityOption) -> Unit,
    onAudioSelected: (AudioOption) -> Unit,
    onAnalyze: (String) -> Unit,
    onDownloadVideo: (QualityOption) -> Unit,
    onDownloadAudio: (AudioOption) -> Unit
) {
    val p = LocalPalette.current
    var link by remember(initialLink) { mutableStateOf(initialLink) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 17.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(190.dp).padding(top = 9.dp).clip(RoundedCornerShape(25.dp))) {
            AsyncImage(
                model = R.drawable.download_vf_cover,
                contentDescription = "Download VF cover",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0x22000000), Color(0xCC000000)))
                )
            )
            IconButton(
                onClick = onSettings,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                    .clip(CircleShape).background(Color.Black.copy(alpha = .28f))
            ) {
                Icon(Icons.Filled.Settings, tr("Settings", "الإعدادات"), tint = Color.White)
            }
            Column(
                Modifier.align(Alignment.BottomStart).padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("Download VF", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                Text(tr("VIDEO DOWNLOADER", "منزّل الفيديوهات"), color = Color.White.copy(alpha = .87f), fontSize = 10.sp, letterSpacing = 1.1.sp)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(tr("Everything you want to save", "احفظ ما تريد بسهولة"), color = p.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text(tr("Fast, clear downloads with format and file-size details.", "تنزيلات واضحة وسريعة مع تفاصيل الصيغ وأحجام الملفات."), color = p.muted, fontSize = 13.sp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Facebook", "YouTube").forEach { platform ->
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(p.green.copy(alpha = .10f))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(platform, color = p.greenBright, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = p.surface),
            shape = RoundedCornerShape(22.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Link, null, tint = p.greenBright)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("VIDEO LINK", "رابط الفيديو"), color = p.text, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                }
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(tr("Paste Facebook or YouTube URL here…", "ألصق رابط فيسبوك أو يوتيوب هنا…"), color = p.muted, fontSize = 13.sp) },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp)
                )
                Button(
                    onClick = { onAnalyze(link) },
                    enabled = link.isNotBlank() && !isAnalyzing,
                    modifier = Modifier.fillMaxWidth().height(51.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.button, contentColor = p.buttonText)
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = p.buttonText, strokeWidth = 2.dp)
                        Spacer(Modifier.width(9.dp))
                        Text(tr("Analyzing video…", "جارٍ تحليل الفيديو…"), fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Filled.Refresh, null)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Analyze video", "تحليل الفيديو"), fontWeight = FontWeight.Bold)
                    }
                }
                if (errorMessage != null) Text(errorMessage, color = Color(0xFFD94A43), fontSize = 12.sp)
            }
        }

        if (video == null) {
            Card(colors = CardDefaults.cardColors(containerColor = p.surface), shape = RoundedCornerShape(20.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.VideoLibrary, null, tint = p.greenBright, modifier = Modifier.size(36.dp))
                    Text(tr("Video preview appears here", "ستظهر معاينة الفيديو هنا"), color = p.text, fontWeight = FontWeight.SemiBold)
                    Text(tr("Analyze a link to see its available video and audio formats.", "حلّل الرابط لعرض صيغ الفيديو والصوت المتاحة."), color = p.muted, fontSize = 12.sp)
                }
            }
        } else {
            VideoQualityCard(
                video = video,
                selected = selectedQuality,
                selectedAudio = selectedAudio,
                onSelected = onQualitySelected,
                onAudioSelected = onAudioSelected,
                onDownload = onDownloadVideo,
                onDownloadAudio = onDownloadAudio
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun VideoQualityCard(
    video: FacebookVideo,
    selected: QualityOption?,
    selectedAudio: AudioOption?,
    onSelected: (QualityOption) -> Unit,
    onAudioSelected: (AudioOption) -> Unit,
    onDownload: (QualityOption) -> Unit,
    onDownloadAudio: (AudioOption) -> Unit
) {
    val p = LocalPalette.current
    var audioMode by remember(video.webpageUrl) { mutableStateOf(false) }
    Card(
        colors = CardDefaults.cardColors(containerColor = p.surface),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!video.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = tr("Video thumbnail", "صورة الفيديو"),
                    modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(15.dp)).background(p.surfaceAlt),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(15.dp)).background(p.surfaceAlt), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.VideoLibrary, null, tint = p.greenBright, modifier = Modifier.size(42.dp))
                }
            }
            Text(video.title, color = p.text, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(video.uploader ?: tr("Video", "فيديو"), color = p.muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                video.durationSeconds?.let { Text(formatDuration(it), color = p.muted, fontSize = 11.sp) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeChoice(tr("Video", "فيديو"), !audioMode) { audioMode = false }
                ModeChoice(tr("Audio only", "الصوت فقط"), audioMode) { audioMode = true }
            }
            Divider(color = p.surfaceAlt)
            if (!audioMode) {
                Text(tr("AVAILABLE VIDEO RESOLUTIONS", "دقات الفيديو المتاحة"), color = p.text, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                video.qualities.forEach { option -> QualityRow(option, selected == option) { onSelected(option) } }
                if (video.qualities.size == 1) {
                    Text(tr("Only one video format is available for this link.", "يتوفر تنسيق فيديو واحد فقط لهذا الرابط."), color = p.muted, fontSize = 11.sp)
                }
                Button(
                    onClick = { selected?.let(onDownload) },
                    enabled = selected != null,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.button, contentColor = p.buttonText)
                ) {
                    Icon(Icons.Filled.Download, null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Download selected quality", "تنزيل الدقة المحددة"), fontWeight = FontWeight.Bold)
                }
            } else {
                Text(tr("AUDIO ONLY DOWNLOAD", "تنزيل الصوت فقط"), color = p.text, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                video.audioQualities.firstOrNull()?.let { option ->
                    AudioQualityRow(option, selectedAudio == option) { onAudioSelected(option) }
                } ?: Text(
                    tr("Audio is not available for this video.", "الصوت غير متاح لهذا الفيديو."),
                    color = p.muted,
                    fontSize = 11.sp
                )
                Button(
                    onClick = { selectedAudio?.let(onDownloadAudio) },
                    enabled = selectedAudio != null,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.button, contentColor = p.buttonText)
                ) {
                    Icon(Icons.Filled.AudioFile, null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Download audio", "تنزيل الصوت"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ModeChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) p.green.copy(alpha = .16f) else p.surfaceAlt)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(label, color = if (selected) p.greenBright else p.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun QualityRow(option: QualityOption, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (selected) p.green.copy(alpha = .16f) else p.surfaceAlt)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(option.label, color = p.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("${option.extension.uppercase()} • ${tr("Video + audio", "فيديو وصوت")}", color = p.muted, fontSize = 10.sp)
        }
        Text(option.sizeBytes?.let { formatOptionSize(it, option.sizeIsApproximate) } ?: tr("Size unavailable", "الحجم غير متاح"), color = p.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AudioQualityRow(option: AudioOption, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (selected) p.green.copy(alpha = .16f) else p.surfaceAlt)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(option.label, color = p.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(tr("M4A • Audio only", "M4A • صوت فقط"), color = p.muted, fontSize = 10.sp)
        }
        Text(option.sizeBytes?.let { formatOptionSize(it, option.sizeIsApproximate) } ?: tr("Size unavailable", "الحجم غير متاح"), color = p.text, fontSize = 11.sp)
    }
}

@Composable
private fun DownloadsScreen(items: List<DownloadItem>, onPlay: (Uri, Boolean) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                PageHeader(tr("Downloads", "التنزيلات"), tr("Track every video and audio download", "تابع تنزيلات الفيديو والصوت"))
            }
            if (items.any { it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.CANCELLED }) {
                TextButton(onClick = { DownloadCenter.clearFinished() }) { Text(tr("Clear finished", "مسح المكتمل"), color = p.greenBright) }
            }
        }
        if (items.isEmpty()) {
            EmptyState(Icons.Filled.Download, tr("No downloads yet", "لا توجد تنزيلات بعد"), tr("Your downloaded files will appear here.", "ستظهر الملفات التي تنزّلها هنا."))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.id }) { item -> DownloadCard(item, onPlay) }
            }
        }
    }
}

@Composable
private fun DownloadCard(item: DownloadItem, onPlay: (Uri, Boolean) -> Unit) {
    val context = LocalContext.current
    val p = LocalPalette.current
    fun control(action: String) {
        val intent = Intent(context, FacebookDownloadService::class.java).apply {
            this.action = action
            putExtra(FacebookDownloadService.EXTRA_ID, item.id)
            putExtra(FacebookDownloadService.EXTRA_URL, item.sourceUrl)
            putExtra(FacebookDownloadService.EXTRA_SELECTOR, item.selector)
            putExtra(FacebookDownloadService.EXTRA_TITLE, item.title)
            putExtra(FacebookDownloadService.EXTRA_QUALITY, item.quality)
            putExtra(FacebookDownloadService.EXTRA_THUMBNAIL, item.thumbnailUrl)
            putExtra(FacebookDownloadService.EXTRA_SIZE_BYTES, item.expectedBytes ?: -1L)
            putExtra(FacebookDownloadService.EXTRA_AUDIO_ONLY, item.audioOnly)
        }
        if (action == FacebookDownloadService.ACTION_RESUME) ContextCompat.startForegroundService(context, intent)
        else context.startService(intent)
    }

    Card(colors = CardDefaults.cardColors(containerColor = p.surface), shape = RoundedCornerShape(19.dp)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!item.thumbnailUrl.isNullOrBlank() && !item.audioOnly) {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(11.dp)).background(p.surfaceAlt),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(Modifier.size(64.dp).clip(RoundedCornerShape(11.dp)).background(p.surfaceAlt), contentAlignment = Alignment.Center) {
                        Icon(if (item.audioOnly) Icons.Filled.AudioFile else Icons.Filled.VideoLibrary, null, tint = p.greenBright, modifier = Modifier.size(29.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(item.title, color = p.text, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(item.quality, color = p.muted, fontSize = 11.sp)
                }
                StatusIcon(item.status)
            }
            LinearProgressIndicator(
                progress = { item.progress / 100f },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                color = if (item.status == DownloadStatus.FAILED) Color(0xFFD94A43) else p.greenBright,
                trackColor = p.surfaceAlt
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(statusLabel(item.status), color = if (item.status == DownloadStatus.FAILED) Color(0xFFD94A43) else p.greenBright, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text("${item.progress}%", color = p.muted, fontSize = 11.sp)
            }
            val byteText = when {
                item.status == DownloadStatus.RUNNING && item.outputBytes != null && item.expectedBytes != null ->
                    "${formatBytes(item.outputBytes)} / ≈ ${formatBytes(item.expectedBytes)}"
                item.status == DownloadStatus.RUNNING && item.outputBytes != null -> formatBytes(item.outputBytes)
                item.outputBytes != null -> formatBytes(item.outputBytes)
                item.expectedBytes != null -> "≈ ${formatBytes(item.expectedBytes)}"
                else -> null
            }
            if (byteText != null || item.speedText != null || item.etaText != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(byteText.orEmpty(), color = p.muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    Text(item.speedText.orEmpty(), color = p.muted, fontSize = 10.sp)
                    if (!item.etaText.isNullOrBlank()) Text(" • ${item.etaText}", color = p.muted, fontSize = 10.sp)
                }
            }
            if (item.status == DownloadStatus.FAILED && !item.message.isNullOrBlank()) {
                Text(item.message, color = p.muted, fontSize = 10.sp, maxLines = 2)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item.status == DownloadStatus.RUNNING) {
                    FilledTonalButton(onClick = { control(FacebookDownloadService.ACTION_PAUSE) }) {
                        Icon(Icons.Filled.Pause, null); Spacer(Modifier.width(4.dp)); Text(tr("Pause", "إيقاف مؤقت"))
                    }
                }
                if (item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED) {
                    FilledTonalButton(
                        onClick = { control(FacebookDownloadService.ACTION_RESUME) },
                        enabled = !item.sourceUrl.isNullOrBlank() && !item.selector.isNullOrBlank()
                    ) {
                        Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text(tr("Resume", "استئناف"))
                    }
                }
                if (item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED) {
                    IconButton(onClick = { control(FacebookDownloadService.ACTION_CANCEL) }) {
                        Icon(Icons.Filled.Close, tr("Cancel", "إلغاء"), tint = Color(0xFFD94A43))
                    }
                }
            }
            if (item.status == DownloadStatus.COMPLETED && !item.outputPath.isNullOrBlank()) {
                Text(
                    if (item.audioOnly) tr("Saved in Music/Download VF", "حُفظ في Music/Download VF") else tr("Saved in Downloads/Download VF", "حُفظ في Downloads/Download VF"),
                    color = p.muted,
                    fontSize = 10.sp
                )
                TextButton(onClick = {
                    val location = item.outputPath
                    val uri = if (location.startsWith("content://")) Uri.parse(location)
                        else FileProvider.getUriForFile(context, "com.osama.downloadvf.fileprovider", File(location))
                    onPlay(uri, item.audioOnly)
                }) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(5.dp))
                    Text(if (item.audioOnly) tr("Play audio in Download VF", "تشغيل الصوت داخل التطبيق") else tr("Open video externally", "فتح الفيديو بمشغل خارجي"), color = p.greenBright)
                }
            }
        }
    }
}

@Composable
private fun StatusIcon(status: DownloadStatus) {
    val p = LocalPalette.current
    val (icon, color) = when (status) {
        DownloadStatus.COMPLETED -> Icons.Filled.CheckCircle to p.greenBright
        DownloadStatus.RUNNING -> Icons.Filled.Download to p.greenBright
        DownloadStatus.QUEUED -> Icons.Filled.Pause to p.muted
        DownloadStatus.FAILED -> Icons.Filled.Info to Color(0xFFD94A43)
        DownloadStatus.PAUSED -> Icons.Filled.Pause to p.muted
        DownloadStatus.CANCELLED -> Icons.Filled.Close to p.muted
    }
    Icon(icon, null, tint = color)
}

@Composable
private fun MusicScreen() {
    val context = LocalContext.current
    val p = LocalPalette.current
    var tracks by remember { mutableStateOf<List<LocalAudioTrack>>(emptyList()) }
    var permissionDenied by remember { mutableStateOf(false) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var pendingTrackIndex by remember { mutableStateOf<Int?>(null) }
    var currentTrackId by remember { mutableStateOf<String?>(null) }
    var currentTrackPlaying by remember { mutableStateOf(false) }

    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionDenied = !granted
        if (granted) tracks = runCatching { AudioLibrary.load(context) }.getOrDefault(emptyList())
    }

    val token = remember { SessionToken(context, ComponentName(context, PlaybackService::class.java)) }
    val future = remember { MediaController.Builder(context, token).buildAsync() }
    DisposableEffect(future) {
        future.addListener({ controller = runCatching { future.get() }.getOrNull() }, ContextCompat.getMainExecutor(context))
        onDispose { MediaController.releaseFuture(future) }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            tracks = withContext(Dispatchers.IO) { AudioLibrary.load(context) }
        } else {
            permissionLauncher.launch(permission)
        }
    }

    val mediaQueue = remember(tracks) {
        tracks.map { song ->
            MediaItem.Builder()
                .setMediaId(song.id.toString())
                .setUri(song.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(song.title).setArtist(song.artist).build())
                .build()
        }
    }

    DisposableEffect(controller) {
        val player = controller
        fun synchronizePlayerState() {
            currentTrackId = player?.currentMediaItem?.mediaId
            currentTrackPlaying = player?.let { it.isPlaying || (it.playWhenReady && it.playbackState == Player.STATE_BUFFERING) } ?: false
        }
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                currentTrackId = player.currentMediaItem?.mediaId
                currentTrackPlaying = player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = synchronizePlayerState()
            override fun onIsPlayingChanged(isPlaying: Boolean) = synchronizePlayerState()
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = synchronizePlayerState()
        }
        player?.addListener(listener)
        synchronizePlayerState()
        onDispose { player?.removeListener(listener) }
    }

    LaunchedEffect(controller, pendingTrackIndex, mediaQueue) {
        val index = pendingTrackIndex
        val player = controller
        if (player != null && index != null && mediaQueue.isNotEmpty()) {
            player.setMediaItems(mediaQueue, index.coerceIn(0, mediaQueue.lastIndex), 0L)
            player.prepare()
            player.play()
            pendingTrackIndex = null
        }
    }

    fun toggleTrack(track: LocalAudioTrack) {
        val player = controller
        val trackId = track.id.toString()
        if (player == null) {
            pendingTrackIndex = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            return
        }
        if (player.currentMediaItem?.mediaId == trackId) {
            when {
                player.playbackState == Player.STATE_ENDED -> {
                    player.seekToDefaultPosition()
                    player.play()
                }
                player.isPlaying || player.playWhenReady -> player.pause()
                else -> {
                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                    player.play()
                }
            }
        } else {
            val index = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            player.setMediaItems(mediaQueue, index, 0L)
            player.prepare()
            player.play()
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 17.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PageHeader(tr("Music", "الصوت"), tr("Songs on your phone", "الأغاني الموجودة في هاتفك"))
        when {
            permissionDenied -> EmptyState(Icons.Filled.MusicNote, tr("Music access is needed", "يلزم السماح بالوصول إلى الصوتيات"), tr("Allow audio access to show songs stored on your phone.", "اسمح بالوصول إلى الملفات الصوتية لعرض الأغاني."))
            tracks.isEmpty() -> EmptyState(Icons.Filled.MusicNote, tr("No songs found", "لم يتم العثور على أغانٍ"), tr("Songs on your phone will appear here.", "ستظهر الأغاني الموجودة في هاتفك هنا."))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(tracks, key = { it.id }) { track ->
                    val isCurrentTrack = currentTrackId == track.id.toString()
                    val isCurrentTrackPlaying = isCurrentTrack && currentTrackPlaying
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (isCurrentTrack) p.green.copy(alpha = .13f) else Color.Transparent)
                            .clickable { toggleTrack(track) }
                            .padding(horizontal = 7.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(43.dp).clip(RoundedCornerShape(11.dp)).background(if (isCurrentTrack) p.green.copy(alpha = .18f) else p.surfaceAlt), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.MusicNote, null, tint = p.greenBright)
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                track.title,
                                color = if (isCurrentTrack) p.greenBright else p.text,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(track.artist, color = p.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(
                            imageVector = if (isCurrentTrackPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isCurrentTrackPlaying) tr("Pause", "إيقاف مؤقت") else tr("Play", "تشغيل"),
                            tint = if (isCurrentTrack) p.greenBright else p.muted,
                            modifier = Modifier.padding(horizontal = 5.dp)
                        )
                    }
                    Divider(color = p.surfaceAlt, thickness = .7.dp)
                }
            }
        }
    }
}

@Composable
private fun PlayerScreen(initialUri: Uri? = null) {
    val context = LocalContext.current
    val p = LocalPalette.current
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var pendingUri by remember(initialUri) { mutableStateOf(initialUri) }
    var speedMenu by remember { mutableStateOf(false) }
    var chosenSpeed by remember { mutableStateOf(1f) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatEnabled by remember { mutableStateOf(false) }

    val token = remember { SessionToken(context, ComponentName(context, PlaybackService::class.java)) }
    val future = remember { MediaController.Builder(context, token).buildAsync() }
    DisposableEffect(future) {
        future.addListener({ controller = runCatching { future.get() }.getOrNull() }, ContextCompat.getMainExecutor(context))
        onDispose { MediaController.releaseFuture(future) }
    }
    LaunchedEffect(controller, pendingUri) {
        val uri = pendingUri
        val player = controller
        if (uri != null && player != null) {
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.play()
            pendingUri = null
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri -> runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            val media = uris.map { MediaItem.fromUri(it) }
            controller?.setMediaItems(media, true)
            controller?.prepare()
            controller?.play()
            if (controller == null) pendingUri = uris.first()
        }
    }

    Column(Modifier.fillMaxSize().padding(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        PageHeader(tr("Audio player", "مشغل الصوت"), tr("Play audio and manage your queue", "تشغيل الملفات الصوتية وإدارة قائمة التشغيل"))
        Card(colors = CardDefaults.cardColors(containerColor = p.surface), shape = RoundedCornerShape(21.dp)) {
            Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.MusicNote, null, tint = p.greenBright, modifier = Modifier.size(76.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            FilledTonalButton(onClick = { picker.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text(tr("Open audio", "فتح ملف صوتي"))
            }
            Box {
                FilledTonalButton(onClick = { speedMenu = true }, enabled = controller != null) {
                    Icon(Icons.Filled.Speed, null); Spacer(Modifier.width(5.dp)); Text("${chosenSpeed}x")
                }
                DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                    listOf(.25f, .5f, .75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f, 4f).forEach { speed ->
                        DropdownMenuItem(text = { Text("${speed}x") }, onClick = {
                            chosenSpeed = speed
                            controller?.setPlaybackSpeed(speed)
                            speedMenu = false
                        })
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { controller?.seekBack() }, enabled = controller != null) { Icon(Icons.Filled.Replay10, tr("Rewind", "رجوع"), tint = p.greenBright) }
            IconButton(onClick = { controller?.seekForward() }, enabled = controller != null) { Icon(Icons.Filled.FastForward, tr("Forward", "تقديم"), tint = p.greenBright) }
            IconButton(onClick = { shuffleEnabled = !shuffleEnabled; controller?.shuffleModeEnabled = shuffleEnabled }, enabled = controller != null) { Icon(Icons.Filled.Shuffle, tr("Shuffle", "عشوائي"), tint = if (shuffleEnabled) p.greenBright else p.muted) }
            IconButton(onClick = { repeatEnabled = !repeatEnabled; controller?.repeatMode = if (repeatEnabled) androidx.media3.common.Player.REPEAT_MODE_ALL else androidx.media3.common.Player.REPEAT_MODE_OFF }, enabled = controller != null) { Icon(Icons.Filled.Repeat, tr("Repeat", "تكرار"), tint = if (repeatEnabled) p.greenBright else p.muted) }
        }
        Text(
            tr("Background playback is supported. Use the notification or lock-screen controls while the app is in the background.", "يدعم التطبيق التشغيل في الخلفية والتحكم من الإشعارات وشاشة القفل."),
            color = p.muted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun SettingsScreen(
    darkTheme: Boolean,
    onDarkThemeChanged: (Boolean) -> Unit,
    accent: ButtonAccent,
    onAccentChanged: (ButtonAccent) -> Unit,
    arabic: Boolean,
    onArabicChanged: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val p = LocalPalette.current
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var cookiesReady by remember { mutableStateOf(CookiesStore.getFile(context) != null) }
    var cookiesMessage by remember { mutableStateOf<String?>(null) }
    var engineMessage by remember { mutableStateOf<String?>(null) }
    var engineBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val cookiesImportedText = tr("Cookies imported securely on this device.", "تم استيراد Cookies محلياً وبأمان على هذا الجهاز.")
    val cookiesImportFailedText = tr("Import failed.", "فشل الاستيراد.")
    val cookiesRemovedText = tr("Cookies file removed from this device.", "تم حذف ملف Cookies من هذا الجهاز.")
    val installedVersionPrefix = tr("Installed version: ", "الإصدار المثبت: ")
    val updateFailedText = tr("Update failed; previous version was retained.", "فشل التحديث وتم الاحتفاظ بالإصدار السابق.")
    val cookiesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { CookiesStore.import(context, uri) }
                .onSuccess {
                    cookiesReady = true
                    cookiesMessage = cookiesImportedText
                }
                .onFailure { cookiesMessage = it.message ?: cookiesImportFailedText }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        selectedUri = uri
        result = null
        error = null
        if (uri != null) runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { PageHeader(tr("Settings", "الإعدادات"), tr("Personalize Download VF", "تخصيص Download VF")) }
            TextButton(onClick = onBack) { Text(tr("Done", "تم"), color = p.greenBright) }
        }

        SettingsSection(tr("YouTube sign-in cookies", "ملف Cookies لتسجيل الدخول إلى YouTube"), p) {
            Text(
                tr("Import a Netscape cookies.txt file exported from your browser. It stays inside this app and is never uploaded.", "استورد ملف cookies.txt بصيغة Netscape من المتصفح. يُحفظ داخل التطبيق ولا يُرسل إلى أي خادم."),
                color = p.muted, fontSize = 12.sp
            )
            Text(
                if (cookiesReady) tr("A cookies file is installed on this device.", "يوجد ملف Cookies محفوظ على هذا الجهاز.") else tr("No cookies file imported.", "لم يتم استيراد ملف Cookies."),
                color = if (cookiesReady) p.greenBright else p.muted, fontSize = 12.sp
            )
            Button(onClick = { cookiesPicker.launch(arrayOf("text/*", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = p.button, contentColor = p.buttonText)) {
                Icon(Icons.Filled.FolderOpen, null); Spacer(Modifier.width(7.dp))
                Text(tr("Import cookies.txt", "استيراد cookies.txt"))
            }
            if (cookiesReady) TextButton(onClick = {
                cookiesReady = !CookiesStore.clear(context)
                cookiesMessage = cookiesRemovedText
            }) { Text(tr("Remove cookies file", "حذف ملف Cookies"), color = Color(0xFFD94A43)) }
            cookiesMessage?.let { Text(it, color = p.greenBright, fontSize = 11.sp) }
        }

        SettingsSection(tr("yt-dlp engine", "محرك yt-dlp"), p) {
            Text(tr("The app checks for stable yt-dlp updates automatically. Updates are stored locally.", "يتحقق التطبيق تلقائياً من تحديثات yt-dlp المستقرة ويحفظها محلياً."),
                color = p.muted, fontSize = 12.sp)
            Button(onClick = {
                engineBusy = true
                engineMessage = null
                scope.launch {
                    try {
                        val version = YtDlpMaintenance.updateIfDue(context, force = true)
                        engineMessage = installedVersionPrefix + version
                    } catch (exception: Exception) {
                        engineMessage = exception.message ?: updateFailedText
                    } finally { engineBusy = false }
                }
            }, enabled = !engineBusy, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = p.button, contentColor = p.buttonText)) {
                if (engineBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = p.buttonText)
                else Icon(Icons.Filled.Refresh, null)
                Spacer(Modifier.width(7.dp))
                Text(if (engineBusy) tr("Checking…", "جارٍ التحقق…") else tr("Check for yt-dlp update", "التحقق من تحديث yt-dlp"))
            }
            engineMessage?.let { Text(it, color = p.greenBright, fontSize = 11.sp) }
        }

        SettingsSection(tr("Video to audio", "تحويل الفيديو إلى صوت"), p) {
            Text(tr("Extract the audio track and save it as M4A.", "استخراج الصوت من الفيديو وحفظه بصيغة M4A."), color = p.muted, fontSize = 12.sp)
            Button(
                onClick = { picker.launch(arrayOf("video/*")) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = p.button, contentColor = p.buttonText)
            ) {
                Icon(Icons.Filled.FolderOpen, null); Spacer(Modifier.width(8.dp))
                Text(if (selectedUri == null) tr("Choose video", "اختيار فيديو") else tr("Choose another video", "اختيار فيديو آخر"))
            }
            if (selectedUri != null) {
                Text(selectedUri?.lastPathSegment ?: "Selected video", color = p.text, fontSize = 11.sp, maxLines = 2)
                Button(
                    onClick = {
                        busy = true
                        result = null
                        error = null
                        scope.launch {
                            try {
                                result = AudioExtractor(context).convertVideoToM4a(selectedUri!!)
                                result = if (arabic) "تم الحفظ في Music/Download VF" else "Saved to Music/Download VF"
                            } catch (exception: Exception) {
                                error = exception.message ?: if (arabic) "فشل تحويل الصوت." else "Audio conversion failed."
                            } finally { busy = false }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = p.button, contentColor = p.buttonText)
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = p.buttonText)
                    else Icon(Icons.Filled.AudioFile, null)
                    Spacer(Modifier.width(7.dp))
                    Text(if (busy) tr("Converting…", "جارٍ التحويل…") else tr("Convert to M4A", "تحويل إلى M4A"))
                }
            }
            if (result != null) Text(result!!, color = p.greenBright, fontSize = 12.sp)
            if (error != null) Text(error!!, color = Color(0xFFD94A43), fontSize = 12.sp)
        }

        SettingsSection(tr("Appearance", "المظهر"), p) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Black theme", "الثيم الأسود"), color = p.text, fontWeight = FontWeight.SemiBold)
                    Text(tr("Off = white and green (default)", "إيقاف = أبيض وأخضر (الأساسي)"), color = p.muted, fontSize = 11.sp)
                }
                Switch(checked = darkTheme, onCheckedChange = onDarkThemeChanged)
            }
            Text(tr("Button color", "لون الأزرار"), color = p.text, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AccentChoice(tr("Green", "أخضر"), ButtonAccent.GREEN, accent, onAccentChanged, Color(0xFF16A34A))
                AccentChoice(tr("Blue", "أزرق"), ButtonAccent.BLUE, accent, onAccentChanged, Color(0xFF2563EB))
                AccentChoice(tr("White", "أبيض"), ButtonAccent.WHITE, accent, onAccentChanged, Color(0xFFE5E7EB))
                AccentChoice(tr("Yellow", "أصفر"), ButtonAccent.YELLOW, accent, onAccentChanged, Color(0xFFFACC15))
            }
        }

        SettingsSection(tr("Language", "اللغة"), p) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeChoice("English", !arabic) { onArabicChanged(false) }
                ModeChoice("العربية", arabic) { onArabicChanged(true) }
            }
        }

        SettingsSection(tr("Share app", "مشاركة التطبيق"), p) {
            Button(
                onClick = { shareApplication(context) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = p.button, contentColor = p.buttonText)
            ) {
                Icon(Icons.Filled.Download, null); Spacer(Modifier.width(8.dp)); Text(tr("Share Download VF", "مشاركة Download VF"))
            }
        }

        SettingsSection(tr("App details", "تفاصيل التطبيق"), p) {
            DetailRow(tr("App name", "اسم التطبيق"), "Download VF", p)
            DetailRow(tr("Developer", "المطور"), "Osama Hassan Musa", p)
            DetailRow(tr("Version", "الإصدار"), "0.6.1", p)
            DetailRow(tr("Platform", "المنصة"), "Android", p)
            Text(tr("Public or account-accessible Facebook and YouTube videos can be analyzed. Available qualities depend on the source.", "يمكن تحليل فيديوهات فيسبوك ويوتيوب العامة أو المتاحة لحسابك. تعتمد الدقات على الصيغ التي يوفرها المصدر."), color = p.muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun SettingsSection(title: String, p: AppPalette, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = p.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Text(title, color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            content()
        }
    }
}

@Composable
private fun AccentChoice(
    label: String,
    value: ButtonAccent,
    selected: ButtonAccent,
    onSelected: (ButtonAccent) -> Unit,
    color: Color
) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).background(if (selected == value) color.copy(alpha = .18f) else Color.Transparent)
            .clickable { onSelected(value) }.padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.size(25.dp).clip(CircleShape).background(color))
        Text(label, color = LocalPalette.current.text, fontSize = 10.sp)
    }
}

@Composable
private fun DetailRow(label: String, value: String, p: AppPalette) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = p.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(value, color = p.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun shareApplication(context: android.content.Context) {
    val apk = File(context.applicationInfo.sourceDir)
    val uri = FileProvider.getUriForFile(context, "com.osama.downloadvf.fileprovider", apk)
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "application/vnd.android.package-archive"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipData = android.content.ClipData.newUri(context.contentResolver, "Download VF APK", uri)
    }
    context.startActivity(Intent.createChooser(share, "Download VF"))
}

@Composable
private fun PageHeader(title: String, subtitle: String) {
    val p = LocalPalette.current
    Column(Modifier.padding(top = 7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = p.text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, color = p.muted, fontSize = 12.sp)
    }
}

@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, description: String) {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxWidth().padding(top = 75.dp, start = 25.dp, end = 25.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(p.surfaceAlt), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = p.greenBright, modifier = Modifier.size(32.dp))
        }
        Text(title, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(description, color = p.muted, fontSize = 12.sp)
    }
}

private fun formatBytes(bytes: Long?): String {
    if (bytes == null || bytes <= 0) return "—"
    val mb = bytes / 1024.0 / 1024.0
    return if (mb >= 1024) String.format("%.2f GB", mb / 1024) else String.format("%.1f MB", mb)
}

private fun formatOptionSize(bytes: Long, approximate: Boolean): String {
    val prefix = if (approximate) "≈" else ""
    return prefix + formatBytes(bytes)
}

private fun formatDuration(seconds: Long): String {
    val minutes = seconds / 60
    val remainder = seconds % 60
    return "%d:%02d".format(minutes, remainder)
}

@Composable
private fun statusLabel(status: DownloadStatus): String = when (status) {
    DownloadStatus.QUEUED -> tr("Queued", "في الانتظار")
    DownloadStatus.RUNNING -> tr("Downloading", "جارٍ التنزيل")
    DownloadStatus.PAUSED -> tr("Paused", "متوقف مؤقتاً")
    DownloadStatus.COMPLETED -> tr("Completed", "مكتمل")
    DownloadStatus.FAILED -> tr("Failed", "فشل")
    DownloadStatus.CANCELLED -> tr("Cancelled", "أُلغي")
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()
)
