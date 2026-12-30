# Church Drive Android app: working rules

Before you change or add anything under `app/src/main/java/com/churchdrive/app/ui/`, read `UI-STANDARDS.md` in this
folder and follow its checklist: look at the dashboard card first, use the kit (`TileRow`, `IconRow`, `OptionRow`,
`EntityCard`, `CentredText`, the sizes in `Ui`), never a raw Material button, route mode icons through `IconMap`, and
keep a row's tiles filling its width. `UiStandardsTest` enforces the mechanical rules; if it fails, fix the change,
don't weaken the test.

The project has these modules: `link` (the Home Assistant connection, sign-in storage, icon pack, registry, sessions: no screens) and `core` (screens, design, to-do/Clive data; depends on `link`; package names in both are still `com.churchdrive.app.*`), `app` (the phone app), `wear` (the Wear OS app: same application id as `app`, so it is the same Play listing) and `todo` (the to-do-only phone app). Code the watch or to-do app needs goes in `core`.

Check changes here before pushing (the Android SDK is in the sandbox): `cd companion/android; export ANDROID_HOME=/opt/android-sdk; unset ANDROID_SDK_ROOT; ./gradlew -q --offline :app:testDebugUnitTest --tests '*UiStandardsTest*' :admin:compileDebugKotlin :todo:compileDebugKotlin :satellites:compileDebugKotlin :wear:compileDebugKotlin` (add the test classes for what you changed; if Gradle says the daemon terminated, run `./gradlew --stop` and again). CI also builds every pull request; only report an APK once CI is green. Keep commits to `companion/` only; never run
`git checkout origin/main -- .` on this branch.

Never name code identifiers after the assistant (no `Jarvis*` or `Clive*`): it has been renamed once already. Use `Assistant*` and take the displayed name from the house (`AssistModel.name`). Nothing keeps the old name.

When Clive (the assistant) gains a feature, changes how something works or has a fix, add an entry at the top of `ASSIST_FEATURES`
(the Clive log, `core/src/main/java/com/churchdrive/app/ui/AssistData.kt`: it lives in the shared `core` module because the watch app uses it too) with a new, never-reused `id`. Each person is told about each entry once; the full
introduction is only for the first time ever, so never rely on the app's version to bring it back.

Releases: each app has its own version, bumped only when that app changed (`node tools/versions.mjs set clive|tasks|satellites|admin <x.y.z>`, then `node tools/versions.mjs --base origin/main` after committing to see what must bump; never edit versions by hand; see `docs/VERSIONING.md`). Each app has its own changelog (`CHANGELOG.md`, `todo/`, `satellites/`, `admin/`) and its own GitHub release (`clive-v`, `tasks-v`, `satellites-v`, `admin-v<version>`); the Home Assistant integration is `v<version>`.

For the Manager website (`web/manager/`) and any new screen, also read `docs/STYLE.md`: the apps are the reference, the website copies them.
