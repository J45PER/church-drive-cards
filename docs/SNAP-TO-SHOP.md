# Snap to Shop

Status: **first version built (0.212.0), signed off in chat 2026-12-06.** What is built and what is not is under "Built in 0.212.0" below. The mock-up is the published Artifact "Clive Tasks Snap to Shop" (boards A to I). When the design and the app differ, fix this page.

A camera button in Church Drive To-Do (Clive Tasks). Someone snaps a barcode, a product or a photo of a list or receipt and the right items land on the right list, so something just bought can go on the list for next time.

## Decisions

| Question | Decision |
|---|---|
| Where it lives | A feature of the To-Do app, not a fifth app. It uses the existing shopping lists. |
| Entry point | A round camera button **above the Clive button**, on every tab, for everyone. Same 58 dp circle, outline and shadow as Clive's, with a coral glow behind a white camera icon (`cd:snapshot`). Boards B (top bar), C (inside Clive) and D (tile on every page) were rejected. |
| What it reads | A barcode, a product photo, or a photo of a list or receipt. Any of them is accepted from one snap screen with three modes (Barcode, Product, List); Barcode is the default. |
| Speed | A barcode that is already cached adds with no network. Slow work (a vision model) runs in the background and the item appears on the list as soon as it is named. |
| After a snap | **One item:** added at once, with a toast naming the list, "tap to change" and Undo. **A list or receipt photo:** a sheet of tiles to tick (selected tiles in the strong colour with the dark ink) and an "Add N items" button. |
| Which list | Clive guesses from the item. Groceries are the default. He asks ("Which list for this?") only when unsure. |
| A list that does not exist | Clive asks once ("Make a Gifts list?", Yes or Put it on Shopping). After a Yes the list exists and later items go to it without asking. |
| Photos | Kept for **one week**, then deleted. Only the product, barcode and name are kept for good. |

## Lookup chain

All UK barcodes are EANs (EAN-13, some EAN-8). Looking one up is a database job, not an AI job.

1. **Phone cache** (instant, works offline): barcodes this phone has already scanned.
2. **House cache** (Home Assistant storage, shared by every phone): `ean -> name, brand, size, picture, which list it usually goes on, source`. A barcode is looked up online once for the whole house.
3. **Online barcode sources**, tried in order, stopping at the first answer: Open Food Facts first (free, good UK grocery coverage), then other free sources as fallbacks. A paid source such as GS1 UK can be added later. The sources are a list in settings, so one can be swapped or added without an app change.
4. **Vision model**, only when no source knows the barcode or there is no barcode: it reads the product from the photo (name, brand, size).
5. **Ask the person** for a name if nothing worked; the answer is cached like any other.

A correction (someone renames an item) overwrites the cache entry and sticks. Only the barcode number leaves the house for steps 1 to 3; no picture does.

## Vision and list routing

- Product photos, list photos, receipts and the "which list" guess use a **vision-capable model chosen in settings**, with a small, cheap one as the default. It sits behind one interface (image or text in, items and a suggested list out) so another provider can be added without changing the app or the integration's other code.
- A **local model on the Mac Studio** is expected later. It is not designed for here: the same interface leaves room for it, and nothing else should assume it.
- The model returns, for each item: name, brand and size if visible, a confidence, and a suggested list with a confidence. Below the confidence threshold the app shows "Which list for this?" (board H) instead of choosing.
- Photos of a kitchen or a receipt can show a lot, so a photo is sent only to the chosen vision model, only when it is needed (no barcode, or an unknown one), and is deleted after a week. Barcode scans send no picture anywhere.

## Lists

- Groceries stay on the existing Shopping list. Other lists (Clothes, Gifts, a wish list) are the same kind of shopping list with a name, made the first time Clive proposes one and the person says Yes.
- The house cache remembers which list an item usually goes on, so the second snap of the same thing needs no guess.
- Open question: the colour and icon of a new list. The mock-up uses the Shopping coral and a gift or person icon; the app has no clothes icon yet.

## Pieces to build

