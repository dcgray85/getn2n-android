# The Swift bridge: JNI calls into these classes by name, so R8 must keep them.
# The first two are SwiftKitCore's own consumer rules (its sources are compiled
# into the app, so its packaged rules don't come along).
-keep class org.swift.swiftkit.** { *; }
-keep interface org.swift.swiftkit.** { *; }
-keep class com.dcgray.tunerkit.** { *; }
-keep interface com.dcgray.tunerkit.** { *; }
