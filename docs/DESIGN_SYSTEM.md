# StarNook — Design System (Phase 3)

**Brand Essence:** Warm, tactile, editorial food & café journal. Visual-first without clutter, inspired by the precision of Beli, the editorial polish of Instagram, and the visual discovery warmth of Pinterest.

---

## 1. Color Palette (Light & Dark Themes)

### Light Theme ("Warm Alabaster & Terracotta")
| Token | Hex | Usage |
|---|---|---|
| `Background` | `#FAF6F0` | Primary screen canvas (warm paper alabaster) |
| `Surface` | `#FFFFFF` | Cards, elevated sheets, search bar |
| `SurfaceVariant` | `#F2EBE1` | Filter chips, subtle containers, image placeholders |
| `Primary` | `#C85A32` | Terracotta primary CTA, active badges, accent highlights |
| `OnPrimary` | `#FFFFFF` | Text/icons on primary |
| `PrimaryContainer` | `#FCE8DF` | Soft terracotta chip/badge background |
| `OnPrimaryContainer` | `#5C210C` | Text inside primary container |
| `Secondary` | `#3E6B52` | Sage/olive positive score & "Loved it" / saved match accent |
| `SecondaryContainer` | `#DFECE4` | Soft sage badge surface |
| `Tertiary` | `#D98A2B` | Saffron amber for "Good" tier & warm star highlights |
| `OnSurface` | `#1F1916` | Deep espresso ink (primary text — high WCAG AAA contrast) |
| `OnSurfaceVariant` | `#665B54` | Muted warm umber (secondary labels, metadata) |
| `Outline` | `#E3D9CE` | Hairline dividers & subtle strokes (used sparingly) |
| `Error` | `#B83227` | Destructive confirmation & error states |

### Dark Theme ("Espresso & Warm Terracotta")
| Token | Hex | Usage |
|---|---|---|
| `Background` | `#14110F` | Deep espresso charcoal |
| `Surface` | `#1E1916` | Elevated cards & bottom sheets |
| `SurfaceVariant` | `#2B2420` | Chips, placeholders, inactive tabs |
| `Primary` | `#E47B54` | Warm luminous terracotta (readable on dark) |
| `OnPrimary` | `#2A1006` | High-contrast ink on primary |
| `PrimaryContainer` | `#4D2416` | Soft dark terracotta chip container |
| `Secondary` | `#6FA888` | Luminous sage |
| `Tertiary` | `#F0AE52` | Warm saffron |
| `OnSurface` | `#F5EFE8` | Warm cream text |
| `OnSurfaceVariant` | `#B8ABA0` | Muted sand metadata |
| `Outline` | `#3A312B` | Subtle divider |

### Semantic Ranking Score Tokens
- **Tier High (`8.0–10.0` / Loved it):** Sage (`#3E6B52` light / `#6FA888` dark)
- **Tier Mid (`5.0–7.9` / It was good):** Saffron (`#C87A19` light / `#F0AE52` dark)
- **Tier Low (`1.0–4.9` / Wasn't for me):** Neutral Slate/Muted (`#6E6560` light / `#A39993` dark)

---

## 2. Typography Scale
- **Display / Editorial Titles:** `FontFamily.Serif` (Bold/SemiBold) for brand wordmark, hero place names, and editorial headers — gives StarNook an unmistakable magazine/notebook signature.
- **UI & Body:** `FontFamily.SansSerif` for crisp legibility at small sizes, chips, scores (`fontFeatureSettings = "tnum"` tabular numerals for aligned rankings), and buttons.
- **Scaling:** All text uses `sp` units and avoids fixed line-height clipping so Android 200% font scaling works cleanly.

---

## 3. Spacing, Radius & Elevation
- **Grid Unit:** `4.dp` base (`8.dp`, `12.dp`, `16.dp`, `20.dp`, `24.dp`, `32.dp`).
- **Screen Horizontal Margin:** `16.dp` (`20.dp` on tablet/medium widths).
- **Radii:**
  - Chips / Badges: `12.dp` or `50%` pill
  - Cards: `20.dp`
  - Hero sheets / modals: `28.dp` top corners
- **Elevation:** Minimal shadows (`0.dp`–`2.dp`), relying on warm tonal surface hierarchy (`#FAF6F0` canvas -> `#FFFFFF` cards) rather than heavy drop shadows or noisy borders.

---

## 4. Motion & Haptics
- Purposeful micro-interactions only: smooth spring scale on bookmark toggle, crisp crossfade on onboarding/ranking steps, and `HapticFeedbackType.TextHandleMove` / `LongPress` on ranking selection. Respect `ANIMATOR_DURATION_SCALE` / reduced motion.
