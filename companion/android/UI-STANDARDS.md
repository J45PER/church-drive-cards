# App look and feel: the rules

The user app should look like one app. These rules are what keeps a fan, an air purifier and a thermostat
from looking like three different people built them. **Read this before changing or adding any card, page or button.**
The mechanical ones are checked by `UiStandardsTest` (it fails the build); the rest are a checklist.

## Screen sizes

The app fits the screen (`AdaptiveLayout.kt`): a rail down the side from 600dp wide, the slim title bar under 480dp tall, and a page's
sections and cards in as many columns as fit (each 320 to 520dp wide, so a card keeps its grid proportions). Don't write a width for a
card or a page: a card fills the column it is given (`GridCard` already stops at 520dp). A page's header goes in a `Modifier.fullSpan()` box
so it takes the whole width above the columns. Look at a change on a phone upright, on its side and on a tablet before calling it done.

## Navigation, in every app

- **The bar is acrylic** (`AcrylicNavigationBar`, `core/.../ui/NavKit.kt`): a page's body is marked with `acrylicBehind` and fills the whole Scaffold body, bar included, with its bottom padding (`padding.calculateBottomPadding()`) inside the scrolling column, so the page scrolls and blurs behind the bar. Never a plain `NavigationBar` on a page that has a Scaffold.
- **A bar or rail button shows its page from the top** (`rememberToTop`): call it from every button's click, also for the page already open, and from anything else that takes you to a page (a card on Home).
- **Back from a page of the side panel goes to the app**, not to the panel's list: system back and the arrow both close the panel. (A section of the phone app's Manager goes to the Manager list with the arrow, and back closes the panel.)

## Before every change or addition

1. **Look at the dashboard first.** Open the matching card's source in `src/*.js` (or the Lovelace config) and copy
   what it shows: the layout, the labels, the icons, which rows there are. The app mirrors the dashboard; any
   difference is deliberate and said so in the commit.
2. **Use the kit, don't draw your own.** Everything shared is in `ui/UiKit.kt` (now in `core`, same package) and `ui/ModeIcons.kt`:
   - Choices (fan speeds, purifier modes, thermostat shortcuts, charger modes, blind, camera buttons): `TileRow` with
     `TileItem`s. Icon-only controls (vacuum): `IconRow`. A list of plain text options (suction level): `OptionRow`.
   - A card's frame: `EntityCard`. A titled group: `SectionPanel`. Icons: `HaIcon`. Colours: `Tone` and `toneColors`.
   - Never a raw `Button`, `OutlinedButton`, `TextButton`, `FilledTonalButton` or `FilledIconButton` in a card.
