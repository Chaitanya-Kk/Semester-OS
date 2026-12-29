# Deferred local AI and Hugging Face model manager

**Status:** architectural specification for a later release. The core release does not implement Hugging Face browsing/downloads and must not depend on an LLM. The optional experimental LiteRT backend is segregated from the default Gradle dependency graph.

## Target hardware requirements

At installation or benchmark time, inspect the connected Android device's actual SoC, supported accelerator backends, ABIs, physical RAM, available storage and Android version. Treat virtual RAM expansion as storage-backed rather than equivalent physical RAM. Do not assume GPU or NPU support from a chipset marketing claim; verify the runtime, model artifact and phone in actual tests. Respect battery, thermal and storage limits. No guaranteed tokens/sec claim.

## Model selection is deferred

The user may choose Gemma, Qwen, another suitable base or fine-tuned model. "Any model" means any model *actually supported by an installed inference backend*, not any repository file. Start with 1–2B or a mobile-optimized effective 2B model; benchmark a compatible 4B-class model only if RAM and storage permit. Gemma 4 E2B and E4B have documented LiteRT-LM mobile packages; Qwen has compatible exports with version-specific requirements. Do not mandate a model or a particular quantization. Never automatically download weights.

Runtime adapters:
- LiteRT-LM: `.litertlm` artifacts with supported architecture, quantization and minimum runtime version. Google ecosystem-friendly initial option; CPU first, GPU compare after stable execution. NPU only with explicitly supported SoC/runtime/compiled artifact and confirmed device test.
- llama.cpp is an optional future adapter for GGUF, selected separately if desired; no assertion that `.gguf` runs under LiteRT. On Android, native libraries/ABI and context/quantization compatibility must be verified. Do not bundle both runtimes unnecessarily.
- Cloud: optional external HTTPS endpoint, explicit user confirmation, own provider credentials. Not a substitute for local model download.

## Architecture contract

```
Model catalog / custom repository selection
    │ metadata only, explicit user action
CompatibilityRegistry -> DownloadManager -> Verified local model store
    │                                           │
    └─ reject unsupported format/version       └─ ModelHandle -> LocalInferenceBackend
                                                      │
Study prompt and retrieved context -> TutorCoordinator -> reply / proposed changes
```

`LocalInferenceBackend` must expose capability metadata, load/unload, generate/stream/cancel, model identity and safe error states. The core study DB has no dependency on an engine. Upgrade to richer API after first build. Only one active model loaded at a time; release it when memory pressure, screen inactivity or app background warrants. Keep user history in the study database. Context sizing should include prompt, retrieved excerpts, recent history and output budget, using model tokenizer/token counting where supported. Do not send whole PDFs to a small model; retrieve chunks with source references. Never let model output directly mutate tasks, grades or study data without review.

## Hugging Face manager — required behavior after core acceptance

1. User may choose a curated list or enter an exact Hugging Face repository ID. Fetch repository/eligible artifact metadata from official Hugging Face Hub APIs; verify current APIs/docs before coding. Display repo owner/name, card/license, revision, artifact, exact byte size, format, estimated RAM only when measured or clearly labeled, minimum backend version, and local free space. Do not scrape or download arbitrary artifacts, execute repository code or use remote code.
2. Select a specific model file and immutable revision/commit. A repository may contain multiple formats; list only artifacts compatible with the selected runtime. Require explicit user consent for large download; use Wi-Fi preference if desired; never background-download models by default.
3. Handle gated repositories honestly, including license acceptance. Direct user to accept legitimate provider terms; don't bypass gating or assume credentials. If access token is needed, ask for a scoped read token, store securely in Android Keystore-backed storage, never include token in study/export state, logs, prompts, URLs or public repos. Do not send tokens to a redirected untrusted host; use official Hub client or verified download domains and correct auth scoping.
4. Storage safety: check `StatFs` available bytes before start/retry. Account for temporary `.part`, old weight file, source copy if importing, runtime cache and at least a configurable 3–5 GB free-space reserve; fail early with a clear message before damaging existing models. Download directly into app-private staging, resume only when content range/revision matches, report progress/cancel/pause and recover from interruption. Avoid two permanent copies; do not delete external source files automatically.
5. Verify expected file size and SHA-256 when publisher/Hub metadata provides it; if not available, record the limitation, compute a local hash, and distinguish local hash from publisher-verified artifact. Only atomically install after content and compatibility checks; preserve the current working model on error. Fail closed on mismatch. Do not auto-upload user data. Store trusted manifest `{repoId, revision, filename, byteSize, sha256, format, backend, minRuntime, installedAt, testStatus}` separately from user study backups.
6. Model settings: installed list, active model, local/imported vs downloaded, test compatibility, inactive model deletion with confirmation, unload, switch backend, choose context and backend only when supported. Unavailable runtime -> clear inactive/error state; deterministic study features never blocked. Optional cloud fallback always requires a separate explicit request.
7. Local inference is loaded only for a user-initiated tutoring request. Enforce bounded prompt/output; allow cancellation; display cold load, first-token latency, prompt and decode throughput, errors and thermal/memory status if supported. Avoid model warm-up when launching app or scheduling reminders.

## Model evaluation gate

Before selecting a permanent default on the connected Android device, conduct the same fixed prompt tests for each candidate using text-only mode and a 2,048-token context initially; if stable, repeat at 4,096. Test 128/256 generated tokens; record exact model revision/quant, build/runtime version, backend, measured process PSS, cold load, time to first token, prefill/decode speed, crash/thermal/battery behavior across repeated trials and a 10-minute mixed usage session. Do not extrapolate Galaxy or desktop numbers to this phone. Confirm local mode in airplane mode. Use the user's chosen model only after verifying good source-grounded questions, concise explanations, non-hallucinated syllabus extraction, robust JSON proposals and handling uncertain answers. Separate performance from correctness. If a fine-tune sacrifices study quality, prefer a stronger baseline.

Acceptance: model download/import and integrity checks work; offline generation works; source text stays local unless cloud consent; switching model or engine preserves every class, note, task and review; invalid file/download fails harmlessly; no background AI work. The first model-free release remains installable on its own.
