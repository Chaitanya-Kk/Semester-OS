# SemesterOS engineering handoff

## Non-negotiable sequencing
1. Build and install the **core app** with the default `:app:assembleDebug` command. No LLM, model weights, HF token or AI-runtime dependency required. Do not start AI integration before core acceptance.
2. Test all offline study workflows, fix bugs, add priority academic features only after stable basic app (PRODUCT_SPEC.md). Return evidence, not promises.
3. Implement the deferred ModelManager and swappable backend only when requested after core stability (MODEL_MANAGER_SPEC.md). The user will select models separately.

Keep source behavior and package ID `com.semesteros.app`; preserve private storage and original data between versions. Retain signing continuity for updates. No fake syllabus, timetable, credit counts or external data. Do not replace the app with a generic task tracker or cloud-only chat. Core calculations, reminders and recall scheduling must not use model inference.

Treat imported notes and generated outputs as untrusted; escape displayed text and require review before making updates. Keep API/HF secrets outside backups, logs, prompts, and WebView state. No automatic model downloads or cloud sending. No dependency on paid APIs or internet at runtime for core.

Use current official Android/LiteRT/Hugging Face docs for any dependency/API changes. Verify all build and runtime versions on actual device. No unsupported promises about NPU, model compatibility, latency or memory. Run `node tests/core.test.cjs`, check JS syntax, run actual Android compile and install, and exercise core acceptance tests. The prior Playwright mock is not a substitute for Android verification. Do not call a debug APK production-ready.
