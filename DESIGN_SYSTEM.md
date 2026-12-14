# POCKET Design System Specification

> Single source of truth for **POCKET** (100% local, offline-first BDT Personal AI Ledger on Kotlin + Jetpack Compose). Every color token, border, elevation, radius, typography scale, spacing rule, and icon convention in `Color.kt`, `Type.kt`, `Theme.kt`, and all Compose screens strictly mirrors this document.

---

## 1. Brand Identity & Logo Mark

- **Brand Name**: `POCKET` (public-ready, neutral personal finance ledger).
- **Logo Geometry**: Bespoke minimalist folded-pocket vector forming a stylized **"P"** silhouette with a crisp diagonal pocket flap fold, emerald-gold balance dot, and minimalist **`৳`** Taka badge accent, centered on a Sapphire gradient (`#052668` → `#0A46B0`).
- **Usage**: Deployed identically across Android Adaptive Launcher Icon (`ic_launcher_foreground.xml` / `ic_launcher_background.xml`) and the in-app `PocketBrandLogo` Compose vector mark in the sticky header and Settings header.

---

## 2. Color Tokens & Contrast Ratios (WCAG AA Compliant)

### Core Brand & Semantic Accents (Richer Sapphire & Semantic Clarity)
| Token | Hex | Role |
|---|---|---|
| `SapphireDeep` | `#041E54` | Hero card gradient start, brand anchor |
| `SapphireMid` | `#0A3D9E` | Mid sapphire tonal bridge |
| `SapphireBright` | `#1E5CE2` | Hero card gradient end, luminous primary interactive actions |
| `EmeraldLight` / `EmeraldDark` | `#15803D` / `#4ADE80` | Positive cashflow, `Lent (পাওনা)`, API Working indicator |
| `CrimsonLight` / `CrimsonDark` | `#DC2626` / `#FB7185` | Outflow, `Borrowed (দেনা)`, API Not Configured / Error, Destructive lock |
| `AmberLight` / `AmberBadge` | `#D97706` / `#FDE68A` | Nagad accent, caution highlights, balance dot accent |
| `AiIndigo` / `AiCyan` | `#4F46E5` / `#06B6D4` | Groq AI accents, Copilot orb, Orpheus voice indicators |

### Light Mode Soft Glass & Sapphire Slate Tokens
| Token | Hex | Contrast / Rule |
|---|---|---|
| `CanvasBackground` | `#EBF0F8` | Cool sapphire-tinted mist backdrop — **NEVER pure `#FFFFFF`** |
| `CardSurface` | `#FAFFFFFF` | Frosted luminous white glass cards with soft top sheen |
| `SubtleSurface` | `#F3F7FD` | Sapphire-washed nested tiles, input strips, and audio decks |
| `CardBorder` | `#C4D2E7` | Crisp `1.dp` sapphire-tinted hairline border separating every glass card |
| `CardElevation` | `3.dp` | Soft sapphire-tinted ambient shadow elevation on glass cards |
| `TrackSurface` | `#DCE5F3` | Segmented control tracks & unselected filter chips with `1.dp` `#C4D2E7` border |
| `ActivePillBg` | `#041E54` | Rich Sapphire active segmented pill & active navigation pill |
| `ActivePillText` | `#FFFFFF` | Active pill foreground text & icon (`15.8:1` contrast) |
| `TextPrimary` | `#0B1528` | Primary headings & figures (`17.4:1` on `#FFFFFF`) |
| `TextSecondary` | `#42526B` | Body labels, unselected chips, subtitles (`7.8:1` on `#FFFFFF`) |
| `TextMuted` | `#64748B` | Captions, metadata, timestamps (`4.8:1` on `#FFFFFF`, WCAG AA) |
| `HeaderGlass` | `#ECEBF0F8` | Frosted sticky header tint matching canvas |
| `DockGlass` | `#EBFFFFFF` | Floating frosted glass bottom pill dock with `#C4D2E7` border |

### Dark Mode Layered Midnight Sapphire Glass Tokens
| Token | Hex | Role |
|---|---|---|
| `CanvasBackground` | `#050A16` | Deep midnight-sapphire screen canvas |
| `CardSurface` | `#E8101B30` | Soft frosted midnight-navy glass cards with luminous top edge sheen |
| `ElevatedSurface` | `#172540` | Segmented tracks, unselected chips, icon wells, nested tiles |
| `CardBorder` | `#273A5C` | Luminous `1.dp` sapphire-tinted hairline border for clean glass separation |
| `ActivePillBg` | `#F8FAFC` | High-contrast active segmented pill background |
| `ActivePillText` | `#050A16` | Active pill foreground text |
| `TextPrimary` | `#F1F5F9` | Primary headings & figures |
| `TextSecondary` | `#94A3B8` | Subtitles & unselected chip labels |
| `TextMuted` | `#64748B` | Subtle captions |
| `HeaderGlass` | `#E8050A16` | Translucent midnight sticky header |
| `DockGlass` | `#EB0D1629` | Floating midnight glass dock |

