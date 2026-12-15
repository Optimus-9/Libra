# DESIGN.md — Libra Editorial Design System

## 1. Design Philosophy

Libra is a modern digital library system designed with editorial calm and operational clarity. Taking cues from **Linear**, **Apple Books**, **Readwise Reader**, and independent academic bookstores, the interface treats books, metadata, and circulation workflows with typographic precision rather than generic SaaS decoration.

### Core Principles

- **Paper & Ink Clarity**: Warm off-white paper surfaces paired with crisp hairline borders and high-contrast ink typography.
- **Restrained Authority**: Deep forest green anchors primary navigation and actions; muted ochre highlights editorial emphasis, shelf coordinates, and due-soon cues without visual noise.
- **No Unnecessary Ornament**: Zero purple/blue gradients, zero glassmorphism, zero emoji icons, zero decorative floating illustrations, and zero overly rounded pill clutter.
- **Honest Affordances**: Every visible badge, chart, and button reflects live Java API state. Unimplemented features are never displayed as placeholders.

---

## 2. Color Tokens

Defined centrally as CSS custom properties in `frontend/src/index.css` and mapped to Tailwind CSS v4 `@theme` tokens.

| Role | Token | Hex | Usage |
|---|---|---|---|
| Canvas Background | `--color-bg` | `#F7F6F2` | Primary page background (warm off-white) |
| Elevated Card | `--color-surface` | `#FFFFFF` | Cards, dialogs, tables, input backgrounds |
| Subtle Surface | `--color-surface-muted` | `#F0EFE9` | Sidebar background, table headers, subtle wells |
| Primary Brand | `--color-primary` | `#263F35` | Primary buttons, active navigation, key headings |
| Primary Hover | `--color-primary-hover` | `#1D3129` | Hover state for primary interactive elements |
| Primary Foreground | `--color-primary-fg` | `#FFFFFF` | Text/icons on primary forest green surfaces |
| Accent | `--color-accent` | `#B68D57` | Ochre accents, editorial rules, chart secondary series |
| Accent Soft | `--color-accent-soft` | `#F4EDE2` | Subtle ochre background tint for highlights |
| Ink Primary | `--color-ink` | `#202622` | Primary body text and headings |
| Ink Muted | `--color-ink-muted` | `#5A625D` | Captions, secondary metadata, form hints |
| Ink Subtle | `--color-ink-subtle` | `#7E8580` | Disabled labels, placeholders, tertiary dividers |
| Border Hairline | `--color-border` | `#E3E1D9` | Default `1px` card, input, and divider borders |
| Border Strong | `--color-border-strong` | `#CFCBC0` | Focus/hover neutral borders |
| Status Success | `--color-success` | `#265B43` | Available stock, returned status, DB/API healthy |
| Status Success Tint | `--color-success-bg` | `#EBF3EE` | Success alert and badge background |
| Status Warning | `--color-warning` | `#9A5A13` | Due-soon warnings, low stock alerts |
| Status Warning Tint | `--color-warning-bg` | `#FBF3E8` | Warning alert and badge background |
| Status Error | `--color-danger` | `#B42318` | Overdue loans, validation errors, unavailability |
| Status Error Tint | `--color-danger-bg` | `#FDF0EF` | Error alert and badge background |

---

## 3. Typography

- **Interface Font (`--font-sans`)**: `'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif` (bundled locally via `@fontsource/inter` so rendering is identical offline and online).
- **Editorial Serif (`--font-serif`)**: `'Lora', Georgia, Cambria, 'Times New Roman', serif` (bundled locally via `@fontsource/lora`). Reserved strictly for:
  - Landing page hero headline
  - Book detail title & featured editorial section headings
  - Cover typography on the local `BookCover` component
- **Monospace (`--font-mono`)**: `'JetBrains Mono', ui-monospace, SFMono-Regular, Menlo, monospace` for ISBNs, student codes, shelf coordinates (`FL-1 / CS-02 / B`), and API/endpoint identifiers.
- **Numeric Precision**: Apply `font-variant-numeric: tabular-nums` (`tabular-nums`) to all stat counters, fine amounts (`₹15.00`), dates, and table columns.

### Type Scale

