# Church Drive UI kit (`:uikit`)

**Verbatim copies of the real app files**, so a second app (the Entrance wall panel, J45PER/PanelElevateForClive) draws exactly what the Church Drive
apps draw. The originals are untouched and still used by `:core` and `:app`.

| Copied file | Original |
|---|---|
| `ui/BarSlider.kt`, `ui/Pending.kt`, `ui/HaApi.kt`, `ui/Theme.kt`, `ui/StateColors.kt`, `ui/UiKit.kt`, `ui/CliveColours.kt`, `ui/LiveColours.kt`, `ui/SavedColours.kt` | `core/src/main/java/com/churchdrive/app/ui/` |
| `ha/Models.kt`, `ha/Registry.kt` | `core/src/main/java/com/churchdrive/app/ha/` |
| `ui/Presence.kt`, `ui/LightSettingsData.kt` | `app/src/main/java/com/churchdrive/app/ui/` |
| `PresenceTest.kt` | `app/src/test/java/com/churchdrive/app/` |
| `ui/BrandFont.kt` (excerpt: only `BrandFont`; `R` is this module's) and `res/font/*.ttf` (Instrument Sans) | `ui/BrandSplash.kt`, `core/src/main/res/font/` |
| `ui/HaIcon.kt`, `ui/CdVectors.kt`, `ui/CdIcons.kt` | `core/src/main/java/com/churchdrive/app/ui/` |
| `ha/IconPack.kt` | `core/src/main/java/com/churchdrive/app/ha/` |
| `ui/LightPill.kt` (EXCERPT: `LightPill` and its helpers from `Lights.kt` and `LightSettings.kt`, minus the scenes parameter and press-and-hold settings; see its header) | `app/.../ui/Lights.kt`, `app/.../ui/LightSettings.kt` |

Same packages as the originals, so the code is identical and a later switch-over of the apps is a delete, not a rewrite. Because of that, **no module
may depend on both `:core` and `:uikit`** (duplicate classes).

To change a design: change the original in `:core`/`:app`, then re-copy the file here. Don't edit the copies.

Use from another project: publish with `:uikit:publishReleasePublicationToMavenLocal` (`com.churchdrive:uikit:<uikitVersion>`) or build it from a git tag
with JitPack.
