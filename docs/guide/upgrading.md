# Upgrading

## 1.1.0 → 1.2.0

### Extended icons are the ColorOS 17 drawings

The icons in `coui-icons` are now the ones ColorOS 17 draws, taken from the ColorOS system apps.
They come in a single weight, so `COUIIcons.Light.<Name>`, `Normal.<Name>`, `Regular.<Name>`,
`Medium.<Name>` and `Demibold.<Name>` are removed. Use `COUIIcons.<Name>` instead; the icon names
are unchanged.

```kotlin
// Before
Icon(imageVector = COUIIcons.Light.Settings, contentDescription = "Settings")

// After
Icon(imageVector = COUIIcons.Settings, contentDescription = "Settings")
```

The shapes changed with the new drawings, so check icon sizes in your layouts after upgrading.

Switch the Maven group to `io.github.costben.coui17` and update the version in every COUI
coordinate you depend on (Kotlin imports remain `io.github.suqi8.coui.kmp.*` for drop-in
compatibility):

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.costben.coui17:coui-ui:1.2.0")
            implementation("io.github.costben.coui17:coui-preference:1.2.0")
            implementation("io.github.costben.coui17:coui-icons:1.2.0")
        }
    }
}
```

### Compatibility with 1.1.0

The upgrade is source- and binary-compatible, and the claim is verified rather than assumed:

- **Source compatible.** Every parameter added since 1.1.0 carries a default, so call sites written
  against 1.1.0 compile unchanged.
- **Binary compatible on the JVM (Android and desktop).** Every public member the 1.1.0 artifacts
  exposed is declared again by the 1.2.0 artifacts, so an application compiled against 1.1.0 keeps
  linking without a rebuild. `verification/compat-consumer` checks this: it compiles a 1.1.0-shaped
  consumer against both releases and runs the 1.1.0-compiled bytecode against the new artifacts.
- **Kotlin/Native (iOS, macOS) and web.** Those consumers recompile from source, so source
  compatibility is the contract that applies.

One exception, with no user-visible effect: two compiler-generated lambda accessors inside
`ComposableSingletons$TopAppBarKt` could not be re-declared. They are referenced only from
`TopAppBarKt` within the library itself, never from consumer bytecode, so no application can link
against them.

A rebuild is therefore not required — but update the version to pick up the new components.

### New component capabilities

- `Chip` gained a close button and its own dismiss touch target.
- `Slider` gained `secondaryProgress`, and the range and vertical sliders gained the matching
  secondary track.
- `Button` gained a `Tiny` size tier.
- `CircularProgressIndicator` gained `error` and `pause` states.
- A centred warning dialog variant and a horizontal progress dialog variant are available for both
  the overlay and window dialog hosts.
- `TopTips` gained a custom content slot alongside the existing marquee behaviour.
- `RecommendedPreference` gained `enabled` with a matching disabled visual state.

All of the above are additions with defaults that preserve the previous behaviour, so no call site
needs to change.

### Documentation and tooling

The published `-javadoc` artifacts now contain the real Dokka output, and every module ships a
committed API dump (`apiCheck` runs in CI).

## 1.0.0 → 1.1.0

Update the version in every COUI coordinate you depend on:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.suqi8.coui.kmp:coui-ui:1.1.0")
            implementation("io.github.suqi8.coui.kmp:coui-preference:1.1.0")
            implementation("io.github.suqi8.coui.kmp:coui-icons:1.1.0")
        }
    }
}
```

This release recalibrates most components against ColorOS 16 — partly from the ColorOS 16 design
language, partly from measuring the real thing on a device. Two of them corrected values we had
inherited from Miuix and never checked. **Expect visible changes even where you changed nothing**,
and give your screens a look after upgrading.

### One compile break

`InfiniteProgressIndicator` lost its `orbitingDotSize` parameter, along with
`ProgressIndicatorDefaults.DefaultInfiniteProgressIndicatorOrbitingDotSize`. The indicator used to
be a ring with a dot orbiting inside it — a Miuix design with no counterpart in COUI, which draws a
bare arc whose sweep pulses as it spins. There is no dot left to size.

```kotlin
// Before
InfiniteProgressIndicator(size = 40.dp, strokeWidth = 3.dp, orbitingDotSize = 4.dp)

// After — drop the argument
InfiniteProgressIndicator(size = 40.dp, strokeWidth = 3.dp)
```

The same arc is also available directly as `RotatingProgressIndicator`, with the two size tiers COUI
ships (16dp and 26dp).

### Text is taller

Every entry in `COUITheme.textStyles` now carries the line-spacing multiplier its COUI text
appearance declares, so text occupies more vertical space than it did in 1.0.0. `headline1` also
dropped from 17sp to **16sp**: a preference title measured 21.71dp on a ColorOS 16 device, which is
16sp at COUI's multiplier, not the 17sp Miuix used.

If you sized a container to fit a specific string, re-check it. If you were compensating for the
tightness with your own `lineHeight`, remove it — you will now be adding leading twice.

### Rows and dialogs shifted

- A row's height now depends on its position in its card group: a standalone row is 4dp taller than
  a middle row, and a first or last row 2dp taller, on the edge that is rounded. Nothing changes
  unless you pass `cardListPosition`, which every preference component now accepts.
- Dialog button bars stack vertically when a label is too wide to fit, instead of squeezing it. The
  stacked tier has its own metrics, and the buttons reverse order — cancel moves from the far left
  to the bottom.
- Dialog bar buttons no longer shrink when pressed, and their press tint fills the whole cell as a
  square rather than a capsule. `Button` and `TextButton` gained `pressScaleEnabled` for this;
  it defaults to `true`, so your own buttons are unaffected.

### Dropdown menus behave differently

The flat dropdown was rebuilt around COUI's own gesture model, so the interaction changed rather
than just the pixels:

- On a menu short enough not to scroll, **dragging moves the highlight between rows** and releasing
  selects whichever row the finger is over — not the one first pressed. Each row crossed fires a
  haptic. Once the menu scrolls, dragging scrolls it instead.
- A dropdown opened from a preference row now appears **at the point you tapped**, not centred under
  the row.
- Menus no longer dim the content behind them. `enableWindowDim` now defaults to `false` on
  `OverlayListPopup`, `WindowListPopup` and both cascading popups; pass `true` if you want the old
  behaviour.
- Rows are separated by hairlines, and the ones next to the pressed row fade out while it is held.

### New in this release

`DialogButtonBar` (with `DialogButtonBarAction`) replaces hand-rolled dialog button rows and handles
the vertical stacking for you. Dropdown items gained a `hint` slot for a trailing badge, an `alert`
flag for destructive entries, and `DropdownEntry.title` for in-menu group headers.

## Older versions

Coming from Miuix rather than an earlier COUI release? See [Migrating from Miuix](./migration.md).
