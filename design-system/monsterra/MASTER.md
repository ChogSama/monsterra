# MONSTERRA — Design System ("1996 × Modern Precision")

> **Direction:** 50% 1996 desktop computing & classic handheld nostalgia, 50% modern Swiss graphic precision.  
> **Stack:** Java 21, JavaFX 21.0.6, Maven Wrapper (`./mvnw`), JetBrains Mono (Regular & Bold).

## 1. Semantic Color Tokens (`src/main/resources/ui/css/tokens.css`)

| Role | Token | Hex |
|---|---|---|
| Application Canvas | `-bg-app` (`-color-ivory`) | `#E7DFC9` |
| Primary Surface | `-surface-primary` | `#F1EBDA` |
| Secondary / Chrome | `-surface-secondary` (`-color-beige`) | `#CFC5A8` |
| Recessed Panel | `-surface-recessed` | `#DDD4BA` |
| Primary Action | `-color-olive-deep` / `-color-olive-hover` | `#65664B` / `#56573F` |
| Dusty Olive Accent | `-color-olive-dusty` | `#A3A17A` |
| Primary Text | `-text-primary` (`-color-ink`) | `#292821` |
| Secondary Text & Borders | `-text-secondary` / `-border-strong` (`-color-brown`) | `#514638` |
| Muted Metadata | `-text-muted` | `#6C6350` |
| Status (Success / Warning / Error) | `-status-success` / `-status-warning` / `-status-error` | `#4A6840` / `#8C5E23` / `#8E3A32` |

## 2. Typography & Grid Rules

- **Primary Typeface:** `JetBrains Mono` (fallback `Menlo`, `Monospaced`) — full Vietnamese diacritics, tabular numeric alignment.
- **Grid:** Swiss desktop layout (`BorderPane` persistent Top Bar + Bottom Status Bar, responsive `GridPane` 2-column & 3-column structures, `24px`/`16px` gutters, `28px/32px` margins).
- **Controls:** `6px` restrained corner radius, `1.5px` dark brown borders, subtle 1px top highlight bevel (`#F8F4E8`), zero drop shadows, unmistakable keyboard focus border (`2px #292821`).
- **Motion:** Zero decorative particles, zero continuous ambient loops; only calm `110–160ms` fades respecting `reducedMotion`.
