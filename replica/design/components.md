# Vcode Pro components

Source of truth for colours and type: `tokens.json` (dark default, plus `light-*`). Android primitives live in `app/src/main/java/com/vcodepro/app/ui/VcComponents.kt`; every colour in UI code reads `VcTheme.colors` or `MaterialTheme.colorScheme`, never a raw hex.

Spacing scale: 4 / 8 / 12 / 16 / 24 / 32 / 48 / 64 dp. Radius: 8 (small), 12 (controls), 18 (cards), 24 (sheets), pill (chips). Horizontal screen gutter 16 dp (20 dp on chats header); max readable width 720 dp on tablets. Touch targets at least 48 dp.

## Button

- variants: primary (accent fill, on-accent text), secondary (surface-raised, border, text), ghost (text only), icon (40–48 dp target, content description required), danger (danger-soft fill, danger text).
- sizes: sm 36 dp, md 48 dp, lg 52 dp; pill or 12 dp radius.
- states: default, pressed (alpha/scale), focused (2 dp accent ring), disabled (38% alpha with disabled semantics), loading (small progress + label kept for screen readers).
- tokens: `accent` / `on-accent`, `surface-raised` / `text`, `radius-md`, `type.sm` or `base` 700.
- a11y: Compose `Button`/`IconButton` click semantics, 48 dp minimum, visible label or `contentDescription`.
- used on: all screens.

## Text field

- variants: plain, search (leading search icon), secret (masked with show/hide icon button), monospace code editor (multiline, 14 sp, 20 sp line height).
- states: empty placeholder (`text-muted`), focused (accent 1.5 dp border), filled, error (danger border + supporting text), disabled.
- tokens: `surface` background, `border-input` at rest, `accent` focused, `text`; radius 12 dp; 12/14 dp inner padding.
- a11y: every field has a visible label or `contentDescription`/placeholder plus semantics; error text is adjacent, not colour-only.
- used on: S01, S02, S06, S08, S09.

## Session card

- surface `surface`, 1 dp `border`, radius 18 dp, 12 dp padding; 40 dp rounded initial tile with one of four accent-soft tones (mint, sky, amber, rose); title 16 sp/700 single line; meta line 12 sp monospace `text-muted`; relative time 12 sp `text-muted`; kebab 48 dp.
- states: default, pressed, menu open (delete confirm), missing workspace hint.
- used on: S01.

## Provider row / card

- Leading 36–40 dp rounded tile with initials; name 15 sp/700; protocol + model mono 12 sp; trailing check if active, chevron otherwise; "Needs key" warning pill on unconfigured providers.
- states: active, ready, needs-key, demo, selected in picker sheet.
- used on: S03, S05, S06.

## Mode segmented control

- two segments "Build" and "Plan"; selected = accent-soft background + accent text + accent border; unselected = surface + muted text; radius pill; 36 dp height; disabled (running) at 38% alpha.
- used on: S02 draft and active chat header row.

## Message bubble

- user: right aligned, max 86% width, `accent-soft` fill, `on-accent-soft` text, radius 18 dp with 6 dp bottom-end corner, 16 sp/24 sp.
- assistant: full width, `surface` fill with 1 dp border, radius 18 dp, padding 12–14 dp, rich text (headers, bullets, code fences, inline code).
- states: thinking (label "Working through it…" + 2 dp indeterminate accent progress bar), streaming, complete, stopped, error (danger-soft box inside bubble).
- used on: S02.

## Tool-call card

- Full-width card inside assistant bubble; 36 dp icon tile; title 14 sp/700 ("Write file", "Run command", "Read file", "List files", "Fetch page", "Edit file"); detail/command mono 12 sp one line ellipsis; trailing status label (running accent, "Needs approval" warning, "Completed" success, "Denied"/"Failed" danger) and chevron.
- Expandable output in `surface-raised` mono 12 sp, max height 180 dp scrollable; "Undo" ghost button on write cards that are the latest undoable change.
- states: running, awaiting approval, completed, failed, denied; collapsed/expanded.
- used on: S02.

## Approval dialog

- Material alert dialog over scrim; title "Allow this step?"; body names tool + exact command/path; buttons: Deny (ghost), Allow once (secondary), Always allow (primary). Plan mode never reaches this dialog (blocked earlier).
- states: open, submitting; dismiss = deny.
- a11y: dialog semantics, focus lands on title, buttons reachable in order.
- used on: S02, S07.

## Bottom sheet

- `ModalBottomSheet` on `surface`, top radius 24 dp, drag handle `border`; title 18 sp/800; optional search field; list rows 56 dp minimum; safe-area bottom padding.
- used for: model picker, workspace picker, protocol picker, command runner.

## Banner / inline notice

- variants info (accent-soft), warning (warning-soft), error (danger-soft), success (success-soft); 12 dp padding, radius 12 dp, 14 sp text + optional single action button.
- used on: S01 (local-first note), S02 (missing key, config errors), S05, S06.

## Switch row

- 56 dp min height, title 15 sp/700, supporting copy 12 sp muted, Material 3 `Switch` with accent checked colour; whole row toggleable; state exposed as on/off via semantics.
- used on: S04, S10.

## Empty state

- 64 dp icon tile in `accent-soft`, headline 20 sp/800, body 14 sp muted centered max 300 dp, optional primary CTA. Uses `verification` via logical content, no stolen illustration.
- used on: S01, S07, S09, search results.

## Cards

- `surface` + 1 dp `border` + 12–18 dp radius; settings groups use a single card with 1 dp dividers (`border`) between rows, 56–64 dp row heights, icon tile 36 dp with tinted backgrounds, chevron.
- used on: S03, S04, S05, S09, S10, S11.
