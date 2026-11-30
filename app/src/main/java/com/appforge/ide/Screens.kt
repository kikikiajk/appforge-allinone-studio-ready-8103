package com.appforge.ide

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch

private val BgDark = Color(0xFF090D16)
private val CardDark = Color(0xFF111827)
private val CardElevated = Color(0xFF162033)
private val AccentCyan = Color(0xFF38BDF8)
private val AccentEmerald = Color(0xFF10B981)
private val AccentAmber = Color(0xFFF59E0B)
private val BorderSubtle = Color(0xFF1E293B)
private val TextPrimary = Color(0xFFF8FAFC)
private val TextSecondary = Color(0xFF94A3B8)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppForgeRoot(state: AppState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var importAsApk by remember { mutableStateOf(false) }

    val htmlFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() } ?: ""
                val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "index.html"
                if (text.isNotBlank()) {
                    state.importHtmlFile(fileName, text, asApkApp = importAsApk)
                    Toast.makeText(context, "تم استيراد ملف HTML بنجاح", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                state.errorMessage = "فشل قراءة ملف HTML: ${e.localizedMessage}"
            }
        }
    }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BgDark,
                    titleContentColor = TextPrimary
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Brush.linearGradient(listOf(AccentCyan, AccentEmerald))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, tint = BgDark, modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("AppForge Studio", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                            Text("بناء APK ونشر مواقع HTML", fontSize = 11.sp, color = TextSecondary)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        importAsApk = false
                        htmlFilePicker.launch(arrayOf("text/html", "text/plain", "*/*"))
                    }) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = "رفع HTML", tint = AccentCyan)
                    }
                    IconButton(onClick = { showNewProjectDialog = true }) {
                        Icon(Icons.Rounded.AddCircle, contentDescription = "مشروع جديد", tint = AccentEmerald)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = CardDark, tonalElevation = 8.dp) {
                val navItems = listOf(
                    Triple(0, "المشاريع", Icons.Rounded.Dashboard),
                    Triple(1, "المحرر", Icons.Rounded.EditNote),
                    Triple(2, "المعاينة", Icons.Rounded.Visibility),
                    Triple(3, "البناء والنشر", Icons.Rounded.RocketLaunch)
                )
                navItems.forEach { (idx, title, icon) ->
                    NavigationBarItem(
                        selected = state.selectedTab == idx,
                        onClick = { state.selectedTab = idx },
                        icon = { Icon(icon, contentDescription = title) },
                        label = { Text(title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentCyan,
                            selectedTextColor = AccentCyan,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = AccentCyan.copy(alpha = 0.15f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.selectedTab) {
                0 -> ProjectsHomeScreen(
                    state = state,
                    onCreateNew = { showNewProjectDialog = true },
                    onImportHtmlWeb = {
                        importAsApk = false
                        htmlFilePicker.launch(arrayOf("text/html", "text/plain", "*/*"))
                    },
                    onImportHtmlApk = {
                        importAsApk = true
                        htmlFilePicker.launch(arrayOf("text/html", "text/plain", "*/*"))
                    }
                )
                1 -> CodeEditorScreen(
                    state = state,
                    onImportHtml = {
                        importAsApk = (state.currentProject?.language == ProjectLanguage.APK_HTML)
                        htmlFilePicker.launch(arrayOf("text/html", "text/plain", "*/*"))
                    }
                )
                2 -> LivePreviewScreen(state = state)
                3 -> BuildAndDeployScreen(
                    state = state,
                    onRunAction = { webRepo, asSubfolder ->
                        val proj = state.currentProject ?: return@BuildAndDeployScreen
                        scope.launch {
                            state.isLoading = true
                            state.errorMessage = null
                            state.statusMessage = null
                            val outcome = GitHubEngine.deployProject(
                                token = state.githubToken,
                                ownerInput = state.githubOwner,
                                webRepoInput = webRepo,
                                project = proj,
                                webAsSubfolder = asSubfolder
                            )
                            state.isLoading = false
                            if (outcome.success && outcome.primaryUrl != null) {
                                state.updateProjectResult(proj.id, outcome.primaryUrl, outcome.repoUrl)
                                state.statusMessage = outcome.message
                            } else {
                                state.errorMessage = outcome.message
                            }
                        }
                    }
                )
            }

            if (showNewProjectDialog) {
                NewProjectDialog(
                    onDismiss = { showNewProjectDialog = false },
                    onCreate = { name, lang ->
                        state.createNewProject(name, lang)
                        showNewProjectDialog = false
                    }
                )
            }
        }
    }
}

@Composable
private fun ProjectsHomeScreen(
    state: AppState,
    onCreateNew: () -> Unit,
    onImportHtmlWeb: () -> Unit,
    onImportHtmlApk: () -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // بطاقة البداية السريعة
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = CardElevated),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AccentCyan.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(AccentEmerald)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("HTML • Kotlin • Java • Flutter", color = AccentEmerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "اصنع تطبيق APK أو انشر موقع HTML برابط مباشر",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        lineHeight = 25.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "يدعم بناء تطبيقات أندرويد APK عبر GitHub Actions (Java / Kotlin / Flutter / HTML) بالإضافة إلى نشر مواقع HTML برابط ويب مباشر.",
                        color = TextSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onCreateNew,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgDark),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إنشاء مشروع جديد (تطبيق أو موقع)", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onImportHtmlWeb,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("HTML → موقع", color = TextPrimary, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = onImportHtmlApk,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Android, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("HTML → APK", color = TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            Text(
                "مشاريعك (${state.projects.size})",
                color = TextSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
        }

        items(state.projects, key = { it.id }) { project ->
            val isSelected = state.currentProject?.id == project.id
            val badgeColor = if (project.language.isWebSite) AccentEmerald else AccentCyan
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) AccentCyan else BorderSubtle,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable {
                        state.currentProject = project
                        state.selectedFileIndex = 0
                        state.selectedTab = 1
                    }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(badgeColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(project.language.badge, color = badgeColor, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(project.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("${project.language.title} • ${project.files.size} ملفات", color = TextSecondary, fontSize = 12.sp)
                        if (project.resultUrl != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                project.resultUrl!!,
                                color = badgeColor,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Result URL", project.resultUrl))
                                    Toast.makeText(context, "تم نسخ الرابط", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                    if (state.projects.size > 1) {
                        IconButton(onClick = { state.deleteProject(project) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = Color(0xFFF87171))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeEditorScreen(state: AppState, onImportHtml: () -> Unit) {
    val context = LocalContext.current
    val project = state.currentProject
    if (project == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("اختر مشروعاً أو أنشئ مشروعاً جديداً", color = TextSecondary)
        }
        return
    }

    val safeIndex = state.selectedFileIndex.coerceIn(0, (project.files.size - 1).coerceAtLeast(0))
    val currentFile = project.files[safeIndex]
    var codeText by remember(project.id, safeIndex) { mutableStateOf(currentFile.content) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        // شريط اختيار الملفات داخل المشروع
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            project.files.forEachIndexed { idx, file ->
                val shortName = file.path.substringAfterLast('/')
                FilterChip(
                    selected = idx == safeIndex,
                    onClick = { state.selectedFileIndex = idx },
                    label = { Text(shortName, fontSize = 12.sp) }
                )
            }
        }

        // شريط أدوات سريع
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                currentFile.path,
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row {
                if (project.language == ProjectLanguage.WEB_HTML || project.language == ProjectLanguage.APK_HTML) {
                    IconButton(onClick = onImportHtml) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = "استيراد ملف HTML", tint = AccentCyan)
                    }
                }
                IconButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Code", codeText))
                    Toast.makeText(context, "تم نسخ الكود", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ", tint = TextSecondary)
                }
                IconButton(onClick = { state.selectedTab = 2 }) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "معاينة", tint = AccentEmerald)
                }
            }
        }

        OutlinedTextField(
            value = codeText,
            onValueChange = {
                codeText = it
                state.updateCurrentFileContent(it)
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = TextPrimary,
                lineHeight = 20.sp
            ),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardDark,
                unfocusedContainerColor = CardDark,
                focusedBorderColor = AccentCyan,
                unfocusedBorderColor = BorderSubtle
            )
        )
    }
}

