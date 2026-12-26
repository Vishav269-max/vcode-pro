# Vcode Pro

**Build from your pocket.** A local-first Android coding agent: bring your own model key — or use the built-in offline demo — pick a workspace, describe what you want, and watch the agent read, write and patch real files and run commands with your approval.

Vcode Pro is a clean-room rebuild of the core loop of the reference Android coding-agent app described in [`replica/recon.md`](replica/recon.md). None of that app's code, assets, copy, prompts, provider list, colours, icons or branding are used.

![Vcode Pro brand card](replica/brand/social-card-1200x630.png)

_Brand render, not an app screenshot._

## Download and install

| | |
| --- | --- |
| APK | [`dist/VcodePro-1.0.apk`](dist/VcodePro-1.0.apk) |
| Package | `com.vcodepro.app` |
| Version | 1.0.0 (1) |
| SDK | min 26 (Android 8.0), target / compile 37 |
| Size | 8,793,057 bytes (8.4 MB) |
| SHA-256 | `93535119f5d96060c583139e7e2f80d41e31699c15e035487607937e435a4ca3` |
| Signing | Android debug key (installs directly; **not** a Play-ready key) |

Install over USB with `adb install -r dist/VcodePro-1.0.apk`, or copy the APK to the phone and open it. No account, no onboarding, no network call on first launch: it opens on the offline demo with a "Starter project" workspace.

To connect a real model: open a chat or **Settings → Models & providers**, pick a provider, paste an API key and tap **Save & use**. Keys never leave the device except in requests to that provider's base URL. Ollama and LM Studio presets talk to `127.0.0.1` on the device (or edit the base URL for a LAN machine).

## What works in 1.0

| Area | What you get |
| --- | --- |
| Chats (S01) | Search by title or message text, workspace + mode subtitle, relative time, delete with confirmation, empty/no-results states. Sessions persist locally. |
| Agent chat (S02) | Build and Plan modes, prompt composer, progress summary, tool cards with expandable output, inline errors, stop button, per-session undo, approval dialog (Allow once / Always allow / Deny). |
| Model picker (S03) | Searchable bottom sheet of ready / needs-key / offline providers with active check and a direct link to manage models. |
| Settings (S04) | Auto-approve file edits (on by default) and commands (off by default); links to models, skills, appearance and about. |
| Models & providers (S05, S06) | 13 presets + unlimited custom endpoints. Protocols: OpenAI-compatible Chat Completions, Anthropic Messages, Google Gemini `generateContent`, offline demo. Editor validates URL, model and key; API key is masked and redacted from errors. |
| Workspace files & editor (S07, S08) | Create and switch app-private workspaces, browse a recursive file tree with sizes, create files, edit with a monospace editor and dirty indicator, save, run a command from the sheet under the same approval rules. |
| Skills (S09) | Named custom instructions appended to the real system prompt; delete with confirmation. |
| Appearance (S10) | Dark (default), light or system theme; opt-in Material You dynamic colour on Android 12+. |
| About (S11) | Version, local-first principles, bundled licences and a plain-language privacy note. |

**Agent tools:** `list_files`, `read_file`, `write_file`, `replace_in_file`, `run_command`, `fetch_url`. The model proposes calls; the app validates paths, gates writes and commands behind approval, records undo data for edits, and feeds results back for up to 6 model rounds. Plan mode blocks writes and commands with a visible notice. Switching modes is blocked while a run is active.

**Providers:** offline demo, OpenAI, Anthropic, Google Gemini, OpenRouter, Groq, Mistral AI, xAI, DeepSeek, Together AI, Cerebras, Ollama (local) and LM Studio (local), plus custom endpoints.

**Offline demo (no key):** a deterministic, clearly labelled template engine. It scaffolds a weather dashboard, to-do app, landing page, single HTML page or Python starter; lists workspace files; runs a small whitelisted set of read-only commands; answers Plan mode with a numbered plan and runs a planned starter when you switch to Build and say "go ahead". Anything else gets an honest explanation of what the demo can do and how to connect a real model. It is not a general LLM.

## Screens

S01–S11 are implemented in Jetpack Compose — see the mapping in [`replica/recon.md`](replica/recon.md) and status in [`replica/features.csv`](replica/features.csv). Clone screenshots were not captured because this build environment has no emulator or device; that gap is tracked in [`replica/build-log.md`](replica/build-log.md).

