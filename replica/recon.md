# Recon map: Vcode Pro (clone of the Clozed Code Android app)

Scope: the core AI coding-agent loop on Android: pick a workspace, chat with a model using your own key (or the offline demo engine), let the agent inspect and edit real files and run commands with approval, review tool output, and undo the last change. Provider setup, sessions, settings, custom skills and themes are included. The video studio, Linux subsystem and on-device APK builder shown in newer store listings are recorded as out of scope for this first slice.

For: the user's own product, Vcode Pro.
Date: 2026-12-25.

Reference APK: `/storage/emulated/0/Download/Clozed Code_1.0.apk` (package `com.clozedcode.sun`, version 1.0). It was identified from its manifest only (package, SDK levels, permissions, activities). It was not decompiled, and no code, assets, prompts or provider list were copied from it.

## Sources

| # | source | URL | notes |
| --- | --- | --- | --- |
| 1 | Google Play listing (v1.1.8) | https://play.google.com/store/apps/details?id=com.clozed.code | Long description, What's new, Data safety; used for capability list and user-facing flow. |
| 2 | AppBrain listing and screenshots | https://www.appbrain.com/app/clozed-code-ai-agent-coding/com.clozed.code | 9 public screenshot references (`screens/ref-00.png` to `ref-08.png`) and installs/changelog metadata. |
| 3 | Privacy policy | https://sun.aidevgenius.com/privacy-policy/ | On-device workspace, BYOK, no developer account, folder-scoped access, local storage. |
| 4 | PlayStore Radar update history | https://app.playstoreradar.com/game/com.clozed.code | v1.0 release notes: read/search/edit/patch, run commands, BYOK, local models, Build/Plan modes, web search, MCP, image attachments, permissions, undo, custom skills, themes. |
| 5 | Attached APK (v1.0), manifest only | `/storage/emulated/0/Download/Clozed Code_1.0.apk` | Package `com.clozedcode.sun`, minSdk 21, target/compileSdk 36, INTERNET + storage + foreground service permissions, single launcher activity. |
| 6 | Public review excerpts | Play listing / AppBrain | Users value real project files; one review reports provider rate-limit/failure confusion. Implies clear error states matter. |
| 7 | User instruction | chat | Name the product Vcode Pro. |

## Core loop

Choose or create a project folder, describe a change in Build mode, watch the agent call file/terminal tools with a progress trail, approve risky actions, see the result in the project files, and undo a bad edit in one tap.

## Screens

Observed means the screen or its visible content appears in a public listing screenshot. Inferred means it is required by the listing copy, privacy policy or release notes but was not shown in a reference screenshot. Vcode Pro screen IDs are stable for the build.