- **Integration (Home Assistant):** an EAN cache in `.storage` beside the shopping data; a lookup service that walks the source chain; a vision-model client behind one interface; list routing; one-week photo retention (a daily sweep); websocket commands in the `church_drive/shopping/` family (look up, add from snap, add many, create list, correct an item).
- **To-Do app:** the camera button, the snap screen (ML Kit or CameraX for barcodes, on the phone), the result toast, the tick-list sheet, the which-list and make-a-list sheets, and the phone cache.
- **Manager (website and Clive Admin):** a setting for the barcode sources and the vision model, and a place to see and correct the cached items. Where each lives follows `CLAUDE.md` (the website controls how Clive behaves).
- **Tests:** EAN check digits, the source chain with fakes, cache hits and misses, list routing at both confidences, retention sweep, and undo.

## Decided since (2026-12-06)

- **Default photo model:** Claude Haiku 5.5, through whichever AI Task entity is set (the first one found until one is chosen in settings).
- **Receipts:** items only, no prices.
- **Camera button:** always shown, for everyone.
- **New lists:** their own coral-family colours and icons, signed off 2026-12-07 and built in 0.213.0: Gifts (rose, `cd:gift`), Clothes (blush, `cd:person-outline`), Wish list (peach, `cd:star`), Home and DIY (terracotta, `cd:home-repair`), Garden (apricot, `cd:room-garden`, the Lights page's garden icon), Pets (salmon pink, `cd:paw`). Colour names `list_gifts` to `list_pets`. Any other list keeps the Shopping coral and the cart.

## Built in 0.212.0

- **Integration:** `snap_logic.py` (rules, with tests in `test/snap_logic_test.py`) and `snap.py` (cache, Open Food Facts and its sister databases, the AI Task call, list routing, photos in `media/church_drive_snaps` deleted after a week, nightly at 03:30). Websocket commands `church_drive/snap/barcode`, `photo`, `add`, `fix`, `settings` and `settings/set`.
- **To-Do app:** the camera button above Clive's, the snap screen (CameraX, ML Kit reads barcodes on the phone), the added toast with Undo and "tap to change", the which-list and make-a-list sheets, naming an unknown barcode, and the tick-list for a list or receipt photo.

## Built in 0.214.0

- **Settings page** on the website only (Clive > Snap to Shop; decided 2026-12-07, Clive Admin has none): photo model, barcode sources (on or off, order), how sure Clive must be, and how long photos are kept (1, 3, 7 or 14 days). Changing needs an administrator.

- **Camera (0.214.0, from phone testing 2026-12-06):** Auto mode is the default (a barcode in view is read live; a tap sends a photo that the model sorts into one product or a list, `mode: auto`), with small Barcode, Product and List buttons to choose by hand; a torch button; the camera button uses Clive's own cloud in the shopping coral.

## Multipacks (0.215.0)

Snap sets a pack size when it adds an item and says so on the toast. Order of trust: a pack set by hand for that barcode, then the size on the product ("8 x 330 ml"), then what was learned for that kind of item (its words minus units, so Pepsi Max Cherry shares Pepsi Max), then the photo model's guess when its `pack_confidence` is at least 0.6. Editing an item's pack teaches Snap for its barcode and its kind (1 = never a multipack, e.g. cereal). The learned kinds are also shown to the model as hints. Logic: `snap_logic.py`.

## Not built yet

- **Unknown barcode (0.222.0, Jamie 2026-12-10):** the sheet offers "Take a photo of it" first (camera on Product mode), with "Type the name instead" beneath. The photo is read by the model and the result is cached under the barcode (`church_drive/snap/photo` with `ean`; `entry_from_photo`, source `photo`), so the next scan is instant. An unreadable photo brings the same sheet back.
- **Phone-side barcode cache** for offline scans (the house cache works; a scan with no line to the house fails).
- **List photo:** an item Clive is unsure about, or that needs a new list, goes on the main list instead of asking one by one.
- **Seeing and correcting cached items** in Manager (`snap/fix` exists).
- **Kotlin unit tests** for the answer parser. The Android code was written without a local build; CI is its first compile.

## Scan to update an item (HA 1.11.0, apps 1.12.0; mock-up signed off by Jamie 2026-12-12)

The edit sheet (pencil) of a main-list item has **Scan barcode to update**. It opens the snap camera in barcode-only mode (`SnapScreen(scanOnly = true)`) and asks the house what the barcode is (`church_drive/snap/lookup`, `{code}` returns `status` found, unknown or invalid, with `ean`, `name`, `brand`, `size`, `pack`; nothing is added). Then:

| Item | Sheet | Yes does |
| --- | --- | --- |
| Typed (no `photo`) | Barcode found: the product, what would change (name, pack and size), **Update item** or Keep my name | `church_drive/snap/apply` with `mode: update`: the item takes the product's name, `ean`, pack (with `psize: known`) and the aisle the house remembers for it; its label goes (`shopping_logic.apply_product`). Another item with the same name refuses. |
| From a product photo (has `photo`) | Link photo to barcode, **Link photo** or Not this one | `mode: link`: the item gets the `ean` (name unchanged) and the photo is kept with the barcode's cache entry (`photo`), so the next scan of it can use it and the one-week sweep no longer deletes it (`snap_logic.cache_photo`, `linked_photos`). |

An item added from a product photo now records `photo` (the saved file's name); items added before 1.11.0 have none, so they use the typed sheet. A barcode nobody knows says so and offers Scan again (it does not add one; naming it is the unknown-barcode sheet's job). Items from a list or receipt photo have no single photo to link. Only fields are added to the websocket and the item, so older apps and the house keep working.

## Substitute purchased (HA 1.12.0, apps 1.13.0; mock-up signed off by Jamie 2026-12-12)

Built and held for the 7pm update (Jamie: nothing is pushed out before 7pm, so the next update carries several things). Mock-up, part 3: https://claude.ai/artifact/UZ9UgTX2VPeeqh9WuryVLg. Decisions:

- **When:** only after an item is marked Not available in shopping mode (Jamie, 2026-12-12). There is no new button on any row, on the list page or in the edit sheet.
- **The sheet:** "Bought something else instead?" with **Scan what you bought** and a text box (scan or type), and a quantity box (the same − and + box as the edit sheet) that starts at the original's quantity. **Substitute purchased** confirms; **No, just not available** skips it and nothing changes from today.
- **The original** stays marked not available, kept for next time as now, so it shows in Not available last time and can be added back next trip. The substitute goes in the trolley (bought) with a line "Instead of <original>" and appears in Last shop.
- **Remembered:** Clive keeps the pairing. When the original comes back from Not available last time he offers "Add the substitute instead" as a one-tap suggestion. He only suggests; he never swaps by himself.
- **Built as:** `church_drive/shopping/substitute` (`list`, `original`, `text`, `qty`, optional `ean`) puts the substitute in the trolley (`status bought`, `instead` = the original) and remembers the swap (`shopping_logic.add_substitute`, `remember_swap`; stored with the shopping data as `swaps`, newest wins, 60 kept). `church_drive/shopping` gains `swaps` (`[{original, text, qty, ean?}]`, only for items now in Not available last time) and `church_drive/shopping/use_substitute` (`list`, `original`) puts the remembered substitute on the list and drops the original from Not available last time. A scan reuses `church_drive/snap/lookup`. Only fields and commands are added, so older apps keep working (they just never see the sheet).

## Aisles you choose (1.7.0)

Shopping aisles are the house's own list (`Shopping._aisles`, default the usual eight, always followed by the catch-all `Unsorted`, which replaced `Other`). Changing an item's aisle (`church_drive/shopping/fields` with `cat`) remembers it for the product: by barcode first, then by the name ignoring size and case (`shopping_logic.product_key`), and every later add (a snap, voice, the app) uses it before the keyword guess. Setting it back to what the words guess forgets it. `church_drive/shopping/aisles` sets the list (with `renames` so items follow) and `church_drive/shopping/forget_aisle` drops one remembered product; both are on the Manager website under Clive > Shopping aisles and in the To-Do app's menu. An item gains `psize`: `known` (set by hand, the barcode, a learned kind or a sure guess), `unsure` (Clive saw a multipack but was not sure) or nothing (never asked); the edit sheet shows the pack box only for the last two.
