package com.appforge.ide

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class DeployOutcome(
    val success: Boolean,
    val primaryUrl: String? = null,
    val repoUrl: String? = null,
    val message: String
)

object GitHubEngine {

    private const val API_BASE = "https://api.github.com"

    /**
     * ينفذ العمليتين حسب نوع المشروع:
     * 1) إذا كان موقع HTML: يرفع index.html إلى مستودع المواقع ويفعّل GitHub Pages ويعيد رابط الموقع.
     * 2) إذا كان تطبيق (HTML / Kotlin / Java / Flutter): ينشئ مستودع للتطبيق، يرفع كل الملفات + GitHub Actions Workflow لبناء APK، ويعيد رابط صفحة التحميل (Actions).
     */
    suspend fun deployProject(
        token: String,
        ownerInput: String,
        webRepoInput: String,
        project: ForgeProject,
        webAsSubfolder: Boolean = true
    ): DeployOutcome = withContext(Dispatchers.IO) {
        try {
            if (token.isBlank()) {
                return@withContext DeployOutcome(false, message = "يرجى إدخال GitHub Personal Access Token أولاً.")
            }

            val owner = ownerInput.ifBlank { fetchAuthenticatedUsername(token) }
                ?: return@withContext DeployOutcome(false, message = "فشل التحقق من التوكن. تأكد من صلاحيات repo و workflow.")

            if (project.language.isWebSite) {
                deployHtmlWebsite(token, owner, webRepoInput, project, webAsSubfolder)
            } else {
                buildApkRepository(token, owner, project)
            }
        } catch (e: Exception) {
            DeployOutcome(false, message = "خطأ أثناء الاتصال بـ GitHub: ${e.localizedMessage ?: "خطأ غير معروف"}")
        }
    }

    private fun deployHtmlWebsite(
        token: String,
        owner: String,
        repoInput: String,
        project: ForgeProject,
        asSubfolder: Boolean
    ): DeployOutcome {
        val repoName = Templates.toSlug(repoInput.ifBlank { "my-html-websites" })
        if (!ensureRepositoryExists(token, owner, repoName, "HTML Websites hosted via AppForge Studio")) {
            return DeployOutcome(false, message = "تعذر إنشاء أو الوصول إلى مستودع المواقع ($owner/$repoName).")
        }

        val htmlFile = project.files.firstOrNull { it.path.endsWith(".html") } ?: project.files.first()
        val remotePath = if (asSubfolder) "sites/${project.slug}/index.html" else "index.html"

        val ok = uploadOrUpdateFile(
            token = token,
            owner = owner,
            repo = repoName,
            path = remotePath,
            content = htmlFile.content,
            commitMessage = "Publish website ${project.name} via AppForge"
        )
        if (!ok) {
            return DeployOutcome(false, message = "فشل رفع ملف HTML إلى GitHub.")
        }

        enableGitHubPages(token, owner, repoName)

        val liveUrl = if (asSubfolder) {
            "https://$owner.github.io/$repoName/sites/${project.slug}/"
        } else {
            "https://$owner.github.io/$repoName/"
        }

        return DeployOutcome(
            success = true,
            primaryUrl = liveUrl,
            repoUrl = "https://github.com/$owner/$repoName",
            message = "تم نشر الموقع بنجاح! قد يستغرق تفعيل الرابط 30 إلى 60 ثانية في أول مرة."
        )
    }

    private fun buildApkRepository(
        token: String,
        owner: String,
        project: ForgeProject
    ): DeployOutcome {
        val repoName = Templates.toSlug("app-${project.slug}")
        if (!ensureRepositoryExists(token, owner, repoName, "Android App (${project.language.title}) built with AppForge")) {
            return DeployOutcome(false, message = "تعذر إنشاء مستودع التطبيق ($owner/$repoName).")
        }

        // رفع جميع ملفات مشروع التطبيق بما في ذلك ملف .github/workflows/build.yml
        for (file in project.files) {
            val ok = uploadOrUpdateFile(
                token = token,
                owner = owner,
                repo = repoName,
                path = file.path,
                content = file.content,
                commitMessage = "Update ${file.path} via AppForge"
            )
            if (!ok) {
                return DeployOutcome(false, message = "فشل رفع الملف: ${file.path} (تأكد أن التوكن يملك صلاحية workflow).")
            }
        }

        val actionsUrl = "https://github.com/$owner/$repoName/actions"
        return DeployOutcome(
            success = true,
            primaryUrl = actionsUrl,
            repoUrl = "https://github.com/$owner/$repoName",
            message = "تم رفع المشروع وبدء بناء ملف APK تلقائياً عبر GitHub Actions! افتح الرابط لتحميل APK بعد اكتمال البناء."
        )
    }

    private fun fetchAuthenticatedUsername(token: String): String? {
        val res = request("GET", "$API_BASE/user", token, null)
        return if (res.first in 200..299) {
            JSONObject(res.second).optString("login").takeIf { it.isNotBlank() }
        } else null
    }

    private fun ensureRepositoryExists(token: String, owner: String, repo: String, description: String): Boolean {
        val check = request("GET", "$API_BASE/repos/$owner/$repo", token, null)
        if (check.first == 200) return true

        val body = JSONObject().apply {
            put("name", repo)
            put("description", description)
            put("private", false)
            put("auto_init", true)
        }
        val create = request("POST", "$API_BASE/user/repos", token, body.toString())
        return create.first in 200..299
    }

    private fun uploadOrUpdateFile(
        token: String,
        owner: String,
        repo: String,
        path: String,
        content: String,
        commitMessage: String
    ): Boolean {
        val url = "$API_BASE/repos/$owner/$repo/contents/$path"

        var existingSha: String? = null
        val getRes = request("GET", "$url?ref=main", token, null)
        if (getRes.first == 200) {
            existingSha = JSONObject(getRes.second).optString("sha").takeIf { it.isNotBlank() }
        }

        val base64Content = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val payload = JSONObject().apply {
            put("message", commitMessage)
            put("content", base64Content)
            put("branch", "main")
            if (existingSha != null) {
                put("sha", existingSha)
            }
        }

        val putRes = request("PUT", url, token, payload.toString())
        return putRes.first in 200..299
    }

    private fun enableGitHubPages(token: String, owner: String, repo: String) {
        val url = "$API_BASE/repos/$owner/$repo/pages"
        val check = request("GET", url, token, null)
        if (check.first == 200) return

        val body = JSONObject().apply {
            put("source", JSONObject().apply {
                put("branch", "main")
                put("path", "/")
            })
        }
        request("POST", url, token, body.toString())
    }

    private fun request(method: String, urlStr: String, token: String, jsonBody: String?): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        if (jsonBody != null) {
            conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()
        return code to text
    }
}
