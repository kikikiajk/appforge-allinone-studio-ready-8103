package com.appforge.ide

object Templates {

    fun toSlug(input: String): String {
        val cleaned = input.lowercase()
            .replace(Regex("[^a-z0-9_-]"), "-")
            .replace(Regex("-+"), "-")
            .trim('-')
        return cleaned.ifBlank { "proj-${System.currentTimeMillis() % 10000}" }
    }

    fun createProject(name: String, language: ProjectLanguage): ForgeProject {
        val safeName = name.ifBlank { "مشروع جديد" }
        val slug = toSlug(safeName)
        val files = when (language) {
            ProjectLanguage.WEB_HTML -> mutableListOf(
                ProjectFile("index.html", htmlWebsiteTemplate(safeName))
            )
            ProjectLanguage.APK_HTML -> htmlToApkFiles(safeName, slug)
            ProjectLanguage.APK_KOTLIN -> kotlinApkFiles(safeName, slug)
            ProjectLanguage.APK_JAVA -> javaApkFiles(safeName, slug)
            ProjectLanguage.APK_FLUTTER -> flutterApkFiles(safeName, slug)
        }
        return ForgeProject(
            id = System.currentTimeMillis().toString(),
            name = safeName,
            slug = slug,
            language = language,
            files = files
        )
    }

    fun htmlWebsiteTemplate(title: String): String = """
<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$title</title>
  <style>
    :root {
      --bg: #090d16;
      --card: #111827;
      --cyan: #38bdf8;
      --emerald: #10b981;
      --text: #f8fafc;
      --muted: #94a3b8;
    }
    * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, -apple-system, sans-serif; }
    body {
      background: radial-gradient(circle at top right, #172554, var(--bg) 55%);
      color: var(--text);
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 24px;
    }
    .box {
      max-width: 680px;
      width: 100%;
      background: rgba(17, 24, 39, 0.9);
      border: 1px solid rgba(56, 189, 248, 0.3);
      border-radius: 24px;
      padding: 36px 28px;
      text-align: center;
      box-shadow: 0 25px 50px -12px rgba(0, 0, 0, 0.65);
    }
    .badge {
      display: inline-block;
      padding: 6px 14px;
      border-radius: 999px;
      background: rgba(16, 185, 129, 0.15);
      color: var(--emerald);
      font-size: 13px;
      font-weight: 700;
      margin-bottom: 16px;
    }
    h1 { font-size: 2rem; margin-bottom: 12px; }
    p { color: var(--muted); line-height: 1.7; margin-bottom: 24px; }
    .btn {
      background: linear-gradient(135deg, #0284c7, var(--cyan));
      color: #090d16;
      border: none;
      padding: 12px 28px;
      border-radius: 12px;
      font-weight: 800;
      font-size: 15px;
      cursor: pointer;
    }
    footer { margin-top: 28px; font-size: 12px; color: #64748b; }
  </style>
</head>
<body>
  <div class="box">
    <span class="badge">● موقع منشور عبر AppForge Studio</span>
    <h1>$title</h1>
    <p>هذه الصفحة منشورة مباشرة على GitHub Pages. يمكنك تعديل كود HTML أو استيراد ملفك الخاص في أي وقت.</p>
    <button class="btn" onclick="alert('أهلاً بك في $title!')">تفاعل الآن</button>
    <footer>تطوير: كرار سلام الغراوي</footer>
  </div>
</body>
</html>
    """.trimIndent()

    // 1. مشروع تحويل HTML إلى تطبيق أندرويد APK (WebView Wrapper)
    private fun htmlToApkFiles(appName: String, slug: String): MutableList<ProjectFile> {
        val pkg = "com.appforge.${slug.replace("-", "_")}"
        val pkgPath = pkg.replace(".", "/")
        return mutableListOf(
            ProjectFile("app/src/main/assets/index.html", htmlWebsiteTemplate(appName)),
            ProjectFile(
                "app/src/main/java/$pkgPath/MainActivity.java",
                """
package $pkg;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    private WebView webView;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        webView.setWebViewClient(new WebViewClient());
        webView.loadUrl("file:///android_asset/index.html");
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
                """.trimIndent()
            ),
            ProjectFile("app/src/main/AndroidManifest.xml", basicAndroidManifest(pkg, appName)),
            ProjectFile("app/build.gradle", basicAndroidAppGradle(pkg)),
            ProjectFile("build.gradle", rootAndroidGradle()),
            ProjectFile("settings.gradle", "include ':app'\nrootProject.name = \"$appName\""),
            ProjectFile(".github/workflows/build.yml", androidApkWorkflow(appName))
        )
    }

    // 2. مشروع Kotlin -> APK
    private fun kotlinApkFiles(appName: String, slug: String): MutableList<ProjectFile> {
        val pkg = "com.appforge.${slug.replace("-", "_")}"
        val pkgPath = pkg.replace(".", "/")
        return mutableListOf(
            ProjectFile(
                "app/src/main/java/$pkgPath/MainActivity.kt",
                """
package $pkg

import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.view.Gravity
import android.graphics.Color
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#090D16"))
            setPadding(48, 48, 48, 48)
        }
        val title = TextView(this).apply {
            text = "$appName"
            textSize = 24f
            setTextColor(Color.parseColor("#38BDF8"))
            gravity = Gravity.CENTER
        }
        val btn = Button(this).apply {
            text = "اضغط هنا"
            setOnClickListener {
                Toast.makeText(this@MainActivity, "أهلاً بك في $appName (Kotlin)", Toast.LENGTH_SHORT).show()
            }
        }
        layout.addView(title)
        layout.addView(btn)
        setContentView(layout)
    }
}
                """.trimIndent()
            ),
            ProjectFile("app/src/main/AndroidManifest.xml", basicAndroidManifest(pkg, appName)),
            ProjectFile("app/build.gradle", kotlinAndroidAppGradle(pkg)),
            ProjectFile("build.gradle", kotlinRootGradle()),
            ProjectFile("settings.gradle", "include ':app'\nrootProject.name = \"$appName\""),
            ProjectFile(".github/workflows/build.yml", androidApkWorkflow(appName))
        )
    }