## Out of scope for 1.0

These appear in newer listings of the reference app and are recorded as `skip` in `replica/features.csv`, not claimed as done:

- Video Studio / timeline / effects / export and AI video chat
- Linux subsystem, on-device APK/Gradle builds, browser/SSH client
- Hosted free-model hub or the reference app's 200+ provider catalogue (Vcode Pro has 12 curated public presets + custom endpoints)
- MCP servers, hosted web search, image attachments, custom slash commands, account login

## Security and privacy notes

- **Local only:** state lives in app-private storage at `filesDir/state.json`; workspaces live under `filesDir/workspaces/<slug>/`. There is no server, analytics or telemetry. Only permission requested: `INTERNET`.
- **API keys at rest:** stored in `state.json` inside app-private storage, **not encrypted**. They are masked in the UI and redacted from error messages. Android backup and device transfer are disabled for app data.
- **Cleartext traffic is allowed** (`usesCleartextTraffic=true`) so local Ollama / LM Studio endpoints on `http://127.0.0.1` or a LAN address work. A consequence is that custom `http://` remote endpoints also work; prefer `https://` for remote providers.
- **Tool safety:** tool paths are canonicalised and must stay inside the workspace root. Writes are capped at 512 KB, reads at 16,000 characters, command output at 20,000 characters, commands time out after 45 seconds, and `fetch_url` is http/https only with 20 second timeouts and a size cap.
- **Stop semantics:** stopping a run stops the agent loop. A write or command already executing finishes and is recorded (with undo data for writes) so a file never changes without a visible step; a command already running can still make changes outside the undo stack. The stop notice asks you to review the steps when any had started.
- **Name caveat:** "Vcode Pro" has existing software products with similar names and `vcode.pro` is registered. No trademark clearance was performed; see [`replica/brand.md`](replica/brand.md) before publishing.

## Build from source

Requirements: JDK 17+, Android SDK with platform 37 and matching build-tools. Toolchain pinned in `gradle/libs.versions.toml`: AGP 9.5.1, Kotlin 2.4.21, Compose BOM 2026.09.00, Gradle wrapper 9.9.0.

```bash
./gradlew :app:testDebugUnitTest --console=plain   # JVM tests
./gradlew assembleRelease --console=plain           # builds app/build/outputs/apk/release/app-release.apk
```

In the bundled container toolchain the same commands run through `adev './gradlew ...'`. Release is not minified (`isMinifyEnabled = false`) and is signed with the debug keystore so it installs directly; replace the signing config before publishing.

## Tests and checks

53 JVM tests cover the offline demo planner, approval and Plan-mode gating, tool path containment and undo, step limits, stop-while-running-tool integrity, provider wire formats for OpenAI / Anthropic / Gemini, auth headers, HTTP errors and key redaction, mock HTTP agent loops, and `state.json` round trips. All 53 pass. The release build runs Android Lint's fatal checks (`lintVitalRelease`) and passed. The brand sweep reports the tree clean of the reference app's name, domain and colours. There is **no** instrumentation or on-device UI test run here (no emulator/device available); provider traffic was tested against local mock servers, never live provider APIs.

## Repository layout

```text
app/                  Android app (Kotlin, Jetpack Compose, Material 3)
  src/main/java/com/vcodepro/app/
    agent/            AgentRunner, DemoPlanner, ProviderClient, ToolRunner, ToolExecutor
    data/             Models, ProviderPresets, StateCodec, AppStore
    ui/               Theme, shared components, Markdown renderer, screens/
  src/test/java/      JVM unit tests
dist/                 VcodePro-1.0.apk
licenses/             Font and icon licences
replica/              Recon map, feature matrix, architecture, schema, brand, build log
  brand/              Original SVG/PNG mark, favicon, lockup, store icon, social card
  design/             Design tokens, Tailwind config, components
  screens/            Reference screenshots (research only, never shipped)
```

## Credits and licences

- Fonts: Manrope and JetBrains Mono, SIL Open Font License 1.1 (`licenses/OFL-*.txt`).
- Icons: [Lucide](https://lucide.dev), ISC License (`licenses/Lucide-ISC.txt`).
- Brand mark, `replica/brand/` assets and all app copy are original to this project.
- Reference screenshots in `replica/screens/` remain the property of their original publisher and are kept only as research notes; they are not compiled into the APK.
