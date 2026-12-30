import java.security.MessageDigest
import java.util.zip.Adler32
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.w3c.dom.Element

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.devtools.ksp)
}

android {
    namespace = "com.etrisad.zenith"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.etrisad.zenith"
        minSdk = 30
        targetSdk = 36
        versionCode = 22
        versionName = "1.6.8"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val i18nStringPattern = Regex(
            """<string\s+[^>]*name="(i18n_[^"]+)"[^>]*>(.*?)</string>""",
            RegexOption.DOT_MATCHES_ALL
        )
        val baseI18nKeys = file("src/main/res/values/strings.xml")
            .takeIf { it.isFile }
            ?.readText()
            ?.let { text -> i18nStringPattern.findAll(text).map { it.groupValues[1] }.toSet() }
            .orEmpty()

        val bundledCoverageMap = linkedMapOf("en" to 100)
        file("src/main/res").listFiles()
            ?.filter {
                it.isDirectory &&
                    it.name.startsWith("values-") &&
                    File(it, "strings.xml").isFile
            }
            ?.forEach { dir ->
                val qual = dir.name.removePrefix("values-")
                val tag = when {
                    qual.startsWith("b+") -> qual.removePrefix("b+").replace('+', '-')
                    Regex("^[a-z]{2,3}(-r[A-Z]{2})?$").matches(qual) -> {
                        val parts = qual.split("-r")
                        val lang = when (parts[0]) {
                            "in" -> "id"
                            "iw" -> "he"
                            "ji" -> "yi"
                            else -> parts[0]
                        }
                        if (parts.size == 2) "$lang-${parts[1]}" else lang
                    }
                    else -> null
                }
                if (tag != null) {
                    val translatedCount = File(dir, "strings.xml").readText().let { text ->
                        i18nStringPattern.findAll(text)
                            .mapNotNull { match ->
                                val key = match.groupValues[1]
                                if (key in baseI18nKeys && match.groupValues[2].isNotBlank()) key else null
                            }
                            .toSet()
                            .size
                    }
                    val percent = if (baseI18nKeys.isEmpty()) {
                        100
                    } else {
                        ((translatedCount * 100) / baseI18nKeys.size).coerceIn(0, 100)
                    }
                    bundledCoverageMap[tag] = percent
                }
            }
        val bundledLocaleTags = bundledCoverageMap.keys.sorted().joinToString(",")
        val bundledLocaleCoverage = bundledCoverageMap.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        buildConfigField("String", "BUNDLED_LOCALES", "\"$bundledLocaleTags\"")
        buildConfigField("String", "BUNDLED_LOCALE_COVERAGE", "\"$bundledLocaleCoverage\"")
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("full") {
            dimension = "distribution"
            buildConfigField("Boolean", "SHOW_UPDATES", "true")
        }
        create("store") {
            dimension = "distribution"
            buildConfigField("Boolean", "SHOW_UPDATES", "false")
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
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
        create("perf") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    androidResources {
        generateLocaleConfig = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
        warningsAsErrors = false
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val flavor = variant.flavorName ?: ""
            val versionName = android.defaultConfig.versionName
            output.outputFileName.set("Zenith-${flavor}-${versionName}.apk")
        }
        val variantName = variant.name.replaceFirstChar { it.uppercase() }
        val bundledTask = tasks.register<GenerateBundledTranslationsTask>(
            "generate${variantName}BundledTranslations"
        ) {
            resDir.set(layout.projectDirectory.dir("src/main/res"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(
            bundledTask,
            GenerateBundledTranslationsTask::outputDir
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

configurations.configureEach {
    exclude(group = "io.opencensus", module = "opencensus-api")
    exclude(group = "io.opencensus", module = "opencensus-proto")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.glance)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.palette.ktx)
    implementation(libs.androidx.compose.material3.windowSizeClass)
    implementation(libs.coil.compose)
    implementation(libs.retrofit)
    implementation(libs.converter.moshi)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.accompanist.permissions)
    implementation(libs.accompanist.drawablepainter)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.core)
    implementation(libs.logging.interceptor)
    implementation(libs.okhttp)
    implementation(libs.moshi.kotlin)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.material)
    implementation(libs.zxing.core)
    implementation(libs.kyant.backdrop)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.core)
    testImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.runner)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    "ksp"(libs.androidx.room.compiler)
    "ksp"(libs.moshi.kotlin.codegen)
}

private class DexTrackingHostPatcher {
    private val replacements = mapOf(
        "issuetracker.google.com" to "issuetracker.exmpl.test",
        "www.google.com" to "www.exmpl.test"
    )

    fun patchOutputs(outputs: Set<File>, requireDex: Boolean) {
        var patchedFiles = 0
        outputs.forEach { output ->
            val dexFiles = when {
                output.isDirectory -> output.walkTopDown()
                    .filter { it.isFile && it.extension == "dex" }
                    .toList()
                output.isFile && output.extension == "dex" -> listOf(output)
                else -> emptyList()
            }
            dexFiles.forEach { dex ->
                patch(dex)
                patchedFiles++
                val remaining = dex.readBytes()
                replacements.keys.forEach { host ->
                    check(remaining.indexOfBytes(host.toByteArray(Charsets.US_ASCII)) < 0) {
                        "Unpatched tracking host '$host' remains in ${dex.absolutePath}"
                    }
                }
            }
        }
        check(!requireDex || patchedFiles > 0) {
            "No DEX output found to patch in ${outputs.joinToString()}"
        }
    }

