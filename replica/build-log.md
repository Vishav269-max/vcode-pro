# Build log: Vcode Pro 1.0.0

Date: 2026-12-26. Scope: the core AI coding-agent loop, screens S01–S11. Reference app is recorded in `recon.md`; no original code, assets, copy, prompts, designs or colours were used.

## Screens

| ID | screen | status | what is missing / limits | what was harder than expected |
| --- | --- | --- | --- | --- |
| S01 | Chats | done | Clone screenshot not captured (no emulator). | Keeping search, delete confirm and relative timestamps in step with a single immutable state store. |
| S02 | Agent chat | done | Clone screenshot not captured. Replies are not streamed token by token; the bubble shows "Working through it…" until a full response arrives. In-flight tools finish and are recorded on Stop. | One tool pipeline for four very different model protocols; suspending an approval without leaking or hanging the job; keeping disk state and tool cards consistent when Stop lands mid-tool. |
| S03 | Model picker sheet | done | Clone screenshot not captured. Shows presets + custom providers; no remote model listing per provider. | Making ready / needs-key / offline states readable in one list. |
| S04 | Settings | done | Clone screenshot not captured. | None notable. |
| S05 | Models & providers | partial | 13 presets (offline demo + 12 public endpoints) and unlimited custom endpoints, not the reference app's 200+ catalogue or hosted free-model hub. No clone screenshot. No live "test key" call; the first chat surfaces provider errors. | Keeping active-provider state valid when providers are edited or deleted. |
| S06 | Provider editor | done | Clone screenshot not captured. Validation is local (URL scheme/host, model, key requirement); reachability is proven on first use. | Field-level errors that do not wipe a typed API key. |
| S07 | Workspace files | done | Clone screenshot not captured. Workspaces are app-private folders, not arbitrary shared-storage folders (no storage permission). | Recursive tree sizing, refresh after agent edits, and command sheet sharing the approval rules. |
| S08 | File editor | done | Clone screenshot not captured. Plain monospace text editor: no syntax highlighting, no line numbers, 512 KB save cap. | Dirty-state handling on back navigation and save errors. |
| S09 | Skills | done | Clone screenshot not captured. Add and delete only; no inline edit of an existing skill. | None notable. |
| S10 | Appearance | done | Clone screenshot not captured. Dynamic colour is opt-in and only offered on Android 12+. | Keeping the custom mint palette intact when system dynamic colour is unavailable or switched off. |
| S11 | About | done | Clone screenshot not captured. | Making the unencrypted-key and cleartext notes readable without hiding them. |

Out of scope and not built: S12 (Video Studio / AI video chat), S13 (Linux subsystem / on-device APK build / browser / SSH). All are rows with `clone=skip` in `features.csv`.

## Milestones

| milestone | content | status |
| --- | --- | --- |
| M1 | Compose shell, theme, tokens, fonts, Lucide icons, back stack, state persistence, primitives | done |
| M2 | Vertical slice: draft chat, offline demo engine, workspace folder, tool cards, approval dialog, undo | done |
| M3 | Real providers: presets, picker, editor, OpenAI-compatible + Anthropic + Gemini wire loops, error states | done (mock HTTP tests only; no live keys) |
| M4 | Workspace file tree, editor, new file, run-command sheet, fetch_url | done |
| M5 | Custom skills, approval toggles, theme + dynamic colour | done |
| M6 | Tests, release APK, brand assets, sweep, README, build log | done |

## Feature matrix

`features.csv`: 43 rows — **31 yes, 1 partial, 4 no (all `could`, out of scope), 7 skip**. Of 19 `must` rows: 18 yes, 1 skip (hosted free models / provider hub, deliberately not cloned). No `must` or `should` row is `no`.

## Verification