    // 3. مشروع Java -> APK
    private fun javaApkFiles(appName: String, slug: String): MutableList<ProjectFile> {
        val pkg = "com.appforge.${slug.replace("-", "_")}"
        val pkgPath = pkg.replace(".", "/")
        return mutableListOf(
            ProjectFile(
                "app/src/main/java/$pkgPath/MainActivity.java",
                """
package $pkg;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.parseColor("#090D16"));
        layout.setPadding(48, 48, 48, 48);

        TextView title = new TextView(this);
        title.setText("$appName");
        title.setTextSize(24f);
        title.setTextColor(Color.parseColor("#10B981"));
        title.setGravity(Gravity.CENTER);

        Button btn = new Button(this);
        btn.setText("تشغيل");
        btn.setOnClickListener(v ->
            Toast.makeText(this, "تم بناء التطبيق بلغة Java بنجاح!", Toast.LENGTH_SHORT).show()
        );

        layout.addView(title);
        layout.addView(btn);
        setContentView(layout);
    }
}
                """.trimIndent()
            ),
            ProjectFile("app/src/main/AndroidManifest.xml", basicAndroidManifest(pkg, appName)),
            ProjectFile("app/build.gradle", basicAndroidAppGradle(pkg)),
            ProjectFile("build.gradle", rootAndroidGradle()),
            ProjectFile("settings.gradle", "include ':app'\nrootProject.name = \"$appName\""),
            ProjectFile(".github/workflows/build.yml", androidApkWorkflow(appName))
        )
    }

    // 4. مشروع Flutter -> APK
    private fun flutterApkFiles(appName: String, slug: String): MutableList<ProjectFile> {
        val pkgName = slug.replace("-", "_")
        return mutableListOf(
            ProjectFile(
                "lib/main.dart",
                """
import 'package:flutter/material.dart';

void main() => runApp(const MyApp());

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      debugShowCheckedModeBanner: false,
      theme: ThemeData.dark(),
      home: Scaffold(
        backgroundColor: const Color(0xFF090D16),
        appBar: AppBar(title: const Text('$appName')),
        body: Center(
          child: ElevatedButton(
            onPressed: () {},
            child: const Text('أهلاً بك في تطبيق Flutter'),
          ),
        ),
      ),
    );
  }
}
                """.trimIndent()
            ),
            ProjectFile(
                "pubspec.yaml",
                """
name: $pkgName
description: Built with AppForge Studio
publish_to: 'none'
version: 1.0.0+1

environment:
  sdk: '>=3.2.0 <4.0.0'

dependencies:
  flutter:
    sdk: flutter

flutter:
  uses-material-design: true
                """.trimIndent()
            ),
            ProjectFile(
                ".github/workflows/build.yml",
                """
name: Build Flutter APK
on:
  push:
    branches: [ main ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: subosito/flutter-action@v2
        with:
          channel: 'stable'
      - run: flutter create --platforms=android .
      - run: flutter pub get
      - run: flutter build apk --debug
      - uses: actions/upload-artifact@v4
        with:
          name: $slug-flutter-apk
          path: build/app/outputs/flutter-apk/app-debug.apk
                """.trimIndent()
            )
        )
    }

    private fun basicAndroidManifest(pkg: String, appName: String): String = """
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$pkg">
    <uses-permission android:name="android.permission.INTERNET" />
    <application
        android:label="$appName"
        android:usesCleartextTraffic="true"
        android:theme="@style/Theme.AppCompat.NoActionBar">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
    """.trimIndent()

    private fun rootAndroidGradle(): String = """
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath 'com.android.tools.build:gradle:8.2.2'
    }
}
allprojects {
    repositories {
        google()
        mavenCentral()
    }
}
    """.trimIndent()

    private fun kotlinRootGradle(): String = """
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath 'com.android.tools.build:gradle:8.2.2'
        classpath 'org.jetbrains.kotlin:kotlin-gradle-plugin:1.9.22'
    }
}
allprojects {
    repositories {
        google()
        mavenCentral()
    }
}
    """.trimIndent()

    private fun basicAndroidAppGradle(pkg: String): String = """
apply plugin: 'com.android.application'

android {
    namespace '$pkg'
    compileSdk 34
    defaultConfig {
        applicationId "$pkg"
        minSdk 21
        targetSdk 34
        versionCode 1
        versionName "1.0"
    }
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }
}

dependencies {
    implementation 'androidx.appcompat:appcompat:1.6.1'
}
    """.trimIndent()

    private fun kotlinAndroidAppGradle(pkg: String): String = """
apply plugin: 'com.android.application'
apply plugin: 'kotlin-android'

android {
    namespace '$pkg'
    compileSdk 34
    defaultConfig {
        applicationId "$pkg"
        minSdk 21
        targetSdk 34
        versionCode 1
        versionName "1.0"
    }
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = '17'
    }
}

dependencies {
    implementation 'androidx.appcompat:appcompat:1.6.1'
}
    """.trimIndent()

    private fun androidApkWorkflow(appName: String): String = """
name: Build APK
on:
  push:
    branches: [ main ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'
      - uses: gradle/actions/setup-gradle@v3
      - run: gradle assembleDebug --stacktrace
      - uses: actions/upload-artifact@v4
        with:
          name: ${toSlug(appName)}-apk
          path: app/build/outputs/apk/debug/*.apk
    """.trimIndent()
}
