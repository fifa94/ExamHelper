import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// -PzkusebniSada sestaví oddělenou aplikaci se 40 smyšlenými otázkami.
// Má vlastní applicationId, takže se nikdy nesmíchá s ostrými daty ani pokrokem.
val zkusebniSada = providers.gradleProperty("zkusebniSada").isPresent

val klicSoubor = rootProject.file("keystore.properties")
val klic = Properties().apply {
    if (klicSoubor.exists()) klicSoubor.inputStream().use { load(it) }
}

android {
    namespace = "cz.uz.trener"
    compileSdk = 37

    defaultConfig {
        applicationId = "cz.uz.trener"
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "0.3"
        if (zkusebniSada) applicationIdSuffix = ".zkouska"
        manifestPlaceholders["nazevAplikace"] = if (zkusebniSada) "Trenér (zkušební)" else "Trenér"
        buildConfigField("boolean", "ZKUSEBNI_SADA", zkusebniSada.toString())
    }

    // Všechna sestavení musí mít stejný podpis, jinak by šla nová verze
    // nahrát až po odinstalaci a zmizel by pokrok.
    val podpis = if (klicSoubor.exists()) {
        signingConfigs.create("spolecny") {
            storeFile = rootProject.file(klic.getProperty("storeFile"))
            storePassword = klic.getProperty("storePassword")
            keyAlias = klic.getProperty("keyAlias")
            keyPassword = klic.getProperty("keyPassword")
        }
    } else {
        signingConfigs.getByName("debug")
    }

    buildTypes {
        debug {
            signingConfig = podpis
        }
        release {
            signingConfig = podpis
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    // Licence písem musí být součástí aplikace, ukazují se v Nastavení.
    sourceSets["main"].assets.directories.add(rootProject.file("licence").path)

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

/** Zkopíruje sadu otázek do assets, aby existoval jen jeden zdrojový soubor. */
abstract class PripravSadu : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val zdroj: RegularFileProperty

    @get:OutputDirectory
    abstract val vystup: DirectoryProperty

    @TaskAction
    fun kopiruj() {
        zdroj.get().asFile.copyTo(vystup.file("questions.json").get().asFile, overwrite = true)
    }
}

val pripravSadu = tasks.register<PripravSadu>("pripravSadu") {
    zdroj.set(
        if (zkusebniSada) file("src/test/resources/zkusebni_sada.json")
        else rootProject.file("Questions/questions.json"),
    )
}

androidComponents {
    onVariants { varianta ->
        varianta.sources.assets?.addGeneratedSourceDirectory(pripravSadu, PripravSadu::vystup)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.serialization.json)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
}

// Podepsané APK do složky vydani. Mapování k němu dohledá i řádky, které optimalizace sloučila.
tasks.register<Copy>("vydani") {
    val verze = android.defaultConfig.versionName
    dependsOn("assembleRelease")
    from(layout.buildDirectory.dir("outputs/apk/release")) {
        include("*.apk")
        rename { "Trener-$verze.apk" }
    }
    from(layout.buildDirectory.file("outputs/mapping/release/mapping.txt")) {
        rename { "Trener-$verze-mapping.txt" }
    }
    into(rootProject.file("vydani"))
}
