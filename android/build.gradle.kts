import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

plugins {
    id("com.android.application") version "9.1.1"
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21"
}

abstract class GeneratePhoneHostAssetsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val webFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val out = outputDir.get().asFile
        out.mkdirs()
        val byName = webFiles.files.associateBy { it.name }
        val sha = byName.getValue("sha256.js").readText(Charsets.UTF_8)
        val ui = byName.getValue("ui.js").readText(Charsets.UTF_8)
        val tools = byName.getValue("tools.js").readText(Charsets.UTF_8)
        val idx = byName.getValue("index.html").readText(Charsets.UTF_8)
            .replace("<title>LanDrop 3.4", "<title>LanDrop 3.7")
            .replace("<span class=\"verTag\">3.4</span>", "<span class=\"verTag\">3.7</span>")
            .replace("</script>", "$sha\n$ui\n$tools</script>")
        File(out, "web_host.html").writeText(idx, Charsets.UTF_8)
        val worker = sha + "\n;let hash\nonmessage=({data:{bytes,reset,final}})=>{\n if(reset)hash=sha256.create()\n hash.update(bytes)\n postMessage({bytes,hex:final?hash.hex():''},[bytes])\n}\n"
        File(out, "hash.js").writeText(worker, Charsets.UTF_8)
    }
}

val generatePhoneHostAssets = tasks.register<GeneratePhoneHostAssetsTask>("generatePhoneHostAssets") {
    val rootDir = projectDir.parentFile
    webFiles.from(listOf("index.html", "sha256.js", "ui.js", "tools.js").map { File(rootDir, it) })
}

android {
    namespace = "vn.landroplocal.transfer"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "vn.landroplocal.transfer"
        minSdk = 26
        targetSdk = 36
        versionCode = 30700
        versionName = "3.7"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(
            generatePhoneHostAssets,
            GeneratePhoneHostAssetsTask::outputDir
        )
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.documentfile:documentfile:1.0.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation(files("lib/core-3.5.3.jar"))
}
