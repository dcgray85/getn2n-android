import java.io.ByteArrayOutputStream
import java.util.Properties
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// ---------------------------------------------------------------------------
// The Swift side: TunerKit's AndroidBridge package, built with the Swift SDK
// for Android. It provides the tuner (pitch detection and tuner logic) as
// libTunerAndroid.so, plus the Java wrapper `com.dcgray.tunerkit.AndroidTuner`
// that swift-java's jextract generates. See TunerKit/CLAUDE.md, "Android".
// ---------------------------------------------------------------------------

/** Android ABIs to build, with the Swift architecture and NDK library folder for each. */
val swiftAbis = mapOf(
    "arm64-v8a" to ("aarch64" to "aarch64-linux-android"),
    // "x86_64" to ("x86_64" to "x86_64-linux-android"),   // Intel emulators only
)

/**
 * Builds the bridge for each ABI and collects what the app needs:
 * - `jniLibs/<abi>/`: libTunerAndroid.so, libSwiftJava.so, the Swift runtime
 *   libraries they load, and the NDK's libc++_shared.so;
 * - `java/`: the generated wrapper, and swift-java's Java runtime
 *   (SwiftKitCore), which isn't published to Maven yet.
 */
abstract class SwiftBridgeTask : DefaultTask() {

    @get:Inject abstract val exec: ExecOperations
    @get:Inject abstract val fs: FileSystemOperations

    /** TunerKit/AndroidBridge. */
    @get:Internal abstract val bridgeDir: DirectoryProperty

    /** The Swift sources, so the task reruns only when they change. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val swiftSources: ConfigurableFileCollection

    @get:Input abstract val swiftly: Property<String>
    @get:Input abstract val swiftVersion: Property<String>
    @get:Input abstract val apiLevel: Property<String>
    /** ABI to "swift arch|ndk library folder". */
    @get:Input abstract val abis: MapProperty<String, String>
    @get:Internal abstract val javaHome: Property<String>
    @get:Internal abstract val swiftSdkDir: Property<String>
    @get:Internal abstract val ndkDir: Property<String>

    @get:OutputDirectory abstract val jniLibsOutput: DirectoryProperty
    @get:OutputDirectory abstract val javaOutput: DirectoryProperty

    @TaskAction
    fun build() {
        val bridge = bridgeDir.get().asFile
        val sdk = "swift-${swiftVersion.get()}-RELEASE_android"
        val runtime = listOf(
            "swiftCore", "FoundationEssentials", "swift_RegexParser", "swift_Concurrency",
            "swift_StringProcessing", "dispatch", "swiftObservation", "swiftSynchronization",
            "swiftAndroid", "BlocksRuntime", "swift_Builtin_float", "swift_math",
        )

        fs.delete { delete(jniLibsOutput, javaOutput) }
        for ((abi, archAndNdk) in abis.get()) {
            val (arch, ndkLibs) = archAndNdk.split("|")
            exec.exec {
                workingDir = bridge
                environment("JAVA_HOME", javaHome.get())
                commandLine(
                    swiftly.get(), "run", "swift", "build",
                    "--swift-sdk", sdk,
                    "--triple", "$arch-unknown-linux-android${apiLevel.get()}",
                    "-c", "release", "--product", "TunerAndroid",
                    "+${swiftVersion.get()}",
                )
            }
            val products = bridge.resolve(".build/out/Products/Release-android-$arch")
            val runtimeDir = File(swiftSdkDir.get(), "$sdk.artifactbundle/swift-android/swift-resources/usr/lib/swift-$arch/android")
            val libcxx = File(ndkDir.get()).resolve("toolchains/llvm/prebuilt")
                .listFiles()!!.single().resolve("sysroot/usr/lib/$ndkLibs/libc++_shared.so")
            fs.copy {
                from(products) { include("libTunerAndroid.so", "libSwiftJava.so") }
                from(runtimeDir) { include(runtime.map { "lib$it.so" }) }
                from(libcxx)
                into(jniLibsOutput.dir(abi))
            }
            val copied = jniLibsOutput.dir(abi).get().asFile.list()!!.size
            check(copied == runtime.size + 3) { "Expected ${runtime.size + 3} libraries for $abi, found $copied" }
        }

        fs.copy {
            from(bridge.resolve(".build/plugins/outputs/androidbridge/TunerAndroid/destination/JExtractSwiftPlugin/src/generated/java"))
            from(bridge.resolve(".build/checkouts/swift-java/SwiftKitCore/src/main/java"))
            into(javaOutput)
            // Two of SwiftKitCore's annotations carry Java Flight Recorder labels
            // (jdk.jfr), which Android doesn't have. They're descriptive only.
            filesMatching("org/swift/swiftkit/core/annotations/*.java") {
                filter { line ->
                    if (line.startsWith("import jdk.jfr.") || line.startsWith("@Label(") ||
                        line.startsWith("@Description(")) "" else line
                }
            }
        }
    }
}