3. **Sizes come from `Ui`.** Choice tiles are `Ui.TileHeight` (48 dp); an icon above a name (alarm modes, scenes, a
   light's pill) is `Ui.TallTileHeight` (64 dp). Icon `Ui.TileIcon`, text `Ui.TileText` or `Ui.TileTextStacked`,
   gap `Ui.TileGap`. Never type a tile height or icon size in a card.
4. **Labels use `CentredText`, never a bare `Text`, on tiles and buttons.** A bare `Text` leaves space under the
   letters, so the icon and label look pushed to the top of the tile.
5. **Rows fill their width.** Tiles go in rows of up to `Ui.TilesPerRow` (4) and share the width evenly
   (`tileRowSizes`: five tiles are 3 + 2, seven are 4 + 3). A short last row's tiles are wider; there is never blank
   space at the end of a row, and the row never scrolls sideways. Tiles that belong together (like the fan's Off and
   speeds, then its modes) go in separate `TileRow`s, as on the dashboard.
6. **Brand logos are `si:` icons** (Simple Icons: Spotify, Netflix, YouTube...), drawn single-colour through `HaIcon("si:spotify", ...)`
   (or `ServiceLogo(name, ...)` from a service's name); only icons Simple Icons doesn't have (some are removed for trademark reasons) are
   the owner's own to add.
6. **Icons mirror Home Assistant.** An icon for a mode goes through `IconMap.of(group, key, default)` so the Icon
   Styles card (Manager) changes it everywhere. New modes are added to `icons.py` in the integration as well as
   here, with the same group and key. Every `"mdi:..."` in the code must be a real Material Design icon (checked).
7. **Colours mean something**, as on the dashboard (green fine, amber and orange warning, red wrong). Use `Tone`;
   take a card's colour from the dashboard's own template where there is one. No stray hex colours in cards.
8. **Check both themes and a narrow phone** (light and dark, 360 dp wide): nothing clipped, nothing leaving a gap.
9. **Put logic in pure functions with a test** (`PagesLogicTest`, `CameraEventsDataTest`...), and keep the UI thin.
10. **Run the checks**: CI runs `testDebugUnitTest`, including `UiStandardsTest`. If a check fails, change the
    code, not the check. Change a check only on purpose, and say why in the commit message.

## Shared across the apps (phone, To-Do, Satellites)

- **Slide-up sheets are `BarSheet`** (`core/.../ui/BarSheet.kt`), never a bare `ModalBottomSheet`: it starts above the app's bottom bar (the phone app sets `SheetInset`), not from the bottom of the screen.

- **Clive's button is one component**: `AssistantRound` and `AssistOrb` in `core/.../ui/AssistantOrb.kt` (the coloured cloud on a circle the
  colour of the bottom bar, white mark over it, 58 dp, with the outline and shadow). Every app uses it; never draw another Clive button, glyph
  circle or orb. The phone app picks the palette (`assistPalette()`); apps with no such setting pass `AssistClassicPalette`.
- **Anything a second app needs goes in `core`**, not copied. The small apps (To-Do, Satellites) share `ToneKit.kt` (`ToneCard`, `ToneSectionHeader`,
  `TonePill`, `ToneTile`, `PersonButton`) and `SignInForm.kt`; use those, don't make private copies. (The phone app keeps its richer
  `EntityCard` and tile rows in `ui/Cards.kt` and `ui/UiKit.kt`.)

## Forms and pickers (decided 2026-11-27)

The reference is the To-Do edit-task page (`todo/.../TodoEditUi.kt`) and the "Common elements" board. Every form in every app is built from these, nothing else:

