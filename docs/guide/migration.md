# Migration Guide

This guide covers two migration paths into COUI 17:

- **[Migrating from Material Design 3](#migrating-from-material-design-3)**: Architectural guide for re-skinning and restructuring Compose Material 3 apps to authentic ColorOS 17 (surface layers, COUI `Scaffold(edgeToEdge = true)` & backdrop blur topology, gallery vs app density scopes, `HighlightedIconButton`, `BottomFloatingNavigationBar` alignment rules, 24dp/Lp-2.5 group cards with `CardListPosition` icon-aligned dividers, and device verification checklist).
- **[Migrating from Miuix](#migrating-from-miuix)**: Mechanical coordinate, package, and API migration from Miuix.

---

## Migrating from Material Design 3

### 1. Pre-migration checks

Read these authoritative references before changing UI code:

- [Implementation Specification](./specification.md) — system widget mapping, density tiers (App / Gallery / Physical Popup), backdrop topology, `Overlay*` vs `Window*` hosts, color surface layers, and PLK110 ColorOS 17 verification targets.
- [Blur Effects](./blur.md) and `docs/pitfalls.md` — `LocalEdgeToEdge`, `scrollFraction` wiring, `extraHeight` fade-band clipping, and sibling-only backdrop recording.
- Audit six areas in the target app first: build/repository setup, theme/color tokens (`themes.xml` included), root navigation shell & shared `Scaffold`, top bars/search/tab strips, settings/preference framework, and dialogs/sheets/controls.

### 2. Core migration checklist (Material 3 → COUI 17)

1. **Inverted surface color hierarchy & soft dark grey default**:
   - Page canvas (`Scaffold`, `TopAppBar`, backdrop `drawRect`): `COUITheme.colorScheme.surface` (`#F0F1F2` light; override default dark from `Color.Black` to ColorOS 17 soft dark grey `#303030` and reserve `#000000` strictly for explicit AMOLED pure-black mode).
   - Cards (`Card`): `COUITheme.colorScheme.surfaceContainer` (`#FFFFFF` light / `#454545` soft dark / 10% white AMOLED). In Monet light mode, keep pure-white cards over a lightly tinted canvas rather than letting MaterialKolor invert them.
   - Dialogs / Bottom Sheets: `COUITheme.colorScheme.background` (`#FFFFFF` light / `#1E1E1E` dark — never tint grey).
   - Provide `LocalBlurEnabled` (API 33+) and `LocalSquircleEnabled provides true`, bridge `COUITheme.colorScheme` into `MaterialTheme` / `MaterialExpressiveTheme` for residual M3 widgets, and **re-provide the `COUITheme` `LocalIndication` inside MaterialTheme** so `COUIIndication` and `HoldDownInteraction` are not overwritten by Material `ripple()`.
2. **COUI `Scaffold(edgeToEdge = true)` & Backdrop Blur**:
   - Replace `androidx.compose.material3.Scaffold` with `io.github.suqi8.coui.kmp.basic.Scaffold(edgeToEdge = true)`. Material 3's `Scaffold` does **not** provide `LocalEdgeToEdge = true`, causing `AppBarBlurOverlay` / `TopAppBar(gradientGlass = true)` to silently render with zero blur; COUI's `Scaffold` also hosts `COUIPopupHost` for `Overlay*` popups/dialogs/sheets.
   - Record scrolling content inside `Modifier.layerBackdrop(pageBackdrop)` (pre-filling `drawRect(containerColor)` before `drawContent()`), and provide `LocalBackdrop provides pageBackdrop` strictly to sibling slots (`topBar`, `bottomBar`, `floatingActionButton`).
   - Do not clip lists below the top bar with `Column(Modifier.padding(top = contentPadding.calculateTopPadding()))`; pass `contentPadding` directly to scrollable lists or move tab strips into a unified `AppBarBlurOverlay` two-row header (`TwoRowExtraHeight`).
3. **Top App Bar & Action Buttons**:
   - Wrap top bar content inside `AppBarBlurOverlay(scrollFraction = ...)` (or use `TopAppBar` / `SmallTopAppBar(gradientGlass = true)`) with `scrollFraction` driven by `AppBarBlurOverlayDefaults.scrollAlpha` (0f at rest, fading in on scroll). Keep glass blur enabled in selection/action mode and reader top bars (`backgroundColor = null`) rather than falling back to flat grey fills.
   - Replace naked Material `IconButton`s with `HighlightedIconButton(modifier = Modifier.couiTopAppBarActionItem())` spaced by `TopAppBarDefaults.ActionMenuItemSpacing` (10dp). Wrap primary tab actions in `LocalDensity provides rememberGalleryDensity()`; keep secondary pages in app density.
   - Replace Material `DropdownMenu` with `OverlayListPopup` + `ListPopupColumn` + `DropdownImpl(role = Role.Button, groupKey = ...)` (pass a uniform `groupKey` to suppress excess dividers between items).
4. **Floating Bottom Navigation Bar**:
   - Place `.fillMaxWidth()` and `.padding(bottom = BottomFloatingNavigationBarDefaults.navigationBarPadding())` on an **outer app-density `Box`**, then wrap a bare `BottomFloatingNavigationBar { ... }` inside `CompositionLocalProvider(LocalBackdrop provides homeBackdrop, LocalDensity provides rememberGalleryDensity())`.
   - **Never** pass `Modifier.padding(bottom = ...)` or `Modifier.fillMaxWidth()` directly to `BottomFloatingNavigationBar(modifier = ...)` — `modifier` targets the inner `FloatingCapsuleRow`, which stretches the capsule height and shifts icons and labels upward inside the pill.
   - Hide the floating bottom bar when `WindowInsets.ime` is visible so keyboards never push it to mid-screen; animate show/hide with offset only (no alpha `fadeIn`/`fadeOut` or `if (visible)` unmount) so `BottomBarMaterialView` keeps its glass material intact.
5. **Settings Group Cards & Icon-Aligned Dividers**:
   - Preference groups must use `Card(cornerRadius = CardDefaults.GroupCornerRadius /* 24dp */, weight = CardDefaults.GroupWeight /* Lp 2.5 */, insideMargin = PaddingValues(0.dp))` — not the standalone `Card()` default (`17dp / Lp 3.0`).
   - Clip the inner `Column` of clickable group cards with `Modifier.clip(SquircleShape(CardDefaults.GroupCornerRadius, squircleEnabled = isSquircleEnabled(), weight = CardDefaults.GroupWeight))` (keeping default `capsuleCircleBlend = true`) so Android's circumscribing hardware rounded-rect clip never leaks 3–5px of hold-down grey tint past 1-row or multi-row card corners.
   - Use COUI `BasicComponent`, `ArrowPreference`, `SwitchPreference`, and `CheckboxPreference` with `cardListPosition = cardListPositionOf(index, count)`. Never add manual `HorizontalDivider`s between rows — `BasicComponent` draws the `0.33dp` hairline starting flush with the title text (never underneath leading icons) and adds `2dp` head/tail padding automatically.
   - Use `SmallTitle` above group cards with zero gap below the header and `16dp` spacing below each card.
6. **Controls, Forms & Overlays**:
   - `PrimaryTabRow` / `SegmentedButtonRow` → `TabRowWithContour(backdrop = LocalBackdrop.current)` in top bars (remember `backdrop` defaults to `null` and silently degrades to flat), or COUI Demo "Solid" preset (`opaqueTabRowColors` + `backdrop = null` + `containerStroke` + `indicatorStroke`) inside bottom sheets; `PrimaryScrollableTabRow` → `ChipTabGroup`.
   - `Switch`, `Checkbox(state = ToggleableState(...), onClick = ...)`, `RadioButton`, `Slider` (or `BottomFloatingCapsule` + `BottomFloatingAccessoryBall` for reader/progress overlays sharing the native `BottomBarMaterialView` glass), `VerticalScrollBar` + `rememberScrollBarAdapter` for edge fast-scrolling, `PullToRefresh`, `WindowAlertDialog` / `OverlayDialog`, `OverlayBottomSheet`, `InputView` (`TextFieldMode.None`, **never** `TextFieldMode.Rectangle` wireframes for ColorOS 17 forms), in-place `TopAppBarSearchBar`, `TagView` + `EmptyState` + single-row transparent `BreadcrumbBar` (never stack 3 rows of chrome bars).
7. **COUI 17 Overlay Host, Nested Blur & Anchoring Rules (Real-World Pitfalls)**:
   - **Root `COUIPopupHost` must receive `LocalBackdrop`**: `OverlayBottomSheet` (`renderInRootScaffold = true`) composes inside the root `Scaffold`'s `COUIPopupHost`. Always wrap the root screen content in `Modifier.layerBackdrop(rootBackdrop)` and pass `LocalBackdrop provides activeRootBackdrop` into `COUIPopupHost()` (not just `topBar`/`bottomBar`), or every `OverlayBottomSheet` falls back to opaque flat white. Keep sheet cards at `CardDefaults.defaultColors()` (pure white in light mode) over the frosted translucent panel, and use `surfaceContainerHigh` only for inner filter pills/slider pills/tiles.
   - **Popups opened inside `OverlayBottomSheet` must blur the sheet & cards, not bleed through**: `OverlayListPopup` / `OverlayCascadingListPopup` inside a bottom sheet now receive `LocalOverlayPopupBackdrop` (recorded by `BottomSheetContentLayout` via `rememberLayeredBackdrop` over the sheet dim + panel surface + white cards) so menus never sample straight through to the root window content behind the sheet.
   - **Avoid center-drifting dropdowns & restore `LocalIndication` hold-down state**: `ListPopupDefaults.DropdownPositionProvider` ignores `alignment` and centers horizontally on `anchorBounds`. Use `OverlayDropdownPreference` (which uses `preciseClickAnchor`), or tighten custom dropdown row anchors strictly around the trailing value/arrow `Box` paired with `clickSelectMenuPositionProvider(...)` / `ContextMenuPositionProvider`. In hybrid `COUITheme { MaterialExpressiveTheme { ... } }` apps, capture `val couiIndication = LocalIndication.current` from `COUITheme` and re-provide `LocalIndication provides couiIndication` inside `MaterialTheme`/`MaterialExpressiveTheme`, emit `HoldDownInteraction.HoldDown()`/`Release` while custom sheet dropdowns are expanded, and clip clickable group-card children with `SquircleShape(CardDefaults.GroupCornerRadius, squircleEnabled = isSquircleEnabled(), weight = CardDefaults.GroupWeight)` (default `capsuleCircleBlend = true`) so Android's hardware rounded-rect card clip never leaks hold-down tints at the corners. Keep frosted glass highlight `TabRowWithContour(backdrop = ...)` in top bars while using the COUI Demo "Solid" preset (`TabRowWithContour` with `opaqueTabRowColors(selectedBackgroundColor = if (isDark) Color(0xFF5D5D5D) else Color(0xFFF6F7F7))`, `backdrop = null`, `containerStroke(isDark)`, `indicatorStroke(isDark)`) inside bottom sheets, and keep top hero cover backdrops pinned at `y = 0` behind `PullToRefresh` (growing height by pull offset) instead of placing them inside `LazyColumn` item 0. Do not add extra outline strokes/padding around sheet header `⋮` buttons — use standard 40dp `HighlightedIconButton(Modifier.couiTopAppBarActionItem())` backed by `LocalCouiToolbarBackdrop`.
   - **Keep `BottomBarMaterialView` alive across visibility toggles**: Never unmount/recreate `BottomFloatingNavigationBar` / `BottomFloatingAccessoryNavigationBar` with `if (visible)` (e.g. hiding reader bars on filter tab switch), which drops `COUIMaterialEffect` until rebind; animate `offset`/visibility while keeping the view attached.
8. **ColorOS 17 Predictive Back Gesture & Platform Readiness**:
   - Enable `android:enableOnBackInvokedCallback="true"` on `<application>` and the main `<activity>`.
   - **ColorOS 17 `onBackProgressed` workaround (required)**: ColorOS 17's `ViewRootImpl.setView` sets `PRIVATE_FLAG_APP_PROGRESS_GENERATION_ALLOWED` (`0x80`) on `DecorView` without forwarding `MotionEvent`s to `WindowOnBackInvokedDispatcher`, causing SystemUI's `BackAnimationController` to withhold `onBackProgressed` updates after `onBackStarted`. Re-applying `windowManager.updateViewLayout(window.decorView, window.attributes)` inside `window.decorView.post { ... }` in `onAttachedToWindow()` clears that private flag in WMS.
   - Match ColorOS 17 page slide rhythm with `PredictiveBackHandler` + `Animatable`: `320ms`, `CubicBezierEasing(0.3f, 0f, 0.1f, 1f)`, `-25%` underlying parallax + `predictiveBackBackgroundScrim`, full-screen `SquircleShape` clipping on underlying compressed blur containers (no square corners), and proportional remaining exit duration on commit. Keep primary bottom-nav tabs horizontally paged rather than nested pop animations.
   - On Android 17 (`SDK 37+`) LAN/WebDAV/SMB discovery features, declare and request `ACCESS_LOCAL_NETWORK`; always overwrite-install test builds with `adb install -r --no-incremental` to preserve user data/plugins.

### 3. Verification Checklist

- **Static audit**: grep for remaining `material3.(TopAppBar|IconButton|Switch|Checkbox|RadioButton|Slider|NavigationBar|PrimaryTabRow|HorizontalDivider)`, `TextFieldMode.Rectangle`, missing `COUIPopupHost` `LocalBackdrop`, unanchored full-width `OverlayListPopup` (`DropdownPositionProvider`), `BottomFloatingNavigationBar(modifier = ...)` padding/fillMaxWidth, and confirm `GroupCornerRadius`/`GroupWeight` + `cardListPosition` across all settings cards.
- **Theme matrix**: verify Default Light, Default Dark, AMOLED Black, and Monet Light/Dark (no inverted light cards, frosted translucent sheets with pure-white group cards, clean scroll-driven blur fade-in).
- **On-device visual check (`560dpi` + simulated `wm density 620` ~328dp width)**: verify zero text truncation at 620dpi, circular glass `HighlightedIconButton` rims & halos (including action mode & reader topbars), vertically centered icons/labels inside the 56dp floating capsule (hiding on IME and surviving show/hide cycles cleanly), 24dp Lp-2.5 settings group corners with monotonic 1px corner transitions under hold-down (`[224,224,224]` light / `[106,106,106]` dark) on both 1-row and multi-row cards, dividers starting strictly at title text, non-bleeding/properly anchored popups inside bottom sheets, Solid sheet `TabRowWithContour` vs frosted glass topbar `TabRowWithContour`, continuous `y = 0` pull-to-refresh hero backdrops, squircle-clipped feathered predictive back previews, and zero crashes in `logcat`.

---

## Migrating from Miuix

COUI is based on [Miuix](https://github.com/compose-miuix-ui/miuix) and keeps the same overall API surface, so migrating an existing Miuix project is mostly a mechanical rename: swap the dependency coordinates, update the package prefix, and rename a handful of `Miuix*` symbols to their `COUI*` counterparts. This page walks through every step.

::: tip
After migration your app keeps working with the same component set — but the visuals change from Xiaomi HyperOS to ColorOS design (colors, corner radii, motion curves, press feedback). See [Behavioral and visual differences](#behavioral-and-visual-differences) below.
:::

## 1. Update dependencies

Replace the Miuix Maven coordinates (`top.yukonga.miuix.kmp`) with the COUI 17 coordinates (`io.github.costben.coui17`). Every module has a 1:1 counterpart:

| Miuix module | COUI module |
| :-- | :-- |
| `top.yukonga.miuix.kmp:miuix-ui` | `io.github.costben.coui17:coui-ui` |
| `top.yukonga.miuix.kmp:miuix-preference` | `io.github.costben.coui17:coui-preference` |
| `top.yukonga.miuix.kmp:miuix-icons` | `io.github.costben.coui17:coui-icons` |
| `top.yukonga.miuix.kmp:miuix-blur` | `io.github.costben.coui17:coui-blur` |
| `top.yukonga.miuix.kmp:miuix-squircle` | `io.github.costben.coui17:coui-squircle` |
| `top.yukonga.miuix.kmp:miuix-nav` | `io.github.costben.coui17:coui-nav` |
| `top.yukonga.miuix.kmp:miuix-shader` | `io.github.costben.coui17:coui-shader` |
| `top.yukonga.miuix.kmp:miuix-core` | `io.github.costben.coui17:coui-core` |

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.costben.coui17:coui-ui:1.2.0")
            // Optional modules, same pattern:
            implementation("io.github.costben.coui17:coui-preference:1.2.0")
            implementation("io.github.costben.coui17:coui-icons:1.2.0")
        }
    }
}
```

COUI additionally ships `io.github.costben.coui17:coui-navigation3-ui`, an integration for androidx Navigation 3 — see [Navigation 3](../guide/navigation3.md).

## 2. Update the package prefix

Every package moves from `top.yukonga.miuix.kmp.*` to `io.github.suqi8.coui.kmp.*` with the sub-package structure unchanged (`basic`, `theme`, `utils`, `icon`, `extra`/`preference`, `blur`, `nav`, …). A single find-and-replace over your sources handles it:

```shell
# macOS / Linux (run from your project root)
grep -rl "top.yukonga.miuix.kmp" src | xargs sed -i 's/top\.yukonga\.miuix\.kmp/io.github.suqi8.coui.kmp/g'
```

On Windows, use your IDE's "Replace in Files" (`Ctrl+Shift+R` in Android Studio / IntelliJ) with `top.yukonga.miuix.kmp` → `io.github.suqi8.coui.kmp`.

## 3. Renamed APIs

All `Miuix*`-prefixed symbols are renamed to `COUI*`. The mapping is exactly 1:1:

| Miuix | COUI |
| :-- | :-- |
| `MiuixTheme` (composable + object) | `COUITheme` |
| `MiuixIndication` | `COUIIndication` |
| `MiuixPopupUtils` | `COUIPopupUtils` |
| `MiuixPopupHost` | `COUIPopupHost` |
| `MiuixScrollBehavior` | `COUIScrollBehavior` |
| `MiuixIcons` | `COUIIcons` |
| `MiuixOverscrollEffect` | `COUIOverscrollEffect` |
| `MiuixOverscrollFactory` | `COUIOverscrollFactory` |
| `NavTransitions.MiuixDefault` | `NavTransitions.COUIDefault` |
| `BadgedBox` | `BadgeBox` (signature also changed, see below) |

A second find-and-replace of `MiuixTheme` → `COUITheme`, `MiuixIcons` → `COUIIcons`, etc. covers these. The `folmeSpring` easing helper (formerly in `MiuixEasing.kt`, now `COUIEasing.kt`) keeps its name — no code change needed there.

## 4. Changed APIs

A few components were rebuilt for ColorOS and their signatures differ.

### Badge

Miuix's `Badge` takes free-form content; COUI's `Badge` is count-based and picks its form automatically — a dot when `count <= 0`, a number capsule for a positive count, and an ellipsis form for large counts. `BadgedBox` is renamed to `BadgeBox` and gains an `overhang` parameter controlling how far the badge sticks out of the content.

```kotlin
// Miuix
BadgedBox(badge = { Badge { Text("8") } }) { Icon(...) }

// COUI
BadgeBox(badge = { Badge(count = 8) }) { Icon(...) }
```

### TextField

COUI's `TextField` adds a `backgroundMode: TextFieldMode` parameter defaulting to `Line` (bottom underline, ColorOS 17 dialog and inline edit form). For page forms prefer [InputView](../components/inputview.md) or a standalone `Card` + `None` (undecorated); for search or floating composers use [SearchBar](../components/searchbar.md) or a capsule floating material bar. `Rectangle` (stroked rounded rectangle) is retained only for legacy `COUIEditText` compatibility and is **not recommended for new ColorOS 17 UI**. Related default changes and additions:

- `useLabelAsPlaceholder` now defaults to `true` (ColorOS fields use a hint instead of a floating label; Miuix defaulted to `false`).
- New parameters: `justShowFocusLine`, `isError`, `maxCount` (character counter), `showClearButton`, `showPasswordToggle`.
- `insideMargin` and `textStyle` defaults now depend on the selected mode.

For the ColorOS "card input" with a separate title above the field, use the new [InputView](../components/inputview.md) instead.

### PressFeedbackType

`PressFeedbackType` (used by `Card` and other pressables) gains a new `Tint` value — the COUI press-mask feedback. Any exhaustive `when` over it stops compiling until you add the new branch (or an `else`):

```kotlin
when (pressFeedbackType) {
    PressFeedbackType.None -> ...
    PressFeedbackType.Sink -> ...
    PressFeedbackType.Tilt -> ...
    PressFeedbackType.Tint -> ... // new in COUI
}
```

### Dialog content padding

`OverlayDialog` / `WindowDialog` deliberately apply **no padding** to the `content` slot, so button bars and dividers can span the full dialog width (matching ColorOS). If your Miuix dialogs relied on built-in content insets, wrap your content in its own padding — `24.dp` horizontal matches the COUI title/summary insets:

```kotlin
OverlayDialog(show = showDialog, title = "Title", onDismissRequest = { ... }) {
    Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
        // dialog body
    }
}
```

If you show many dialogs, wrap this once in your own `AppDialog` composable instead of padding every call site.

### TopAppBar

The navigation icon already carries a built-in `navigationIconPadding` of `16.dp`. If you added your own start padding around the back button under Miuix, remove it — otherwise the icon sits too far from the edge.

### TabRow

`TabRow` is visually rebuilt as ColorOS segment buttons. The signature is compatible, with small differences: `itemSpacing` defaults to `0.dp` (was `9.dp`; `TabRowWithContour` was `5.dp`), the plain `TabRow` defaults to a transparent background and accepts an `indication` parameter, and `TabRowWithContour` gains a `contourPadding` parameter.

### Switch

`Switch` gains `isLoading: Boolean = false` — while loading, the thumb shows the COUI spinner and the switch cannot be toggled (mirroring ColorOS async settings).

## 5. Migrating from an older Miuix (the `extra` package)

Older Miuix releases shipped a `top.yukonga.miuix.kmp.extra` package with `Super*`-prefixed components. Both Miuix and COUI have since split it up; if your project still uses `extra.*`, map as follows:

| Old Miuix (`extra.*`) | COUI |
| :-- | :-- |
| `SuperDialog` | `overlay.OverlayDialog` (or `window.WindowDialog`) — `show` is now a plain `Boolean` instead of `MutableState<Boolean>` |
| `SuperCheckbox` | `coui-preference`: `preference.CheckboxPreference` |
| `SuperSwitch` | `coui-preference`: `preference.SwitchPreference` |
| `SuperArrow` | `coui-preference`: `preference.ArrowPreference` |
| `SuperDropdown` | `coui-preference`: `preference.OverlayDropdownPreference` / `WindowDropdownPreference` |
| `SuperSpinner` | `coui-preference`: `preference.OverlaySpinnerPreference` / `WindowSpinnerPreference` |
| `CheckboxLocation` | `coui-preference`: `preference.CheckboxLocation` |
| `WindowBottomSheet` | `window.WindowBottomSheet` (package changed only) |

The preference components live in the separate `coui-preference` artifact — add it to your dependencies if you only had `miuix` before. Old direct styling parameters (such as `TextField`'s `backgroundColor`) have generally moved into the corresponding `Defaults.…Colors(...)` factories.

## 6. Custom color schemes

The `Colors` constructor keeps Miuix's parameter order, so a fully custom scheme built with positional arguments carries over unchanged and keeps compiling. That said, consider deleting your custom palette entirely — `lightColorScheme()` / `darkColorScheme()` now return the native ColorOS 16 palette, which is usually what a COUI app wants; a real-world migration removed ~220 lines of custom colors this way.

## 7. Behavioral and visual differences

The API stays familiar, but every component is rethemed to ColorOS 16:

- **Colors**: the color scheme values follow ColorOS (accent, container and surface colors differ from HyperOS); keep using `COUITheme.colorScheme.*` and your code picks the new values up automatically.
- **Shape and metrics**: corner radii, paddings and component sizes follow the ColorOS specification.
- **Motion**: animation curves and press feedback (scale/tint) follow COUI's motion design.
- **Dynamic color**: Monet / dynamic color is still supported through `ThemeController` (`ColorSchemeMode.MonetSystem`, `MonetLight`, `MonetDark`), exactly as before — see [Theme System](../guide/theme.md).

## 8. New components

Migrating also unlocks components that do not exist in Miuix:

- [Chip](../components/chip.md) — capsule-shaped checkable filter tag.
- [TopTips](../components/toptips.md) — tip banner shown at the top of a page.
- [Stepper](../components/stepper.md) — minus/plus integer stepper.
- [InputView](../components/inputview.md) — ColorOS card input with title and error caption.
- [CodeTextField](../components/codetextfield.md) — verification-code input with per-digit cells.
- [DatePicker](../components/datepicker.md) — year/month/day wheel picker.
- [TimePicker](../components/timepicker.md) — hour/minute (and AM/PM) wheel picker.
- [FullPageStatement](../components/fullpagestatement.md) — first-launch user agreement page.
- [ColorSwatchPicker](../components/colorswatchpicker.md) — swatch-based color picker.
- [LoadingButton](../components/loadingbutton.md) — button with built-in loading dots.
- [LoadingDialog](../components/loadingdialog.md) — rotating-spinner progress dialog (Overlay/Window variants).
- [SecurityDialog](../components/securitydialog.md) — security statement dialog (Overlay/Window variants).
- New preferences: [ButtonPreference](../components/buttonpreference.md), [ListPreference / MultiSelectListPreference](../components/listpreference.md), [MarkPreference](../components/markpreference.md), [RecommendedPreference](../components/recommendedpreference.md), [SwitchLoadingPreference](../components/switchloadingpreference.md).
