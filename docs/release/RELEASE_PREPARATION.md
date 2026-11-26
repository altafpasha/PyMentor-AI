# PyMentor AI — Final QA & Release Preparation

> **Target Release:** v1.0.0 (Production Candidate)  
> **Status:** Ready  

---

## 1. Build Verification & Packaging Configuration

- **Minimum SDK:** 26 (Android 8.0 Oreo) — Ensures 99%+ global device compatibility while retaining modern POSIX process APIs and Vulkan 1.1 support.
- **Target / Compile SDK:** 35 (Android 15)
- **JVM Target:** 21 (Modern Java LTS)
- **Native ABI Architectures:** `arm64-v8a` (Primary performance target with NEON SIMD) and `x86_64` (Emulator support).

---

## 2. Proguard & Code Shrinking Rules (`proguard-rules.pro`)

```proguard
# Jetpack Compose
-keepclassmembers class * extends androidx.activity.ComponentActivity {
    <init>(...);
}

# Kotlin Serialization
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# MobileLLM Native Bridge & JNI Exports
-keep class com.pymentor.ai.runtime.MobileLlmNativeBridge {
    native <methods>;
}
-keep class com.pymentor.ai.runtime.NativeTokenCallback { *; }

# Room SQLite
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
```

---

## 3. Definition of Done (DoD) Checklist

- [x] On-device hardware detection (CPU, RAM, ARM64, NEON, Vulkan, thermals)
- [x] Explainable device capability tiering (Entry, Low, Medium, High, Enthusiast)
- [x] Model catalog with realistic GGUF models & memory headroom recommendations
- [x] Resumable model downloader with SHA-256 verification and corruption prevention
- [x] Embedded C++ MobileLLM engine bridge with token streaming and atomic cancellation
- [x] Multi-mode AI Tutor (Learn, Explain, Debug, Code, Review, Progressive Hints)
- [x] Local Python runtime integration with stdout/stderr line streaming
- [x] Sandboxed execution with path traversal protection, timeout watchdog, and AI confirmation
- [x] Mobile IDE with Python syntax highlighting, line numbers, and keyboard symbol toolbar
- [x] Terminal and REPL console
- [x] 15-level offline curriculum and deterministic task challenge evaluator
- [x] Project management with templates, file creation, and safe deletion
- [x] AI code assistant with interactive Diff Review
- [x] AI benchmark harness measuring TTFT, TPS, and load duration
- [x] 100% offline verification in airplane mode
