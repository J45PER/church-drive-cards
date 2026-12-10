# cd-ui-kit

The Church Drive UI elements that a second app needs, as a small standalone Android library, so the Church Drive phone app and the **Entrance wall panel**
([`J45PER/PanelElevateForClive`](https://github.com/J45PER/PanelElevateForClive), module `dashboard`) draw the same bars and word the same lines, and stay in step.

| What | Where |
| --- | --- |
| `Presence`, `parsePresence`, `presenceLine`, `presenceFraction`, `withLive` | `Presence.kt`: pure Kotlin, no Android, no JSON library, no Home Assistant types |
| `BarSlider` (bar, fill = level, white handle, label left, value right, snap) | `BarSlider.kt` |
| `PresenceBar` (the countdown pill) | `PresenceBar.kt` |
| `CdTheme`, `ProvideCdTheme`, `LocalCdTheme` (colours, 18 dp corners, bar height, text styles) | `CdTheme.kt` |

No Material 3 (only Compose `ui`, `foundation`, `runtime`), no `org.json`. It does **not** contain the lux histogram, `presenceFor` (it needs the app's `EntityState`),
or the `rememberPresence` / `rememberLivePresence` effects (they need the host's websocket client and clock).

## The theme: the host supplies the tokens

```kotlin
// Church Drive app (core/.../Theme.kt): Material in
ProvideCdTheme(CdTheme(track = c.surfaceContainerHigh, label = c.onSurfaceVariant, value = c.onSurface, body = t.bodyMedium, pill = t.labelLarge)) { content() }

// Entrance panel: its own palette in (black and brass)
ProvideCdTheme(CdTheme(track = E.key, label = E.soft, value = E.text, body = TextStyle(fontSize = 20.sp), pill = TextStyle(fontSize = 16.sp), barHeight = 72.dp)) { content() }
```

Remember the `CdTheme` (it is provided as a static composition local, so a new instance on every recomposition redraws everything beneath it).

## The presence contract is unchanged

`parsePresence(result: Map<*, *>?, receivedAt: Long)` reads the answer of the `church_drive/presence` websocket command exactly as before; the kit only
takes it as plain Kotlin (objects as `Map`, arrays as `List`, JSON null as `null`) so each host keeps its own JSON code:

* Church Drive app: `JSONObject.toPlainMap()` (`app/.../ui/Presence.kt`).
* Panel: convert its `JsonElement` the same way (see "Panel side" below).

Times are milliseconds from a clock the host picks (the phone uses `SystemClock.elapsedRealtime()`, the panel `System.currentTimeMillis()`); use the same clock for
`receivedAt` and for every `now` given to `Presence.remaining` and `withLive`.

## Versioning and publishing

* Own version in `version.properties` (semver); **not** the house version (`tools/versions.mjs` does not touch it).
* Bump it, merge, then tag `cd-ui-kit-v<version>` on `main`. `.github/workflows/cd-ui-kit-publish.yml` checks that the tag matches, runs the kit's tests and publishes
  `com.churchdrive:cd-ui-kit:<version>` (an AAR) to this repository's GitHub Packages.
* Breaking changes to the API: bump the minor (0.x) or major (1.x+), and update the panel in the same sitting.
* Check locally without publishing: `./gradlew :cd-ui-kit:testDebugUnitTest :cd-ui-kit:publishReleasePublicationToMavenLocal`.

## How the panel consumes it (and why)

**A published artifact on GitHub Packages, not a composite build, not JitPack.**

* *Composite build* (`includeBuild("../church-drive-cards/companion/android")`) would make the panel's CI check out and build a second, **private** repository. It also pulls in that
  repository's whole Gradle build (five other modules, AGP and Kotlin versions of its own).
* *JitPack* only builds public repositories for free; church-drive-cards is private, and its Gradle project is in a subfolder, which JitPack handles badly.
* *GitHub Packages* (chosen) keeps the panel's build a plain dependency. The cost is a read token, because GitHub Packages never serves anonymously:
  * **Panel CI**: in the church-drive-cards package page, Package settings, "Manage Actions access", add `PanelElevateForClive` with **Read**. Its workflows then read the package with their
    own `GITHUB_TOKEN`; nothing is stored. (Pull requests from forks get no token, so they cannot resolve the kit.)
  * **Local builds**: a personal access token with `read:packages` in `~/.gradle/gradle.properties` as `gpr.user` and `gpr.key`.

If the panel ever has to build for people who have no token, the fallback is to make the kit its own public repository (or a public copy of this folder) and publish from there, which changes only the
repository URL below.

### Panel side

`settings.gradle.kts`, inside `dependencyResolutionManagement { repositories { ... } }` (the panel uses `FAIL_ON_PROJECT_REPOS`, so it must be here):

```kotlin
maven {
    url = uri("https://maven.pkg.github.com/J45PER/church-drive-cards")
    credentials {
        username = providers.gradleProperty("gpr.user").orElse(providers.environmentVariable("GITHUB_ACTOR")).orNull
        password = providers.gradleProperty("gpr.key").orElse(providers.environmentVariable("GITHUB_TOKEN")).orNull
    }
    content { includeGroup("com.churchdrive") }
}
```

`dashboard/build.gradle.kts`:

```kotlin
implementation("com.churchdrive:cd-ui-kit:0.1.0")
```

(and `GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}` / `GITHUB_ACTOR: ${{ github.actor }}` in the env of the panel workflow's Gradle step).

### What the panel then deletes

In `dashboard/src/main/java/io/github/simllll/panelelevate/dashboard/entrance/` (on the open entrance-panel branch; nothing of it is on the panel's `main` yet):

* `EntranceLux.kt`: whole file (`Presence`, `parsePresence`, `presenceLine`, `presenceFraction`, `withLive`, `PresencePill`).
* `EntranceCard.kt`: the private `BarSlider` (the "Church Drive BarSlider" function after `StatusTile`) and its now-unused imports.
* `dashboard/src/test/.../entrance/EntranceLuxTest.kt`: whole file (the same cases are in this module's `PresenceTest`).

and changes four things: `LightCard` calls the kit's `BarSlider(..., labelInside = true, active = on)`; `PresencePill(` becomes `PresenceBar(`; `Effects` wraps `Screen` in `ProvideCdTheme(ENTRANCE_CD_THEME)`;
`parsePresence(answer.toPlain() as? Map<*, *>, ...)` with a 10-line `JsonElement?.toPlain()` in `EntranceUi.kt`. Also update the "kept in step by hand" paragraph in the panel's `docs/ENTRANCE.md`.
The panel's other bar, the night-brightness slider in `EntranceSettings.kt`, has a minimum level and is left alone for now.

Checked: the panel's entrance branch with exactly these changes (the kit taken from `mavenLocal` instead of GitHub Packages) compiles and its unit tests pass.

### Known small differences from the panel's old bar

The kit's `BarSlider` also sets the level on a tap (the panel's ignored taps), keeps the level you set on screen for 4 s until the light reports back, and uses a 4 dp handle (the panel's was 5 dp).