---

## 3. Typography Scale & Tabular Numerals

- **Display / UI Font**: `Plus Jakarta Sans` (`R.font.plus_jakarta_sans`)
- **Monospace / Financial Figures**: `Spline Sans Mono` (`R.font.spline_sans_mono`) with mandatory `fontFeatureSettings = "tnum"` (`tabular-nums`) for all `৳` currency values, percentages, dates, and countdown timers.
- **Bengali Script Pairing**: `Noto Sans Bengali` (`R.font.noto_sans_bengali`) for all bilingual labels (`People Ledger (দেনা / পাওনা)`, `Lent (পাওনা)`, `Borrowed (দেনা)`) and voice transcripts.

| Role | Font | Size / Line | Weight | Notes |
|---|---|---|---|---|
| `displayMedium` | Plus Jakarta Sans | `30.sp / 36.sp` | ExtraBold (800) | Hero BDT balance (`tnum`) |
| `headlineMedium` | Plus Jakarta Sans | `20.sp / 26.sp` | Bold (700) | Screen headers |
| `titleMedium` | Plus Jakarta Sans | `15.sp / 20.sp` | Bold (700) | Card titles |
| `titleSmall` | Plus Jakarta Sans | `13.sp / 18.sp` | SemiBold (600) | Row titles & wallet figures |
| `bodyMedium` | Plus Jakarta Sans | `13.sp / 19.sp` | Regular (400) | Descriptions & AI narratives |
| `bodySmall` | Plus Jakarta Sans | `11.sp / 16.sp` | Medium (500) | Subtitles & wallet paths |
| `labelSmall` | Spline Sans Mono | `10.sp / 13.sp` | Bold (700) | Section eyebrows, badges, `tnum` metrics |

---

## 4. Geometry, Spacing & Elevation Scale

- **Grid Base**: `4.dp` / `8.dp` rhythm.
- **Screen Horizontal Padding**: `16.dp` standard (`widthIn(max = 600.dp)` centered on tablets/foldables).
- **Bottom Dock Clearance**: `112.dp` minimum bottom scroll padding on every scrollable screen so the floating pill dock never overlaps content.
- **Corner Radii**:
  - `22.dp` — Hero Sapphire cards & major featured cards
  - `16.dp` — Standard content cards, 4-button quick-action tiles, wallet cards
  - `12.dp` — Text fields, inner chips, icon wells, sub-tiles
  - `999.dp` — Pill buttons, status badges, segmented controls, floating dock
- **Chip Row Anti-Clip Rule**:
  - Horizontal chip strips MUST use `LazyRow` / `horizontalScroll` with `contentPadding = PaddingValues(horizontal = 16.dp)` and `Arrangement.spacedBy(8.dp)`.
  - Category and wallet pickers inside modals/sheets MUST use `FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp))` so no chip ever clips at the edge.

---

## 5. Iconography & Touch Targets

- **Style**: Strictly **Material Icons Rounded** (`Icons.Rounded.*`) everywhere — zero mixed sharp/outlined defaults.
- **Icon Wells**: Every category, wallet, and action icon sits inside a softly tinted `12.dp` rounded-square (`36.dp–42.dp`) or circular icon well.
- **Accessibility**: Minimum `48.dp × 48.dp` touch target on all interactive buttons, switches, and navigation items, paired with meaningful `contentDescription` and `Modifier.testTag("snake_case")`.

---

## 6. Wallet & Category Taxonomy

- **6 Wallets**: `Cash` (Emerald), `bKash` (Crimson/Rose), `Nagad` (Amber/Orange), `Bank` (Sapphire), `Savings` (Teal/Indigo — linked directly to the separate Savings Vault section), `Others` (Slate/Violet). Hero Total Active Balance sums the 4 core operational accounts (`Cash + bKash + Nagad + Bank`); Savings is displayed separately.
- **13 Expense Categories**: `Food`, `Bazar`, `Transport`, `Shopping`, `Bills`, `Rent`, `Health`, `Education`, `Tech`, `Gift`, `Family`, `Personal`, `Others`.
- **10 Income Categories** (`Family` and `Parents` strictly separate): `Salary`, `Family`, `Parents`, `Freelance`, `Business`, `Gift`, `Refund`, `Yield`, `Tuition`, `Others`.