@Composable
private fun LivePreviewScreen(state: AppState) {
    val project = state.currentProject
    val htmlFile = project?.files?.firstOrNull { it.path.endsWith(".html") }
    val currentFile = project?.files?.getOrNull(state.selectedFileIndex)

    val htmlToRender = if (htmlFile != null) {
        htmlFile.content
    } else {
        val escaped = (currentFile?.content ?: "")
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        """
        <html dir="rtl">
        <body style="font-family:system-ui,sans-serif;background:#090d16;color:#f8fafc;padding:20px;">
          <div style="background:#111827;border:1px solid #1e293b;border-radius:16px;padding:16px;">
            <h3 style="color:#38bdf8;margin-top:0;">معاينة كود (${project?.language?.title ?: ""})</h3>
            <p style="color:#94a3b8;font-size:13px;">هذا المشروع يُبنى إلى ملف APK عبر GitHub Actions في تبويب البناء والنشر.</p>
            <pre dir="ltr" style="background:#090d16;padding:12px;border-radius:10px;overflow-x:auto;color:#10b981;font-size:12px;">$escaped</pre>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardDark)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                project?.name ?: "معاينة",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Button(
                onClick = { state.selectedTab = 3 },
                colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald, contentColor = BgDark),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (project?.language?.isWebSite == true) "نشر الموقع" else "بناء APK",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                }
            },
            update = { webView ->
                webView.loadDataWithBaseURL("https://localhost/", htmlToRender, "text/html", "UTF-8", null)
            }
        )
    }
}

@Composable
private fun BuildAndDeployScreen(
    state: AppState,
    onRunAction: (webRepo: String, asSubfolder: Boolean) -> Unit
) {
    val context = LocalContext.current
    val project = state.currentProject
    val isWeb = project?.language?.isWebSite == true

    var tokenInput by remember { mutableStateOf(state.githubToken) }
    var ownerInput by remember { mutableStateOf(state.githubOwner) }
    var webRepoInput by remember { mutableStateOf(state.defaultWebRepo) }
    var webAsSubfolder by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardDark),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (isWeb) "نشر موقع HTML على GitHub Pages" else "بناء تطبيق APK عبر GitHub Actions",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        if (isWeb)
                            "سيتم رفع ملف index.html وتفعيل GitHub Pages تلقائياً لإعطائك رابطاً مباشراً للموقع."
                        else
                            "سيتم رفع ملفات (${project?.language?.title ?: ""}) إلى مستودع GitHub وتشغيل بناء APK تلقائياً.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("GitHub Personal Access Token") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = ownerInput,
                            onValueChange = { ownerInput = it },
                            label = { Text("اسم الحساب (تلقائي)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (isWeb) {
                            OutlinedTextField(
                                value = webRepoInput,
                                onValueChange = { webRepoInput = it },
                                label = { Text("مستودع المواقع") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (isWeb) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Switch(checked = webAsSubfolder, onCheckedChange = { webAsSubfolder = it })
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (webAsSubfolder)
                                    "رابط مستقل: /sites/${project?.slug ?: "site"}/"
                                else
                                    "نشر في الصفحة الرئيسية للمستودع مباشرة",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                state.saveGitHubConfig(tokenInput, ownerInput, webRepoInput)
                                Toast.makeText(context, "تم حفظ بيانات GitHub", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(0.9f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("حفظ")
                        }
                        Button(
                            onClick = {
                                state.saveGitHubConfig(tokenInput, ownerInput, webRepoInput)
                                onRunAction(webRepoInput, webAsSubfolder)
                            },
                            enabled = !state.isLoading && project != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isWeb) AccentEmerald else AccentCyan,
                                contentColor = BgDark
                            ),
                            modifier = Modifier.weight(1.6f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = BgDark)
                            } else {
                                Icon(
                                    if (isWeb) Icons.Rounded.Language else Icons.Rounded.Android,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isWeb) "نشر الموقع الآن" else "رفع وبناء APK",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        val resultUrl = project?.resultUrl
        if (resultUrl != null) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = CardElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, AccentEmerald, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (isWeb) "رابط موقعك المنشور جاهز:" else "رابط صفحة بناء وتحميل APK:",
                            color = AccentEmerald,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(resultUrl, color = TextPrimary, fontSize = 13.sp)
                        if (state.statusMessage != null) {
                            Text(state.statusMessage!!, color = TextSecondary, fontSize = 12.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("URL", resultUrl))
                                    Toast.makeText(context, "تم نسخ الرابط", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("نسخ", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, resultUrl)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "مشاركة الرابط"))
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("مشاركة", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(resultUrl)))
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("فتح", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        if (state.errorMessage != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF3F151B)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        state.errorMessage!!,
                        color = Color(0xFFFCA5A5),
                        modifier = Modifier.padding(14.dp),
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, ProjectLanguage) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedLang by remember { mutableStateOf(ProjectLanguage.WEB_HTML) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardDark,
        title = { Text("إنشاء مشروع جديد", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المشروع أو الموقع") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("اختر النوع واللغة:", color = TextSecondary, fontSize = 12.sp)
                ProjectLanguage.entries.forEach { lang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selectedLang == lang) AccentCyan.copy(alpha = 0.16f) else BgDark)
                            .clickable { selectedLang = lang }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedLang == lang, onClick = { selectedLang = lang })
                        Spacer(Modifier.width(6.dp))
                        Column {
                            Text(lang.title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(lang.subtitle, color = TextSecondary, fontSize = 10.5.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.ifBlank { "مشروعي الجديد" }, selectedLang) },
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgDark)
            ) {
                Text("إنشاء", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = TextSecondary) }
        }
    )
}
