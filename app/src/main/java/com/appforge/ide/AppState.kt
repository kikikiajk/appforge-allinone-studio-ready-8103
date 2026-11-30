package com.appforge.ide

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

enum class ProjectLanguage(
    val title: String,
    val subtitle: String,
    val badge: String,
    val outputMode: String,
    val isWebSite: Boolean
) {
    WEB_HTML(
        title = "موقع HTML5 (رابط مباشر)",
        subtitle = "نشر صفحة HTML على GitHub Pages كرابط ويب",
        badge = "WEB",
        outputMode = "GitHub Pages URL",
        isWebSite = true
    ),
    APK_HTML(
        title = "تطبيق HTML → APK",
        subtitle = "تحويل كود أو ملف HTML إلى تطبيق أندرويد WebView APK",
        badge = "HTML→APK",
        outputMode = "GitHub Actions APK",
        isWebSite = false
    ),
    APK_KOTLIN(
        title = "تطبيق Kotlin → APK",
        subtitle = "تطبيق أندرويد Jetpack Compose كامل وبناء APK",
        badge = "KOTLIN",
        outputMode = "GitHub Actions APK",
        isWebSite = false
    ),
    APK_JAVA(
        title = "تطبيق Java → APK",
        subtitle = "تطبيق أندرويد بلغة Java وبناء APK تلقائي",
        badge = "JAVA",
        outputMode = "GitHub Actions APK",
        isWebSite = false
    ),
    APK_FLUTTER(
        title = "تطبيق Flutter → APK",
        subtitle = "تطبيق Dart / Flutter وبناء APK سحابي",
        badge = "FLUTTER",
        outputMode = "GitHub Actions APK",
        isWebSite = false
    )
}

data class ProjectFile(
    val path: String,
    var content: String
)

data class ForgeProject(
    val id: String,
    val name: String,
    val slug: String,
    val language: ProjectLanguage,
    val files: MutableList<ProjectFile>,
    var resultUrl: String? = null,
    var repoUrl: String? = null,
    var updatedAt: Long = System.currentTimeMillis()
)

class AppState(context: Context) {
    private val prefs = context.getSharedPreferences("appforge_pro_prefs", Context.MODE_PRIVATE)

    var githubToken by mutableStateOf(prefs.getString("gh_token", "") ?: "")
    var githubOwner by mutableStateOf(prefs.getString("gh_owner", "") ?: "")
    var defaultWebRepo by mutableStateOf(prefs.getString("gh_web_repo", "my-html-websites") ?: "my-html-websites")

    var selectedTab by mutableStateOf(0)
    var currentProject by mutableStateOf<ForgeProject?>(null)
    var selectedFileIndex by mutableStateOf(0)

    var isLoading by mutableStateOf(false)
    var statusMessage by mutableStateOf<String?>(null)
    var errorMessage by mutableStateOf<String?>(null)

    val projects = mutableStateListOf<ForgeProject>()

    init {
        loadProjects()
        if (projects.isEmpty()) {
            projects.add(Templates.createProject("موقعي الأول", ProjectLanguage.WEB_HTML))
            projects.add(Templates.createProject("تطبيق ويب APK", ProjectLanguage.APK_HTML))
            saveProjects()
        }
        currentProject = projects.firstOrNull()
    }

    fun saveGitHubConfig(token: String, owner: String, webRepo: String) {
        githubToken = token.trim()
        githubOwner = owner.trim()
        defaultWebRepo = webRepo.trim().ifEmpty { "my-html-websites" }
        prefs.edit()
            .putString("gh_token", githubToken)
            .putString("gh_owner", githubOwner)
            .putString("gh_web_repo", defaultWebRepo)
            .apply()
    }

    fun createNewProject(name: String, language: ProjectLanguage) {
        val project = Templates.createProject(name, language)
        projects.add(0, project)
        currentProject = project
        selectedFileIndex = 0
        saveProjects()
        selectedTab = 1
    }

    fun updateCurrentFileContent(newContent: String) {
        val proj = currentProject ?: return
        if (selectedFileIndex in proj.files.indices) {
            proj.files[selectedFileIndex] = proj.files[selectedFileIndex].copy(content = newContent)
            proj.updatedAt = System.currentTimeMillis()
            val idx = projects.indexOfFirst { it.id == proj.id }
            if (idx >= 0) projects[idx] = proj
            saveProjects()
        }
    }