/**
 * Checks out TunerKit at [revision] into [checkoutDir]: clones it the first
 * time, and fetches only when the revision isn't there yet. The checkout is
 * the build's own copy, so local changes in it are discarded.
 */
abstract class CheckoutTunerKitTask : DefaultTask() {

    @get:Inject abstract val exec: ExecOperations

    @get:Input abstract val repository: Property<String>
    @get:Input abstract val revision: Property<String>
    /** Not an output: Swift builds inside it, which Gradle shouldn't track. */
    @get:Internal abstract val checkoutDir: DirectoryProperty

    init {
        // Cheap when nothing changed (a rev-parse), and it must notice a new revision.
        outputs.upToDateWhen { false }
    }

    @TaskAction
    fun checkout() {
        val dir = checkoutDir.get().asFile
        val rev = revision.get()
        if (!dir.resolve(".git").isDirectory) {
            dir.deleteRecursively()
            dir.parentFile.mkdirs()
            git(dir.parentFile, "clone", "--no-checkout", repository.get(), dir.name)
        }
        // The commit, with its files there (a clone with --no-checkout has neither yet).
        val checkedOut = dir.resolve("Package.swift").isFile
        if (checkedOut && git(dir, "rev-parse", "HEAD", ignoreFailure = true) == rev) return
        if (git(dir, "cat-file", "-e", "$rev^{commit}", ignoreFailure = true) == null) {
            git(dir, "remote", "set-url", "origin", repository.get())
            git(dir, "fetch", "origin")
            if (git(dir, "cat-file", "-e", "$rev^{commit}", ignoreFailure = true) == null) {
                throw GradleException(
                    "tunerkit.revision $rev isn't in ${repository.get()}. Has it been pushed? " +
                        "Use a full commit hash."
                )
            }
        }
        git(dir, "checkout", "--force", "--detach", rev)
        logger.lifecycle("TunerKit checked out at ${rev.take(7)} in $dir")
    }

    /** Runs git in [dir]; its output, or null if it failed and [ignoreFailure]. */
    private fun git(dir: File, vararg args: String, ignoreFailure: Boolean = false): String? {
        val out = ByteArrayOutputStream()
        val result = exec.exec {
            workingDir = dir
            commandLine("git", *args)
            standardOutput = out
            errorOutput = if (ignoreFailure) ByteArrayOutputStream() else System.err
            isIgnoreExitValue = ignoreFailure
        }
        return if (result.exitValue == 0) out.toString().trim() else null
    }
}

/** A Gradle property, or a default. */
fun setting(name: String, default: () -> String): Provider<String> =
    providers.gradleProperty(name).orElse(providers.provider(default))

/**
 * Your own TunerKit checkout, if you named one: `tunerkit.dir` as a Gradle
 * property (-P), or in local.properties. Relative to this project's root.
 */
val localTunerKit: String? = providers.gradleProperty("tunerkit.dir")
    .orElse(
        providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.map { text ->
            Properties().apply { load(text.reader()) }.getProperty("tunerkit.dir") ?: ""
        }
    )
    .orNull?.takeIf { it.isNotBlank() }