| ID | screen | route / how to reach | purpose | key components | states seen / expected |
| --- | --- | --- | --- | --- | --- |
| S01 | Chats | Launch / back from Settings | Resume, search, start and delete agent sessions | Header with workspace/files and settings icons, search field, on-device status line, session cards with initial tile, workspace + mode subtitle, relative time, kebab menu, new-chat button | Observed (filled list in ref-05). Expected: empty, no search matches, delete confirm. |
| S02 | Agent chat | S01 new-chat button or tap a session | Run the agent loop against a workspace | Top bar (back, title, model chip, overflow), Build/Plan toggle, prompt bubbles, assistant bubbles, progress summary, tool-call cards (write/read/list/command/fetch), approval dialog, undo action, composer, thinking state | Observed layout in ref-08 (title, progress "4/4 done", tool cards with status, final answer). Expected: empty draft, streaming, waiting for approval, stopped, error, Plan mode. |
| S03 | Model picker sheet | S02 model chip | Show active model and switch provider | Bottom sheet, search, provider list, active check, manage link | Observed in ref-01 (Choose provider sheet). Expected: no results, unconfigured providers. |
| S04 | Settings | S01 gear or S02 overflow | Group agent, customization and about controls | Back, large title, grouped cards with coloured icon tiles + title + subtitle + chevron, switch rows for approvals | Observed layout in ref-02 (Settings groups). |
| S05 | AI models & providers | S04 models row | Configure BYOK providers, choose active model, add custom endpoint | Active model card, provider cards grouped ready/needs key, add-provider action | Inferred from ref-01 and listing. Expected: none configured, selected. |
| S06 | Provider editor | Tap provider in S05 | Enter API key, base URL, model ID, protocol; validate and set active | Labelled text fields, secret field with show/hide, protocol selector, save and set-active actions, delete for custom providers | Inferred from BYOK policy and privacy policy. Expected: validation errors, saved, custom delete confirm. |
| S07 | Workspace files | S01 folder icon or S02 overflow | Browse and manage real project files | Workspace selector, breadcrumb/relative paths, file rows with icons, refresh, new file, run-command sheet | Inferred from privacy policy and release notes. Expected: empty workspace, nested folders, large tree. |
| S08 | File editor | Tap file in S07 | View and edit a file directly | Monospace editor, path title, unsaved indicator, save action, read error state | Inferred from file-editing claim. Expected: clean, dirty, saved, error. |
| S09 | Skills | S04 skills row | List, add and remove custom instructions included in the system prompt | Skill cards, add dialog (name + instructions), delete confirm, empty state | Inferred from "custom skills". |
| S10 | Appearance | S04 appearance row | Choose theme and dynamic colour | Theme options (dark/light/system), dynamic colour switch (Android 12+), preview swatches | Inferred from "Light / dark / Material You themes". |
| S11 | About | S04 about row | Explain the app, version, privacy and local-first design | Brand mark, version, short principles, licences | Inferred. |
| S12 | Video Studio / AI video chat | Store listing screenshots ref-03, ref-04, ref-06, ref-07 | Edit vertical video with timeline, captions, effects and chat edits | Timeline, preview canvas, export, AI chat with undo | Observed in v1.1.8 listing. Out of scope for this slice. |
| S13 | Linux subsystem / APK build / browser | Settings rows in ref-02 and listing copy | Terminal toolchain, APK builds, browser/SSH | Rows shown only | Partially observed. Out of scope for this slice. |

## Flows

```text
F01 Connect a model
    S01 -> S04 -> S05 -> S06 -> S05 -> S02
    happy path clicks: 6
    edge: empty key, bad URL, provider without key, custom endpoint, key hidden from logs

F02 Build in a workspace (core loop)
    S01 -> S02 (draft: pick workspace, Build mode, optional model change) -> send
        -> tool cards appear -> approval dialog for risky tool -> completed tool cards
        -> final answer -> S07/S08 to inspect files
    happy path clicks: 3 before prompt, 1 per approval
    edge: empty workspace, new workspace, Plan mode refuses writes/commands, denied approval,
          provider error, stop while running, undo after write, missing API key

F03 Plan first, then build
    S02 (Plan mode) -> plan answer with no file changes -> toggle Build -> send "go ahead"
    edge: user asks Plan mode to write (agent explains it is read-only), switching mode mid-run blocked

F04 Resume, search and delete a session
    S01 -> search -> tap session -> S02 -> back -> S01
    happy path clicks: 2
    edge: no matches, deleted workspace, long titles, delete confirm / cancel

F05 Undo the last file change
    S02 -> undo on completed write card or overflow -> files restored -> confirmation
    edge: nothing to undo, multiple edits to same file, created file is removed on undo

F06 Add a custom skill
    S04 -> S09 -> add -> fill name + instructions -> save -> send a prompt
    edge: blank name, long instructions, delete skill, disabled? (skills always on in MVP)

F07 Tune approvals and appearance
    S04 -> toggle auto-approve edits / commands; S04 -> S10 -> pick theme
    edge: auto-approve commands is off by default, Plan mode still blocks commands
```

## Components