    fun updateProjectResult(projectId: String, resultUrl: String, repoUrl: String?) {
        val idx = projects.indexOfFirst { it.id == projectId }
        if (idx >= 0) {
            val updated = projects[idx].copy(
                resultUrl = resultUrl,
                repoUrl = repoUrl ?: projects[idx].repoUrl,
                updatedAt = System.currentTimeMillis()
            )
            projects[idx] = updated
            if (currentProject?.id == projectId) {
                currentProject = updated
            }
            saveProjects()
        }
    }

    fun deleteProject(project: ForgeProject) {
        projects.removeAll { it.id == project.id }
        if (currentProject?.id == project.id) {
            currentProject = projects.firstOrNull()
            selectedFileIndex = 0
        }
        saveProjects()
    }

    fun importHtmlFile(fileName: String, htmlContent: String, asApkApp: Boolean) {
        val proj = currentProject
        // إذا كان المشروع الحالي يدعم HTML (موقع أو تطبيق HTML->APK)، نستبدل ملف index.html فيه
        if (proj != null && (proj.language == ProjectLanguage.WEB_HTML || proj.language == ProjectLanguage.APK_HTML)) {
            val htmlIdx = proj.files.indexOfFirst { it.path.endsWith("index.html") }
            if (htmlIdx >= 0) {
                proj.files[htmlIdx] = proj.files[htmlIdx].copy(content = htmlContent)
                selectedFileIndex = htmlIdx
            } else {
                proj.files.add(0, ProjectFile("index.html", htmlContent))
                selectedFileIndex = 0
            }
            saveProjects()
            statusMessage = "تم استيراد ($fileName) داخل المشروع الحالي"
        } else {
            val cleanName = fileName.substringBeforeLast(".").ifBlank { "html-project" }
            val lang = if (asApkApp) ProjectLanguage.APK_HTML else ProjectLanguage.WEB_HTML
            val newProj = Templates.createProject(cleanName, lang)
            val htmlIdx = newProj.files.indexOfFirst { it.path.endsWith("index.html") }
            if (htmlIdx >= 0) {
                newProj.files[htmlIdx] = newProj.files[htmlIdx].copy(content = htmlContent)
            }
            projects.add(0, newProj)
            currentProject = newProj
            selectedFileIndex = htmlIdx.coerceAtLeast(0)
            saveProjects()
            statusMessage = if (asApkApp) "تم إنشاء مشروع HTML → APK من الملف" else "تم إنشاء موقع HTML من الملف"
        }
        selectedTab = 1
    }

    private fun saveProjects() {
        try {
            val arr = JSONArray()
            for (p in projects) {
                val filesArr = JSONArray()
                for (f in p.files) {
                    filesArr.put(JSONObject().apply {
                        put("path", f.path)
                        put("content", f.content)
                    })
                }
                val obj = JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("slug", p.slug)
                    put("language", p.language.name)
                    put("files", filesArr)
                    put("resultUrl", p.resultUrl ?: "")
                    put("repoUrl", p.repoUrl ?: "")
                    put("updatedAt", p.updatedAt)
                }
                arr.put(obj)
            }
            prefs.edit().putString("saved_forge_projects_v3", arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadProjects() {
        try {
            val raw = prefs.getString("saved_forge_projects_v3", null) ?: return
            val arr = JSONArray(raw)
            projects.clear()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val langName = obj.optString("language", ProjectLanguage.WEB_HTML.name)
                val lang = runCatching { ProjectLanguage.valueOf(langName) }.getOrDefault(ProjectLanguage.WEB_HTML)
                val filesArr = obj.getJSONArray("files")
                val loadedFiles = mutableListOf<ProjectFile>()
                for (j in 0 until filesArr.length()) {
                    val fObj = filesArr.getJSONObject(j)
                    loadedFiles.add(ProjectFile(fObj.getString("path"), fObj.getString("content")))
                }
                projects.add(
                    ForgeProject(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        slug = obj.getString("slug"),
                        language = lang,
                        files = loadedFiles,
                        resultUrl = obj.optString("resultUrl", "").takeIf { it.isNotBlank() },
                        repoUrl = obj.optString("repoUrl", "").takeIf { it.isNotBlank() },
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        } catch (_: Exception) {
        }
    }
}