val checkoutTunerKit = tasks.register<CheckoutTunerKitTask>("checkoutTunerKit") {
    group = "build"
    description = "Checks out TunerKit from GitHub at tunerkit.revision, into .tunerkit/."
    repository.set(providers.gradleProperty("tunerkit.repository"))
    revision.set(providers.gradleProperty("tunerkit.revision"))
    checkoutDir.set(rootProject.layout.projectDirectory.dir(".tunerkit/TunerKit"))
}

val tunerKitDir: Directory = rootProject.layout.projectDirectory.dir(localTunerKit ?: ".tunerkit/TunerKit")
val home = System.getProperty("user.home")

/** JDK 25, which swift-java's plugin needs; the app itself compiles to Java 17. */
val swiftJavaHome: Provider<String> = providers.gradleProperty("tunerkit.javaHome")
    .orElse(providers.environmentVariable("TUNERKIT_JAVA_HOME"))
    .orElse(providers.exec { commandLine("/usr/libexec/java_home", "-v", "25") }
        .standardOutput.asText.map { it.trim() })

val buildSwiftBridge = tasks.register<SwiftBridgeTask>("buildSwiftBridge") {
    group = "build"
    description = "Builds TunerKit's Android bridge with the Swift SDK for Android."
    if (localTunerKit == null) dependsOn(checkoutTunerKit)
    bridgeDir.set(tunerKitDir.dir("AndroidBridge"))
    swiftSources.from(
        tunerKitDir.file("Package.swift"), tunerKitDir.dir("Sources"),
        tunerKitDir.file("AndroidBridge/Package.swift"), tunerKitDir.file("AndroidBridge/Package.resolved"),
        tunerKitDir.dir("AndroidBridge/Sources"),
    )
    swiftly.set(setting("tunerkit.swiftly") { "$home/.swiftly/bin/swiftly" })
    swiftVersion.set(providers.gradleProperty("tunerkit.swiftVersion"))
    apiLevel.set(providers.gradleProperty("tunerkit.apiLevel"))
    abis.set(swiftAbis.mapValues { (_, v) -> "${v.first}|${v.second}" })
    javaHome.set(swiftJavaHome)
    swiftSdkDir.set(setting("tunerkit.swiftSdkDir") { "$home/Library/org.swift.swiftpm/swift-sdks" })
    ndkDir.set(setting("tunerkit.ndkDir") {
        "$home/Library/Android/sdk/ndk/${providers.gradleProperty("tunerkit.ndkVersion").get()}"
    })
    jniLibsOutput.set(layout.buildDirectory.dir("generated/swift/jniLibs"))
    javaOutput.set(layout.buildDirectory.dir("generated/swift/java"))
}

/**
 * The release key, set in ~/.gradle/gradle.properties and never in this repo
 * (see README.md, "Test builds"). Null without one: release builds still
 * work, but come out unsigned.
 */
val signingStoreFile: String? = providers.gradleProperty("getn2n.signing.storeFile").orNull
val signingPassword: String? = providers.gradleProperty("getn2n.signing.password").orNull

android {
    namespace = "com.dcgray.getn2n"
    compileSdk {
        version = release(37)
    }
    // The NDK strips the Swift libraries' debug symbols when packaging.
    ndkVersion = providers.gradleProperty("tunerkit.ndkVersion").get()

    defaultConfig {
        applicationId = "com.dcgray.getn2n"   // same as the iOS bundle ID; permanent once on Google Play
        minSdk = providers.gradleProperty("tunerkit.apiLevel").get().toInt()
        targetSdk = 37
        versionCode = 2
        versionName = "1.0"

        ndk { abiFilters += swiftAbis.keys }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signingStoreFile != null) {
            create("release") {
                storeFile = file(signingStoreFile)
                storePassword = signingPassword
                keyAlias = "getn2n"
                keyPassword = signingPassword    // the same: keytool's PKCS12 stores have one password
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true    // BuildConfig.DEBUG gates ScreenshotMode
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.java?.addGeneratedSourceDirectory(buildSwiftBridge, SwiftBridgeTask::javaOutput)
        variant.sources.jniLibs?.addGeneratedSourceDirectory(buildSwiftBridge, SwiftBridgeTask::jniLibsOutput)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.window)    // where a foldable's hinge is
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