| check | command | result |
| --- | --- | --- |
| JVM unit tests | `adev './gradlew :app:testDebugUnitTest --console=plain'` | BUILD SUCCESSFUL in 2m 1s; **53 tests, 0 failures, 0 errors, 0 skipped** (AgentRunnerTest 10, DemoPlannerTest 9, ProviderWireTest 15, ToolRunnerTest 13, StateCodecTest 6) |
| Release build | `adev './gradlew assembleRelease --console=plain'` | BUILD SUCCESSFUL in 5m 54s; `lintVitalRelease` included and passed |
| APK copied | `dist/VcodePro-1.0.apk` | 8,793,057 bytes; SHA-256 `93535119f5d96060c583139e7e2f80d41e31699c15e035487607937e435a4ca3` |
| Package identity | `apkanalyzer` + merged manifest | `com.vcodepro.app`, versionName `1.0.0`, versionCode 1, minSdk 26, targetSdk 37 |
| Signature | `apksigner verify --print-certs` | verifies; `CN=Android Debug` (debug key), cert SHA-256 `16342b3bfa72b95f83eb1c27440ef5b74d2c940ad9d15dc5a7bbe1737895008d` |
| Manifest | `app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml` | permissions: `INTERNET` + androidx-internal `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`; `allowBackup=false`, `fullBackupContent=false`, `dataExtractionRules`, `usesCleartextTraffic=true`; single exported launcher `MainActivity` |
| Contrast | `python3 .../replica-design/contrast.py replica/design/tokens.json` | 58 pairs, 0 failing AA |
| Brand sweep | `python3 .../replica-brand/sweep.py . --config replica/brand.json` | exit 0 — "Clean. Nothing of the original's name, domain or colours found." |
| APK string scan | `unzip -p dist/VcodePro-1.0.apk classes.dex classes2.dex resources.arsc AndroidManifest.xml \| grep -a -i -c ...` | `clozed` 0, `aidevgenius` 0, `com.clozed` 0, `CLOZED` 0; `Vcode Pro`, `Vcode Local Demo`, `com.vcodepro.app` present |
| Brand assets | `python3 replica/brand/make_brand_assets.py` | `replica/brand/` mark SVG, favicon SVG/PNG, 48/192/512 icons, opaque 1024 store icon, 1265x480 lockup PNG + SVG, 1200x630 social card |

Tests added on 2026-12-26:
- `AgentRunnerTest.stopWhileToolRunsRecordsTheCompletedStepAndNoFinalAnswer` — starts a slow provider-requested command, cancels the job mid-run, and asserts the command's file write is still recorded as a completed step, with no final answer and no second model round. This drove the `NonCancellable` tool-execution + cancellation-check hardening in `AgentRunner.kt`.

What tests cover: offline planner intents and honesty for unknown prompts; Plan mode; approval allow/always/deny; include/exclude skills in the real system prompt; provider wire request/response fixtures for all three protocols (including tool schemas and auth headers/paths); loopback mock HTTP tool loops; HTTP error redaction; path containment and undo; write/read/output caps; state codec and normalisation; stop-during-tool.

## Build history

- 2026-12-25: project scaffold, tokens, assets, core Kotlin, screens and first 52 JVM tests compiled/passed in debug.
- 2026-12-26: release build initially stalled/terminated when run in the background and the session paused; reran in foreground. First clean build chain produced APK before the stop hardening; after adding the stop-in-flight fix and test, reran tests (2m 1s) and `assembleRelease` (5m 54s) to produce the shipped `dist/VcodePro-1.0.apk`.
- Warnings left in place (non-fatal): unused imports, a few non-exhaustive `when` warnings in `ProviderClient.kt` over `Any?` subjects, one unnecessary safe call in `ProviderEditorScreen.kt`. No lintVital errors.

## Not done / known gaps

- **No emulator or device run:** nothing was installed or launched on Android; UI behaviour, gestures, keyboard handling, process death and real network I/O on-device are unverified by execution. Verification is compile + 53 JVM tests + static review + lintVital.
- **No clone screenshots** in `replica/clone-screens/` and no `replica-diff` visual comparison.
- **No live provider calls:** OpenAI, Anthropic and Gemini were exercised against local fixture/mock servers only. Model IDs in presets may age; users can edit them.
- **Release signing:** debug key, `isMinifyEnabled=false`; Play Store upload needs a real release keystore and a signing config.
- **Name/domain:** Vcode Pro has naming conflicts and `vcode.pro` is registered; not legally cleared (see `brand.md`).
- **Local demo is not an LLM** and only handles its listed starter intents; unknown prompts say so.
- **Settings scope:** auto-approve edits defaults on, commands off; no per-workspace approval rules.
- **Cleartext + unencrypted keys:** deliberate tradeoffs, documented in README and `architecture.md`.

## Next if this continues

1. Install the APK on a real device or emulator; smoke-test S01–S11 and capture clone screenshots for `replica-diff`.
2. Run one live request per provider protocol with the user's own test keys, including an approval-gated write and an undo.
3. Replace debug signing with a release keystore before any distribution; resolve the brand/trademark question first.
