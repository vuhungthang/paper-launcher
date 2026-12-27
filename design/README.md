# Paper Launcher — Quiet design

Chosen direction: **p1 Quiet** (printed-page feel, no icons, no dividers),
plus its all-apps scrub state (p7) and a black-and-white mode.

## Files

- `p1-quiet.png` — Quiet, light (ivory paper)
- `p1-quiet-dark.png` — Quiet, dark (warm ink black)
- `p7-all-apps.png` — all-apps state on letter M, light
- `p7-all-apps-dark.png` — all-apps state on letter M, dark
- `paper2.html` — source that renders the light screens (`?s=p1-quiet`, `?s=p7-all-apps`, …)
- `paper-dark.html` — source that renders the dark screens (same `?s=` names)
- `fonts/` — bundled woff2 fonts + OFL license texts (`OFL-*.txt`)
- `black-and-white/` — black-and-white mode:
  `quiet-white.png`, `quiet-black.png`, `allapps-white.png`,
  `allapps-black.png`, `overview-bw.png`, source `quiet-bw.html` / `overview-bw.html`

Render: Chromium headless, viewport 540×1200 CSS px, deviceScaleFactor 2
→ PNGs are exactly 1080×2400. Logical size at the 412 dp width scale:
**412 × 915.6 dp** (1 CSS px = 0.763 dp). Before every capture, await
`document.fonts.load(...)` for each family/weight/style used and fail the
capture if any font request fails or any FontFace is not `loaded` —
`document.fonts.check` alone is not proof. Font URLs are relative to each
HTML file (`fonts/…` at the project root, `../fonts/…` inside
`black-and-white/`) and must be rendered from inside this folder.

## Fonts (all SIL Open Font License 1.1)

Only two families are used by Quiet; both are in `fonts/` with their
license texts.

| Family | Use | Files |
|---|---|---|
| Newsreader | Date ("Saturday" / italic "December 26") | `Newsreader-normal-400.woff2`, `Newsreader-italic-400.woff2` |
| Inter | App names, status bar | `Inter-normal-400.woff2` (variable, declared 100–900) |

(`fonts/` also contains the other families bundled during exploration —
Geist Mono, Manrope, Instrument Sans — with their OFL texts; Quiet does
not use them.)

## Colors

| Mode | Background | Text / ink | Accent (used once) |
|---|---|---|---|
| Light | `#EFECE5` warm ivory | `#292824` charcoal | `#BC593D` burnt orange (unread dot) |
| Dark | `#171614` warm ink black | `#EDE6DA` warm porcelain (never pure white) | `#C9954C` muted amber (unread dot, selected letter) |
| B/W white | `#FFFFFF` | `#000000` | none — dot is in the text color |
| B/W black | `#000000` (OLED) | `#FFFFFF`, weight reduced (see below) | none — dot is in the text color |

B/W mode has no paper grain and no tint anywhere; inactive/secondary
elements are neutral greys produced by opacity (alphabet letters at
50% / 30% opacity, fading neighbour rows). Depth comes only from type,
spacing and at most two greys.

## Typography and spacing (exact)

Canvas 540×1200 CSS px. dp = CSS px × 412/540.

| Element | CSS px | dp | Notes |
|---|---|---|---|
| Left margin (date + names, same edge) | 48 | 36.6 | |
| Date block top (Quiet) | 168 | 128.2 | all-apps state: 132 (100.7 dp) |
| Date font | 46 | 35.1 | Newsreader, line-height 1.14 |
| Date weight | — | — | light/B/W-white 450; dark/B/W-black 400 |
| Handwritten mark | 56×22, margin-top 26 | 42.7×16.8, 19.8 | under the date; placeholder stroke, replace with user's own mark |
| App list top (Quiet) | 736 | 561.6 | thumb-reachable lower zone |
| App row height (Quiet) | **66** | **50.3 (≥48 dp touch target)** | no dividers in p1 |
| App name font | 27 | 20.6 | Inter, weight light/B/W-white 500; dark 450; B/W-black 400 |
| App name tracking | — | — | light −0.01em; dark/B/W-black +0.002em |
| Unread mark | 10 px dot | 7.6 | after "Messages", in accent (light/dark) or text color (B/W) |
| All-apps list top | 380 | 289.8 | |
| All-apps row height | **72** | **54.9 (≥48 dp touch target)** | |
| All-apps name font | 28 | 21.4 | Inter, same weights as above |
| Alphabet strip | width 58, top 118, height 964 | 44.2 / 90.0 / 735.6 | letters 15 px (11.4 dp); selected letter 21–22 px bold (by size/weight only in B/W) |
| "M" heading clearance | margin-top 26, margin-bottom 10 | 19.8 / 7.6 | clear space between the fading "Lights" neighbour row above and the M heading (13 px, 9.9 dp type) |
| Status bar | height 46, time 15 px | 35.1 / 11.4 | time "9:41" left; signal/wifi/battery glyphs right |
| Camera hole | 23 px Ø, top 13 | 17.5 Ø / 9.9 | centered; content keeps clear of it |
| Gesture bar | 136×5, bottom 9 | 103.8×3.8 / 6.9 | centered pill, 55% opacity |

Contrast (computed WCAG): light ink 12.51:1; dark porcelain 14.58:1,
amber accent 6.79:1; B/W modes 21:1 (pure black on pure white and back).
