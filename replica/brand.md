# Brand: Vcode Pro

Date: 2026-12-25.
Name: **Vcode Pro** (chosen by the user).

## Name checks (screening only, not legal clearance)

The user picked this name. It is kept as instructed, but the screening below found real conflicts that must be resolved before any store listing or trademark spend. Do not treat "Vcode Pro" as cleared.

| check | where | result |
| --- | --- | --- |
| Web / category search | web search `"Vcode Pro" app`, `"Vcode Pro" AI coding` (2026-12-25) | **Conflict found.** "Visual Code Editor - vCode" (iOS, Devang Samirbhai Shah) sells "vCode Pro" weekly/yearly/lifetime IAPs in developer tools. "VCodePro" by Grupo Logic is an AI code editor for schools (Windows/macOS/Linux). "vCode" by Artificial Labs and "VCode" by VNet are also AI coding workspaces. |
| Domain — vcode.pro | RDAP lookup (2026-12-25) + web search | **Registered / active.** RDAP returns registrar lock status; the site is a digital business-card product (registration date 2023-01-07 per public WHOIS summary). |
| Domains — vcodepro.com / .app / .dev / .io | RDAP via rdap.org (2026-12-25) | **Inconclusive.** No usable RDAP record returned; check each registry/registrar manually. Not claimed available. |
| GitHub / handles | GitHub search API `vcodepro` (2026-12-25) | 8 repos include `VCodePro/vcodepro` (a resume repo) and unrelated `vcodeproxy` repos. X / Instagram / TikTok not run. |
| Google Play | web search `site:play.google.com "Vcode Pro"` (2026-12-25) | No exact "Vcode Pro" coding-agent listing found in indexed results; other VCode brands exist. Not a clearance. |
| App Store | web search (2026-12-25) | **Conflict found:** "Visual Code Editor - vCode" lists "vCode Pro" subscriptions. |
| US trademark (classes 9, 42) | tmsearch.uspto.gov | To run. |
| EU trademark | euipo.europa.eu / TMview | To run. |
| Canada trademark | ised-isde.canada.ca | To run. |
| WIPO Global Brand Database | branddb.wipo.int | To run. |

Recommendation recorded for the user: keep the APK name "Vcode Pro" per instruction, but do a proper trademark search with a lawyer, and consider an alternate brand/domain if this is going public. Package ID is `com.vcodepro.app` and the app icon is original.

## Palette

Different hue family from the original's dark warm charcoal + rust/orange. Vcode Pro is deep pine ink + mint "signal" accent, with a mint-tinted paper light mode. All values live in `design/tokens.json`; contrast report re-run 2026-12-26: 58 pairs, 0 AA failures.

| role | dark (default) | light |
| --- | --- | --- |
| bg | `#07110F` | `#F3F9F6` |
| surface | `#0E1B18` | `#FFFFFF` |
| surface-raised | `#152622` | `#E8F2EE` |
| border | `#223832` | `#D2E0DA` |
| border-input | `#708C83` | `#5F7B72` |
| text | `#F1FAF6` | `#081713` |
| text-muted | `#A3B8B0` | `#465F56` |
| accent | `#62E6C8` | `#0B745F` |
| accent-soft | `#113A33` | `#D6F3EB` |
| on-accent | `#032019` | `#FFFFFF` |
| danger | `#FF8A8A` | `#B3261E` |
| success | `#7CE3A0` | `#176B45` |
| warning | `#F2C66D` | `#7A4B00` |

Dynamic colour (Android 12+) is opt-in and off by default so the mint palette stays the identity.

## Logo brief

- **Idea in one line:** a forward slash of code folding into a "V" circuit trace — the moment a prompt turns into a build.
- **Mark type:** symbol plus wordmark. Symbol: a rounded square tile of deep pine ink, with a mint V built from two thick angular strokes; one arm ends in a small square node. Wordmark: "Vcode" in Manrope ExtraBold, "Pro" in JetBrains Mono medium as a small raised badge/tag to its right. Wordmark can drop away at small sizes.
- **Must work at:** 16 px favicon (symbol only), 48 px adaptive launcher foreground, 192/512 px legacy icon, 1024x1024 store icon without transparency.
- **Deliverables (in `brand/`):**
  - adaptive launcher vector in the app (`res/drawable/ic_launcher_foreground.xml` + `res/mipmap-anydpi-v26/ic_launcher*.xml`)
  - `logo-mark.svg` — standalone mark, 512 canvas, transparent outside the rounded tile
  - `favicon.svg`, `favicon-32.png` — 32 px symbol
  - legacy launcher PNGs `icon-48.png`, `icon-192.png`, `icon-512.png`; Play store icon `store-icon-1024.png` (opaque)
  - `lockup.png` (1265x480, transparent, for dark surfaces) + `lockup.svg` (text needs Manrope / JetBrains Mono installed; PNG is canonical)
  - `social-card-1200x630.png` — 1200x630, opaque deep pine ink, mark + "Vcode Pro" + "Build from your pocket."
  - `make_brand_assets.py` — regenerates the PNGs and SVGs from the same geometry with Pillow and the bundled fonts.
- **Must not resemble the original:** original is a dark circular/rounded badge with a white/blue "C"-like glyph and Latin lettering "CLOZED" plus rust-orange marketing. Do not use a circle badge, a "C" monogram, tiny full brand text baked into the icon, rust/orange, or the original logo colours. Put drafts side by side with `screens/ref-*.png` before publishing.
- **Check against references:** the Vcode Pro mark is a mint "V" inside a teal rounded rectangle with a small plus/node at the lower right. The reference icon (`screens/ref-icon.png`) is a dark circular badge with a "C"-like glyph; no shared shape, initial, or colour. Do not ship the reference file or any crop of it.

## Voice

Three words: **warm, exact, candid.**
- Warm — not cute, not chatty. No jokes in error messages.
- Exact — not terse to the point of vague. Say what happened and what happens next.
- Candid — not self-deprecating. Offline demo says it is offline. Errors do not pretend everything is fine.

Do / don't:
1. Do say what just happened ("Saved `app.py`"). Don't celebrate ("Woohoo! 🎉").
2. Do name the next action ("Add a key in Models & providers"). Don't blame the user ("Invalid API key!").
3. Do call the offline engine "offline demo" every time it acts. Don't imply a cloud model is running.
4. Do keep approval copy direct ("Allow this step?" + exact command). Don't bury risk in fine print.
5. Do use sentence case for labels and buttons. Don't use ALL CAPS except small mono status tags.

Ten most-seen strings, fresh copy (not borrowed):
1. Home tagline — "Build from your pocket."
2. New chat button — "New chat"
3. Search placeholder — "Search sessions"
4. Empty title — "Nothing running yet"
5. Empty body — "Pick a workspace, describe the change, and Vcode Pro will plan it, edit real files, and show every step."
6. Composer placeholder — "Describe what to build…"
7. Thinking state — "Working through it…"
8. Approval dialog title — "Allow this step?"
9. Providers intro — "Bring your own key, or start with the offline demo."
10. Missing-key error — "Add a key for this provider before sending."

Other strings: stopped — "Stopped. Your files are as they were."; undo done — "Last file change undone."; offline label — "Offline demo"; about line — "Local-first. Your keys, your files, your call."

## Sweep

Run before shipping:

```bash
python3 ../../.config/opencode/skills/replica-brand/sweep.py . --config replica/brand.json
```

Config lives in `replica/brand.json`.
