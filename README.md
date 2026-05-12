# Gemma 4 On-Device Demo — LiteRT-LM

Companion code for the blog post **[Running Gemma 4 On-Device on Android: The Right Way with LiteRT-LM](https://fockerr.com/running-gemma-4-on-device-on-android-litertlm)**.

A minimal Android app demonstrating on-device LLM inference using:

- **[LiteRT-LM](https://ai.google.dev/edge/litert-lm/android)** (`com.google.ai.edge.litertlm:litertlm-android:0.10.2`)
- **[Gemma 4 E2B IT](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm)** — 2.59 GB, Apache 2.0, no HuggingFace gate

The UI is intentionally minimal — a list of sample journal entries and a single button. Tap it, the app downloads Gemma 4 E2B on first run, then streams a summary + action items directly on device with no cloud call.

---

## How it works

```
MainActivity
    └── JournalAssistantScreen (Compose)
            └── JournalAssistantViewModel
                    ├── ModelRepository   — download + cache model (~2.6 GB)
                    └── GemmaEngine       — LiteRT-LM Engine + Conversation
```

Key differences from the MediaPipe / Gemma 3 approach:

| Old (MediaPipe)                     | New (LiteRT-LM)                          |
|-------------------------------------|------------------------------------------|
| `LlmInference` + `ProgressListener` | `Engine` + `Conversation` + `Flow<Message>` |
| Manual `<start_of_turn>` template   | `ConversationConfig(systemInstruction=…)` |
| `Float` sampler params              | `Double` sampler params                  |
| `.task` model format                | `.litertlm` model format                 |
| Kotlin 2.1.x compatible             | Requires Kotlin **2.3.0+**               |

---

## Requirements

- Android **minSdk 26** (Android 8.0)
- Device with **8 GB+ RAM** recommended (Pixel 8+, Samsung S24+)
- ~**2.6 GB** free storage for the model file
- Internet connection for the one-time model download

---

## Setup

### 1. Clone

```bash
git clone https://github.com/fockeRR/gemma4-litertlm.git
cd gemma4-litertlm
```

### 2. Configure

```bash
cp gradle.properties.template gradle.properties
```

Edit `gradle.properties` if you need a HuggingFace token (not required for Gemma 4 E2B — it's Apache 2.0 and publicly accessible).

```bash
cp local.properties.template local.properties   # or create manually:
echo "sdk.dir=$ANDROID_HOME" > local.properties
```

### 3. Build and run

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n eu.michalu.gemma4litertlm/.MainActivity
```

Or open the project in Android Studio and run it directly.

---

## First run

On first tap of **"Summarise with Gemma 4"**, the app downloads `gemma-4-E2B-it.litertlm` (~2.59 GB) from HuggingFace to `context.filesDir`. This is a one-time download; subsequent runs load from disk.

---

## Project structure

```
app/src/main/kotlin/eu/michalu/gemma4litertlm/
├── MainActivity.kt               — entry point, wires ViewModel
├── GemmaEngine.kt                — LiteRT-LM Engine wrapper
├── ModelRepository.kt            — model download + cache (manual redirect handling)
├── JournalAssistantViewModel.kt  — UiState + download + inference orchestration
├── JournalAssistantScreen.kt     — Compose UI
└── DownloadState.kt              — sealed interface for download progress
```

---

## Notes

**Why manual redirect handling?** HuggingFace returns a `302` redirect to a CDN. `HttpURLConnection` with `instanceFollowRedirects = true` drops the `Authorization` header on the redirect, causing a 401 on the CDN. We set `instanceFollowRedirects = false` and follow manually.

**Why Kotlin 2.3.0?** LiteRT-LM 0.10.x is compiled with Kotlin 2.3 metadata. Using Kotlin 2.1.x produces a compile error: *"The actual metadata version is 2.3.0, but the compiler version 2.1.0 can read versions up to 2.2.0"*.

**`Message.text` doesn't exist.** Text tokens come via `message.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }`.

---

## License

Apache 2.0 — see [LICENSE](LICENSE).
