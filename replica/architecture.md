# Architecture: Vcode Pro (Android, local-first)

Reads `replica/recon.md` and `replica/features.csv`.
Date: 2026-12-25.

## Stack (one line)

Native Android in Kotlin + Jetpack Compose + Material 3, with no server and no account: local JSON state, app-private workspace folders, direct HTTPS calls to the user's chosen AI provider, and a deterministic offline demo engine.

| layer | choice | why |
| --- | --- | --- |
| app shell | Kotlin 2.4 + Jetpack Compose (BOM 2026.09.00), Material 3 | Same platform as the original APK; fast native UI; only libraries already proven in this toolchain. |
| navigation | Small stateful back stack in `AppRoot.kt` + `BackHandler` | Eight screens do not need a navigation dependency; keeps the APK small and the build offline-friendly. |
| state | `AppStore` holding one immutable `AppState` in a Compose `mutableStateOf` snapshot | Easy to persist atomically, easy to test pure reducer helpers, no DI framework. |
| storage | App-private JSON file `filesDir/state.json` + folder tree `filesDir/workspaces/<slug>/` | The original's value is real local files; JSON handles nested chats/tool traces without a schema migration for v1. |
| database reference | `replica/schema.sql` | Relational equivalent for a future sync/server phase; not executed by the Android app in v1. |
| network | `HttpURLConnection` + `org.json` + coroutines on `Dispatchers.IO` | No third-party HTTP stack; Android's built-in JSON avoids extra dependencies. |
| auth / identity | None. Local-first; no account. | Privacy policy pattern; nothing to sign up for. |
| secrets | API keys held only in app-private `state.json`, masked in UI, redacted from errors/logs | BYOK is the product. No key ever leaves the device except to the provider URL the user configured. |
| payments / email / jobs | None | Not part of the core loop; no server. |
| fonts / icons | Manrope + JetBrains Mono (SIL OFL 1.1), Lucide icons (ISC) | Open licences; no original assets. |

## Data model

On-device document model (serialized as `state.json`):

```
ProviderConfig  id, name, protocol(offline|openai|anthropic|gemini), baseUrl, model,
                apiKey, requiresKey, builtIn, accentSlot, supportsVision
AppSettings     theme(dark|light|system), dynamicColor, autoApproveEdits,
                autoApproveCommands, activeProviderId
Skill           id, name, instructions, createdAt
ChatSession     id, title, workspaceId, workspaceName, mode(build|plan), providerId,
                providerName, model, messages[], undoStack[], createdAt, updatedAt
ChatMessage     id, role(user|assistant), text, toolCalls[], status(complete|thinking|
                streaming|error|stopped), createdAt, errorText?
ToolCall        id, name, title, detail, output, status(running|awaiting_approval|
                completed|failed|denied), undoable
UndoEntry       path, previousContent? (null means the file was created), existed
```

Files on disk (app-private):
```
filesDir/state.json
filesDir/workspaces/<slug>/<project files>
```

Path safety: every relative tool path is resolved against the workspace root with `File.canonicalFile`; anything that escapes the root is rejected. Symlinks that escape are rejected because canonical paths are compared. File writes are capped at 512 KB per tool call; reads return at most 16,000 characters; command output is capped at 20,000 characters; commands time out after 45 seconds.

The reference relational schema in `replica/schema.sql` mirrors these records with UUIDs, owner placeholders, checks and indexes if this ever grows a sync backend. It is intentionally not run in v1.

## Agent loop

```
User prompt
  -> resolve active ProviderConfig
  -> if protocol == offline: DemoPlanner produces steps from the prompt
     else: provider request with tool definitions (list_files, read_file, write_file,
           replace_in_file, run_command, fetch_url)
  -> for each proposed tool call:
       read-only tools: execute immediately
       write/replace: require approval unless autoApproveEdits; blocked in Plan mode
       run_command: require approval unless autoApproveCommands; blocked in Plan mode
       Plan mode turns write/run calls into denied notices instead of executing
       approval suspends the loop on a CompletableDeferred resolved by the dialog
       write/replace capture an UndoEntry before touching disk
  -> feed tool result back to the provider; repeat up to 6 model rounds
  -> final assistant text saved to the session; state persisted after each change
```

Offline demo engine: deterministic, transparent templates based on keywords. Weather request -> self-contained weather dashboard page + README; landing/portfolio/website -> styled landing page + README; todo -> working localStorage todo app + README; Python/script -> Python file; HTML -> single-file page; list-files -> `list_files`; run command -> `run_command`; anything else -> an honest explanation of what the offline engine can scaffold and how to connect a real provider. Plan mode returns a numbered plan and writes nothing. It never pretends to be a general LLM.

Real providers: native tool schemas for OpenAI-compatible Chat Completions, Anthropic Messages, and Gemini generateContent. Tool arguments from models are parsed into the same `ToolCall` pipeline. Errors are returned as plain messages (HTTP status + short provider message); API keys are never included in errors.

## Routes / actions (no network server)