| component | variants | states | used on |
| --- | --- | --- | --- |
| Screen frame / top bar | root with large title; detail with back + title + actions | default, scrolled | S01, S04, S05, S07, S09, S10, S11 |
| Primary button | filled accent | default, pressed, disabled, loading | draft chat, dialogs, empty states |
| Secondary / ghost button | outlined, text, icon-only | default, pressed, disabled, selected | all screens |
| Input field | single-line, multiline, secret, code, search | empty, focused, filled, error, disabled | S01, S02, S06, S08, S09 |
| Session card | filled with initial tile | default, pressed, menu open | S01 |
| Provider row / card | active, ready, needs key, demo | default, selected, disabled | S03, S05 |
| Mode segmented control | Build / Plan | selected, disabled while running | S02 |
| Message bubble | user (right, tinted), assistant (full width, surface) | sending, streaming, complete, stopped, error | S02 |
| Tool-call card | write, read, list, command, fetch | running, needs approval, completed, failed, denied; collapsed/expanded; undoable | S02 |
| Progress summary | n of total done | active, complete | S02 |
| Approval dialog | Allow once, Always allow, Deny | open, submitting | S02 |
| Modal bottom sheet | model picker, workspace picker, protocol picker, command runner | open, search empty | S02, S05, S06, S07 |
| Banner / inline notice | info, warning, error, success | default | S01, S02, S05 |
| Switch row | toggle with title + supporting copy | on, off, disabled | S04 |
| Empty state | icon tile, headline, body, optional CTA | default | S01, S07, S09 |
| Card | grouped settings, info card | default, clickable | S03, S04, S05, S09, S10, S11 |

## Inferred data model

```text
Workspace      id, name, slug, directory (app-private), created_at
               evidence: privacy policy "folder you pick", ref-05 workspace line, ref-08 paths
               confidence: high

Session        id, title, workspace_id, mode (build|plan), provider_id, messages, undo_stack, created_at, updated_at
               evidence: ref-05 list, ref-08 chat title + model state, listing "Plan mode & Build mode"
               confidence: high

Message        id, session_id, role (user|assistant), text, tool_calls, status (complete|thinking|streaming|error|stopped), created_at
               evidence: ref-07 bubbles, ref-08 assistant answer + inline tool cards
               confidence: high

ToolCall       id, name (list_files|read_file|write_file|replace_in_file|run_command|fetch_url), args_summary,
               output, status (running|awaiting_approval|completed|failed|denied), undoable
               evidence: ref-08 Write file / Terminal command cards; v1.0 notes list read/search/edit/patch/run
               confidence: high for file/command cards; medium for exact tool names

ProviderConfig id, name, protocol (offline|openai|anthropic|gemini), base_url, model, api_key, supports_images, built_in, requires_key
               evidence: ref-01 providers, listing "200+ providers with your own API key", local Ollama/LM Studio
               confidence: high

Skill          id, name, instructions, created_at
               evidence: v1.0 release notes "Custom skills"; settings row ref-02
               confidence: medium

AppSettings    theme (dark|light|system), dynamic_color, auto_approve_edits, auto_approve_commands, active_provider_id
               evidence: ref-02 approvals/background; release notes themes; permission prompts
               confidence: medium
```

Relationships: Workspace 1-n Session; Session 1-n Message; Message 1-n ToolCall; ProviderConfig 1-n Session; AppSettings holds the active ProviderConfig.

## Feature matrix

See `features.csv`.

## Out of scope (cannot or should not be cloned)

- Clozed AI hosted/free model service and its backend keys: not ours to use. Vcode Pro uses the user's own provider keys or the offline demo engine.
- Video Studio, AI video chat, timeline/effects/export (v1.1.8 listing): separate editor product; out of this coding-agent slice.
- Bundled Linux distro, APK/Gradle build pipeline inside the app, embedded browser/SSH: large platform work; recorded as later milestones, not claimed as done.
- 200+ provider catalogue connected to the original's provider hub: Vcode Pro ships curated public presets plus arbitrary custom endpoints; no shared catalogue file is copied.
- Image attachments, MCP transport, hosted web search: later.
- Original name, logo, icon, fonts, copy, screenshot assets, colours or package ID: never used.

## Size

Screens: 11 in scope (S01-S11), 2 recorded out of scope (S12-S13). Flows: 7. Entities: 7 core records. Hard parts: a safe multi-step tool loop against three real provider protocols; approval-gated filesystem/command execution; durable local state and undo; keeping the offline demo honest and clearly labelled. Overall app size: XL if every listing module is included. This build is a vertical slice of the paid core loop, size M.
