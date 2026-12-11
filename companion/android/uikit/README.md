# Church Drive UI kit (`:uikit`)

The bars and presence logic every Church Drive screen shares, with no Material, Home Assistant types or JSON, so the Android app and the Entrance
wall panel (J45PER/PanelElevateForClive) draw exactly the same thing.

- `BarSlider`: the slider bar (fill = level, white handle, label left, value right, optional `snap`).
- `PresencePill` plus `Presence`, `presenceLine`, `presenceFraction`, `withLive`: the presence line and draining countdown.

Colours and sizes are parameters; each app maps its own theme onto them. Reading the house's `church_drive/presence` answer stays in each app.

Use from another project (JitPack builds it from a git tag, `uikitVersion` sets the version):

    implementation("com.github.J45PER:church-drive-cards:<tag>")   // JitPack: module path may need adjusting
    // or publish `:uikit:publishReleasePublicationToMavenLocal` and use com.churchdrive:uikit:<version>

Not yet used by `:app`: the app still has its own copies in `Presence.kt` and `core/.../BarSlider.kt`. Switching it over (and deleting those) is a
separate step once this module has built green in CI.
