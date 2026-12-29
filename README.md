# SemesterOS v0.2 — App-first Android project

## Start here

SemesterOS is an offline-first academic study cockpit. The default SGPA target is 9.50, and the student can privately enter their previous credits and grade points in Settings. No personal academic record, syllabus, exam dates, course credits or study progress is bundled.

**Build the core app first.** Do not configure, download, integrate or benchmark any LLM until the default core APK has been compiled, installed and verified. All important academic functions are independent of the model runtime, even at build time.

- `AI_STUDIO_HANDOFF.md`: exact AI Studio implementation/compilation brief.
- `PRODUCT_SPEC.md`: workflow, release gates, and acceptance tests.
- `MODEL_MANAGER_SPEC.md`: deferred Hugging Face integration, local model portability and testing plan.
- `AGENTS.md`: engineering constraints for continuing the project.

## Build instructions

Use Android Studio, Google AI Studio Build mode with native Android support, or another Android-capable environment. The default build uses Kotlin, the Android Gradle plugin, a bundled mobile HTML/CSS/JS interface and Android native document/OCR services. It is an APK, not a hosted website. JDK 17+, SDK 36, Gradle 8.13 are the starting build configuration. Generate the Gradle wrapper if missing:

```shell
gradle wrapper --gradle-version 8.13
./gradlew :app:assembleDebug
```

Windows uses `gradlew.bat`. The APK should appear under `app/build/outputs/apk/debug/`. In AI Studio, use its native Android build/preview and connected-device install flow where available. If it cannot ingest a ZIP, extract it and import the project via a private GitHub repo using supported import. Do not put personal notes, secrets or model files in a public repository.

The default `semesterLocalAi` build property is false. There is **no LiteRT-LM dependency in the default dependency graph**, assuming normal Gradle evaluation. Source sets `src/coreOnly/java` and `src/localAi/java` supply mutually exclusive implementations of the `LocalInferenceBackend` interface. The latter is an experimental carryover from v0.1, not part of the core release. Optional future build command (only after core acceptance):

```shell
./gradlew :app:assembleDebug -PsemesterLocalAi=true
```

This optional build preserves the same application ID and data schema. Retain signing continuity to upgrade in-place. Do not uninstall a working APK simply to switch runtime; back up first.

## Daily workflow (no model required)

1. Add subjects and official credit weights; import real syllabus files.
2. Import lecture PDFs, scanned PDFs, slides or notes. Read the resulting page-labeled Markdown and export to any external AI if desired.
3. Add or import topic checklists, assignment deadlines and recall cards. To use another AI, export a contextual prompt, then paste its structured JSON suggestions and confirm them before saving.
4. After each class, log actual topic/subject and duration. Use the daily due-card queue. Reveal an answer only after attempting recall; rate Again/Hard/Good/Easy.
5. On the weekend, run a deterministic prioritized drill of up to 15 cards based on due date, current-week subjects and lapses. It needs a manually created or imported deck, not a model. Separately export a richer AI weekly practice prompt when desired.
6. Use grade forecasting to target 9.50 across credit-weighted subjects. This is a forecast, not an official marksheet or an invented grade conversion scale.
7. Export a JSON backup and optional Markdown study context. Keep the original source files on your phone separately; the app stores extracted text rather than the original document binaries.

## Present source features and architecture

```
Android Activity + native Storage Access Framework + bundled mobile UI
  ├─ core.js: deterministic academics domain (no network or model)
  │   ├─ subjects/topics, tasks, study sessions
  │   ├─ daily review scheduling, weekly recall deck
  │   ├─ weighted grade projection
  │   └─ prompt/context building + reviewed proposal parser
  ├─ StudyDocuments.kt: local PDF/Office/text extraction + ML Kit OCR
  ├─ AtomicFile: private JSON storage; backup/restore/export
  ├─ Tutor.kt: an optional cloud adapter and key security (default OFF)
  └─ LocalInferenceBackend: default no-op / optional experimental LiteRT-LM
      └─ future ModelManager + eligible Hugging Face artifacts
```

Export-only tutoring is the default. The cloud adapter remains available as an explicit opt-in, requiring the student's own API key and HTTPS endpoint. Cloud sends a user-approved question, retrieved source excerpts, and brief chat history. No automatic fallback. App data and model weights are independent; Android Keystore encryption is used for the cloud API key, and the key is excluded from exported backups. Native web view navigation is restricted to bundled assets.

## Verification

- **Passed here:** Node tests for scheduling, dates, grade projections, retrieval, weekly recap, schema validation, structured proposal validation, app-first export default and weekly practice deck; JavaScript syntax tests; static check that common source has no LiteRT-LM imports and default Gradle dependency is conditional.
- **Pending:** Android Gradle/Kotlin compilation and debug APK; real file picker, native PDF extraction and OCR, phone UI/insets, storage/export and process-restart validation. The current workspace does not have the Android SDK/Gradle or an available Chromium executable. `tests/ui.test.cjs` provides a mocked Android-bridge mobile UI integration test but has not successfully run here. In a suitable environment: `npm install`, `npx playwright install chromium`, `npm run test:ui`.
- **Not implemented yet:** scheduled Android notifications, calendar/recurring tasks, structured exam grading, Hugging Face downloads and catalog, automated model compatibility checks, streaming/cancellation and GPU benchmarking. These are deliberately sequenced in the handoff, not claimed as finished.

Large imports: 80 MB/file, up to 30 files per selection, 300 PDF pages, OCR up to 50 sparse pages, one million extracted characters, 35 MB private JSON state. OCR is Latin-script only; tables, diagrams, equations and multilingual text require verification. This is a source prototype, not a tested installed APK.

## Priority order

- **Release A (P0):** compile and install the offline core; fix Android dependencies and real device workflow bugs, no model download.
- **Release B (P1):** improve study experience: local reminders, deadline calendar, weekend scheduling, weak areas and written-exam drill workflows; test recurrence, notification permissions and backup migration. Still works fully without AI.
- **Release C (P2):** build a Hugging Face model manager with pinning, storage cap, integrity verification, consent and a pluggable backend. Choose the model only after hardware testing. Add GPU and model streaming later.

## Checked references for implementation

- Android Gradle compatibility: https://developer.android.com/build/releases/about-agp
- AI Studio Build mode: https://ai.google.dev/gemini-api/docs/aistudio-build-mode
- LiteRT-LM Android: https://developers.google.com/edge/litert-lm/android
- LiteRT-LM Kotlin API: https://github.com/google-ai-edge/LiteRT-LM/blob/main/docs/api/kotlin/getting_started.md
- PDFBox Android: https://github.com/TomRoush/PdfBox-Android
- Bundled ML Kit OCR: https://developers.google.com/ml-kit/vision/text-recognition/v2/android