| action | trigger | who | input | output | flow |
| --- | --- | --- | --- | --- | --- |
| `startSession` | first send in draft chat | local user | workspace id, mode, provider id, prompt | new `ChatSession` id | F02 |
| `sendPrompt` | Send in S02 | local user | session id, text | updates messages/tool calls; persists | F02, F03 |
| `stopRun` | Stop in S02 | local user | session id | marks message stopped; cancels job | F02 |
| `resolveApproval` | approval dialog | local user | allowOnce / allowAlways / deny | resumes suspended tool call | F02 |
| `undoLast` | tool card / overflow | local user | session id | restores or deletes files, pops undo entry | F05 |
| `saveProvider` | S06 Save | local user | provider fields | validated ProviderConfig | F01 |
| `setActiveProvider` | S03/S05/S06 | local user | provider id | activeProviderId persisted | F01 |
| `deleteSession` | S01 kebab | local user | session id | session removed | F04 |
| `createWorkspace` | workspace sheet / S07 | local user | display name | slugged directory, listed | F02 |
| `saveFile` | S08 Save | local user | workspace id, relative path, text | file written | F02 |
| `createFile` | S07 New file | local user | workspace id, relative path | empty file written | F02 |
| `saveSkill` / `deleteSkill` | S09 | local user | name, instructions / id | skills updated | F06 |
| `runCommandFromSheet` | S07 Run command | local user | workspace id, command | command output after approval rule | F02 |
| `setTheme` / toggles | S04/S10 | local user | setting values | settings persisted | F07 |

Outgoing provider requests (only to the user's configured base URL):
- `POST {baseUrl}/chat/completions` — OpenAI-compatible (Bearer key when present).
- `POST {baseUrl}/messages` — Anthropic (`x-api-key`, `anthropic-version: 2023-06-01`).
- `POST {baseUrl}/models/{model}:generateContent?key=...` — Google Gemini.
- `GET {url}` — `fetch_url` tool, http/https only, 20 s connect/read timeout, response capped.

No webhooks, cron jobs or background workers in v1. Long runs stay in the foreground while the chat screen is alive; Android may stop them if the app is killed. This limitation is recorded in the build log.

## Hard parts

- **Provider tool-call protocol drift:** OpenAI, Anthropic and Gemini encode tool calls differently; each adapter normalizes to one internal step shape. Non-text content is ignored. Streaming is not implemented; the UI shows a thinking state until the full response arrives.
- **Approval while suspended:** a `CompletableDeferred<ApprovalDecision>` is stored per run, and the dialog resolves it. Cancelling the job resolves it as denied so nothing hangs.
- **Security of local execution:** app runs as its own uid, so `sh -c` can only touch app-private storage and whatever the app uid can read. No `MANAGE_EXTERNAL_STORAGE` permission, no access to other apps' data. Still, paths are canonicalized and URL fetching is limited to http/https.
- **Undo correctness:** overwrites store the previous bytes; created files store existence=false and are deleted on undo. Undo entries are session-local.
- **Stop vs in-flight tool:** once a tool starts, `executeCall` runs it and records `completeToolCall` under `NonCancellable`, then re-checks cancellation before the loop can continue. A write or command already executing therefore finishes and shows its real result (writes remain undoable) instead of being labelled denied with no undo entry. A command already running can still change files outside the undo stack, so the stop notice asks the user to review steps when any had started.
- **State growth:** state is rewritten after updates. Tool outputs are capped; chat history is stored whole. For v1 expected sizes are small (a few hundred messages).
- **Secrets:** `state.json` is app-private, not encrypted at rest. The About screen and architecture note say so; Android backup is disabled.
- **Offline demo honesty:** clearly badged "Offline demo"; templates cover common prompts only and say so when unsupported.
- **Cleartext local endpoints:** `usesCleartextTraffic=true` so Ollama/LM Studio on localhost/LAN can work. This is a deliberate BYOK developer-tool tradeoff.

## Build order

1. **M1 — shell and tokens (S01, S04, S10, S11 stubs):** Compose theme (dark + light + dynamic option), custom fonts, Lucide icons, tokens, state persistence, navigation, component primitives.
2. **M2 — vertical slice (S02 draft + chat, workspace, tools, approvals, undo):** offline demo engine, workspace creation, tool cards, final answer, persistence; screenshot/logic tests in JVM where possible.
3. **M3 — real providers (S03, S05, S06):** provider presets, editor, active selection, OpenAI/Anthropic/Gemini HTTP tool loops, missing-key and HTTP errors.
4. **M4 — workspace tools (S07, S08):** file browser, editor, new file, run-command sheet, fetch_url.
5. **M5 — customization (S09, S04 toggles, S10):** custom skills injected into system prompt, approval settings, theme selection and dynamic colour.
6. **M6 — verification and brand:** compile APK, JVM unit tests for demo planner, tool path safety, JSON round-trip and provider response parsers; brand sweep; README and build log.

Milestones map to S01-S11. S12-S13 remain explicitly out of scope.

## Risks

- Toolchain has no emulator/adb here; verification is compile + JVM tests + static checks, not a real-device UI run. This is disclosed in the final summary.
- Provider APIs change; request/response shapes are tested with fixture JSON, not live keys.
- Real-device cleartext localhost behaviour varies by OEM; documented.
- App name "Vcode Pro" has existing products in adjacent categories (see `brand.md`); user chose the name; trademark/domain clearance is unresolved.