| Element | Font | Size / Line Height | Weight | Tracking |
|---|---|---|---|---|
| Hero Display | `Lora` | `2.5rem` (40px) / `1.15` | `600` | `-0.02em` |
| Page Title | `Inter` or `Lora` (editorial) | `1.625rem` (26px) / `1.25` | `600` | `-0.015em` |
| Section Heading | `Inter` | `1.125rem` (18px) / `1.35` | `600` | `-0.01em` |
| Card Title | `Inter` | `0.9375rem` (15px) / `1.4` | `600` | `0` |
| Body | `Inter` | `0.875rem` (14px) / `1.6` | `400` | `0` |
| Metadata / Table Cell | `Inter` | `0.8125rem` (13px) / `1.45` | `400–500` | `0` |
| Micro Label / Eyebrow | `Inter` | `0.6875rem` (11px) / `1.3` | `600` | `0.06em` uppercase |

---

## 4. Layout, Geometry & Spacing

- **Container Widths**: `max-w-7xl` (1280px) for app shell workspace; `max-w-5xl` (1024px) for editorial reading/detail/about views.
- **Radii**:
  - Inputs, buttons, small alerts: `8px` (`rounded-lg`)
  - Cards, panels, modal dialogs: `10px` (`rounded-[10px]`)
  - Status tags & shelf labels: `6px` (`rounded-md`, rectangular with crisp border — avoid generic pill clouds)
- **Borders & Shadows**:
  - Prefer `1px solid #E3E1D9` over heavy shadows.
  - Card resting shadow: `0 1px 2px 0 rgba(32, 38, 34, 0.04)`.
  - Dialog / popover shadow: `0 12px 32px -8px rgba(32, 38, 34, 0.12)`.
- **Navigation Shell**:
  - Desktop: Persistent `240px` left sidebar (`#F0EFE9` with `1px` right border `#E3E1D9`) + sticky `56px` top bar (`#F7F6F2/95`) + fluid main workspace.
  - Mobile (`< 768px`): Compact top header with drawer trigger and responsive card/stacked table views.

---

## 5. Component Architecture (`shadcn/ui` Compatible JavaScript)

All base UI primitives live in `frontend/src/components/ui/` as plain JavaScript JSX components following the `shadcn/ui` pattern (`class-variance-authority` + `clsx` + `tailwind-merge` via `@/lib/utils`):

- **Base Primitives (`src/components/ui/`)**: `Button`, `Input`, `Label`, `Card`, `Badge`, `Dialog`, `Select`, `Table`, `Alert`, `Skeleton`
- **Libra Domain Components (`src/components/`)** (domain components):
  - `AppShell` — Shared authenticated role sidebar, mobile drawer, top bar, and user menu
  - `PageHeader` — Consistent title, optional subtitle, breadcrumb, and primary action slot
  - `BookCover` — Authentic category-paletted typographic cover (no external image scraping or AI art)
  - `BookCard` — Clean catalogue card showing cover, title, author, category, shelf coordinate, and availability
  - `StatusBadge` — Crisp rectangular status indicator (`ACTIVE`, `DUE SOON`, `OVERDUE`, `RETURNED`, `AVAILABLE`, `UNAVAILABLE`)
  - `StatCard` — Tabular numeric KPI card with optional subtle comparison caption
  - `DataTable` & `Pagination` — Accessible keyboard-friendly data tables
  - `EmptyState` & `ErrorState` — Honest empty guidance and actionable retry controls

---

## 6. Iconography & Data Visualization

- **Icons**: `lucide-react` exclusively (`size={16}` in buttons/inputs, `size={18}` in navigation, `strokeWidth={1.75}`). Always pair icons with visible text or `aria-label`. Never use emoji characters in UI chrome.
- **Charts**: `recharts` configured strictly with Libra tokens (`#263F35` primary bars/lines, `#B68D57` secondary bars, `#E3E1D9` dashed gridlines, `#5A625D` axis labels, `#FFFFFF` bordered custom tooltip).

---

## 7. Accessibility & Motion

- All interactive controls must preserve visible `2px` `#263F35` focus rings via `:focus-visible`.
- Color contrast meets WCAG AA (`#202622` on `#F7F6F2` > 12:1; `#FFFFFF` on `#263F35` > 10:1).
- Respect `prefers-reduced-motion: reduce`; keep transitions functional and under `150ms` (`transition-colors`, `transition-opacity`) without gratuitous hover bouncing or background animation.