- **Page**: `FullPage`; a form is never a bare column of controls.
- **Text box**: `WashField` (10% wash, 18 dp corners, name above the text, no outline). Never `OutlinedTextField` (only the duration picker's two number boxes are left, and they are already on the wash).
- **A day**: `OptionRow(DUE_CHOICES)` plus a "Pick a date" `TileItem("mdi:calendar-edit")` opening `DatePickDialog`. Never a typed date.
- **A time**: `TimeTile`, which opens `TimePickDialog` (the clock). Never a typed time.
- **Pickers** (date, time, single choice, length) all use `AppDialog`: grey acrylic card, tone accent, text Cancel / OK from `DialogButtons`. Questions and notices are `AppAlert` (same card, same buttons). Never a Material `DatePickerDialog` or `AlertDialog`.
- **People**: a `TileRow` of `mdi:account-outline` tiles. **Choices** that scroll: `OptionRow`. **Buttons at the foot**: a `TileRow` of Cancel and Save (Save selected), and a red Delete tile that asks twice.

## Switches, sliders and menus (decided 2026-11-28)

The reference is the "Switches, sliders and menus" board.

- **Switch**: `AppSwitch` (core `SwitchKit.kt`), for a setting that stays as set. Off is a faint track and a light thumb, on is the strong colour with the dark ink as the thumb. Never Material's `Switch`. A choice you apply (a mode, a scene) is a tile, not a switch.
- **Slider**: `BarSlider` (the shared kit, `cd-ui-kit/.../BarSlider.kt`: also used by the Entrance wall panel, so change it there and read `cd-ui-kit/README.md`), the 60 dp bar with the fill as the level and no handle (the end of the fill is lighter while you drag) and a white handle; the label on the left and the value on the right (`header = false` and a shorter `height` where the row already says it). Never Material's `Slider`, and never a thin track.
- **Menu**: `AppMenu` with `AppMenuItem` rows (core `MenuKit.kt`), for more actions than there is room for. Choosing a value is a picker dialog (`PickDialog`) or a row of tiles, never a menu, with one exception: a list that grows (the shopping aisle) is `AppDropdown` (core `MenuKit.kt`, decided 2026-12-11): a 52 dp box with the value and a chevron, its list opening over the box, scrolling when long, with an "Other…" row pinned under it that asks for a new value.
- **Text box, new ones**: `TitledField` (core `TaskFormKit.kt`, decided 2026-12-11): the title above the box, outside it, and only a short placeholder inside ("Enter shopping notes", "Enter pack size. Leave blank for singles."), no examples and no description under it. The older `WashField` boxes keep their name inside until they are audited; the same goes for their wording.

## Headers, cards and rows (decided 2026-11-28)

The Reference app's "Pages" board shows them from the real components.

- **Section header**: `ToneSectionHeader` / `SectionHeaderRow` (core `ToneKit.kt`): the icon in a 36 dp circle tinted 18%, the title (`titleLarge`), and the summary as a pill (`AccentPill`). Never plain coloured words, and no private copy in an app.
- **Card**: `ToneCard` / `EntityCard`: 28 dp corners, 20 dp inside, 16 dp between things; never a card inside a card.
- **Row on a sidebar card**: `PanelRow` (core `SidebarPanel.kt`) sits straight on its card, which is already the 70% acrylic: no wash or box of its own on top (that read as a solid layer). Never Material's `ListItem` outside it (checked).
- **A page opened from another**: `FullPage` (the acrylic bar, back arrow and a `titleLarge` title). **Nothing to show**: a quiet line in the card; a missing figure reads "Data not available".

## Pop-ups are acrylic (decided 2026-11-28)

Every dialog, picker and pop-up menu is acrylic like the bars and sheets: the window blurs the page behind it (`AcrylicWindow`, Android 12 and later) and the card is a 74% tint of the grey (`acrylicTint`; a little more solid before Android 12). `AppDialog`, `AppAlert`, the pickers and `AppMenu` all do this already; a new kind of pop-up must too.

## Wording (decided 2026-12-11)

- **Title only** where the title says it: no description line under a row, switch or card. If the title needs a description, reword the title.
- Placeholders sit **inside** the box, short, with no examples. The title goes above the box. No hint text below it.
- Dialogs are the question alone, or one short line. Errors say what happened and what to do, short: "Couldn't save. Try again. (code)", "Couldn't add. Check the connection."
- Never "Church Drive" or "To-Do" in anything a person reads: it is **Clive** and **Tasks** (code identifiers are unchanged).

## What `UiStandardsTest` checks

- `tileRowSizes` never leaves a gap and never makes the last row the longest.
- No file but `UiKit.kt` types a 48, 56 or 64 dp height.
- Tile labels use `CentredText` (tile rows, alarm modes, scene tiles).
- The only raw Material buttons are the few allowed (login, the add-task button, the step buttons); a new one fails.
- No Material `Switch`, `Slider`, `DropdownMenu` or `ListItem` outside their kit files.
- No `OutlinedTextField` (but the duration picker's two), no Material `AlertDialog` (use `AppAlert`) and no Material `DatePickerDialog`.
- Every `"mdi:..."` named in the code is a real icon, and every built-in icon is in the full set.

## Where things are

| Thing | File |
|---|---|
| Sizes, `CentredText`, row sharing | `ui/UiKit.kt` |
| Tiles, icon rows, `IconMap`, mode icons | `ui/ModeIcons.kt` |
| Full Material Design icon set (7,447 icons) | `assets/mdi-icons.json`, loaded by `MdiAll` |
| Card frames, alarm, thermostat, charger | `ui/Cards.kt` |
| Climate, fan, purifier, CO, blind | `ui/ClimateCards.kt` |
| To-do cards | `ui/TodoCards.kt` |
| Page layout from the dashboard | `ui/PageBody.kt`, `ui/DashboardPanels.kt` |