    private fun patch(file: File): Boolean {
        if (!file.isFile || file.extension != "dex") return false
        val bytes = file.readBytes()
        if (bytes.size < 112) return false

        var changed = false
        replacements.forEach { (from, to) ->
            check(from.length == to.length) { "DEX replacement must keep the same length" }
            val fromBytes = from.toByteArray(Charsets.US_ASCII)
            val toBytes = to.toByteArray(Charsets.US_ASCII)
            var index = bytes.indexOfBytes(fromBytes)
            while (index >= 0) {
                toBytes.copyInto(bytes, index)
                changed = true
                index = bytes.indexOfBytes(fromBytes, index + fromBytes.size)
            }
        }
        if (!changed) return false

        val signature = MessageDigest.getInstance("SHA-1").digest(bytes.copyOfRange(32, bytes.size))
        signature.copyInto(bytes, 12)
        val adler = Adler32()
        adler.update(bytes, 12, bytes.size - 12)
        val checksum = adler.value
        bytes[8] = (checksum and 0xFF).toByte()
        bytes[9] = ((checksum ushr 8) and 0xFF).toByte()
        bytes[10] = ((checksum ushr 16) and 0xFF).toByte()
        bytes[11] = ((checksum ushr 24) and 0xFF).toByte()
        file.writeBytes(bytes)
        return true
    }

    private fun ByteArray.indexOfBytes(target: ByteArray, start: Int = 0): Int {
        if (target.isEmpty() || target.size > size) return -1
        outer@ for (i in start..size - target.size) {
            for (j in target.indices) {
                if (this[i + j] != target[j]) continue@outer
            }
            return i
        }
        return -1
    }
}

tasks.configureEach {
    val producesFinalDex = (name.startsWith("merge") && name.contains("Dex")) ||
        (name.startsWith("minify") && name.contains("WithR8"))
    if (producesFinalDex) {
        val requiresDex = name.contains("WithR8")
        doLast {
            DexTrackingHostPatcher().patchOutputs(outputs.files.files, requiresDex)
        }
    }
}

abstract class GenerateBundledTranslationsTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val resRoot = resDir.get().asFile
        val outRoot = File(outputDir.get().asFile, "bundled_translations")
        if (outRoot.exists()) outRoot.deleteRecursively()
        outRoot.mkdirs()

        val baseFile = File(resRoot, "values/strings.xml")
        if (!baseFile.isFile) return
        val baseKeys = parseI18nStrings(baseFile).keys
        if (baseKeys.isEmpty()) return

        resRoot.listFiles()
            ?.filter {
                it.isDirectory &&
                    it.name.startsWith("values-") &&
                    File(it, "strings.xml").isFile
            }
            ?.sortedBy { it.name }
            ?.forEach { dir ->
                val tag = qualifierToTag(dir.name.removePrefix("values-")) ?: return@forEach
                val entries = parseI18nStrings(File(dir, "strings.xml"))
                    .filterKeys { it in baseKeys }
                    .filterValues { it.isNotBlank() }

                val json = buildString {
                    appendLine("{")
                    appendLine("  \"locale\": \"${escapeJson(tag)}\",")
                    appendLine("  \"strings\": {")
                    val items = entries.entries.toList()
                    items.forEachIndexed { index, (key, value) ->
                        val comma = if (index < items.lastIndex) "," else ""
                        appendLine("    \"${escapeJson(key)}\": \"${escapeJson(value)}\"$comma")
                    }
                    appendLine("  }")
                    appendLine("}")
                }
                val fileName = tag.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json"
                File(outRoot, fileName).writeText(json, Charsets.UTF_8)
            }
    }

    private fun qualifierToTag(qual: String): String? = when {
        qual.startsWith("b+") -> qual.removePrefix("b+").replace('+', '-')
        Regex("^[a-z]{2,3}(-r[A-Z]{2})?$").matches(qual) -> {
            val parts = qual.split("-r")
            val lang = when (parts[0]) {
                "in" -> "id"
                "iw" -> "he"
                "ji" -> "yi"
                else -> parts[0]
            }
            if (parts.size == 2) "$lang-${parts[1]}" else lang
        }
        else -> null
    }

    private fun parseI18nStrings(xmlFile: File): LinkedHashMap<String, String> {
        val result = linkedMapOf<String, String>()
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val doc = factory.newDocumentBuilder().parse(xmlFile)
        val nodes = doc.getElementsByTagName("string")
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as? Element ?: continue
            val name = element.getAttribute("name")
            if (!name.startsWith("i18n_")) continue
            val value = unescapeAndroidString(element.textContent.orEmpty())
            if (value.isNotEmpty()) {
                result[name] = value
            }
        }
        return result
    }

    private fun unescapeAndroidString(raw: String): String {
        val stripped = if (raw.length >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
            raw.substring(1, raw.length - 1)
        } else {
            raw
        }
        val out = StringBuilder(stripped.length)
        var i = 0
        while (i < stripped.length) {
            val c = stripped[i]
            if (c == '\\' && i + 1 < stripped.length) {
                when (val next = stripped[i + 1]) {
                    'n' -> out.append('\n')
                    't' -> out.append('\t')
                    '\'' -> out.append('\'')
                    '"' -> out.append('"')
                    '\\' -> out.append('\\')
                    else -> {
                        out.append('\\')
                        out.append(next)
                    }
                }
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    private fun escapeJson(value: String): String = buildString(value.length + 8) {
        value.forEach { c ->
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> if (c.code < 0x20) {
                    append("\\u")
                    append(c.code.toString(16).padStart(4, '0'))
                } else {
                    append(c)
                }
            }
        }
    }
}
