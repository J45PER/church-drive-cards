# Snap to Shop (design note, not built yet)

Status: **proposed, signed off in chat 2026-12-06, nothing built.** The mock-up is the published Artifact "Clive Tasks Snap to Shop" (boards A to I). When the design and the app differ, fix this page.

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

## Not decided yet

- Which vision model is the default.
- Whether a receipt photo should also record prices.
- Whether the camera button should hide for people who have the shopping list switched off.
- The colour and icon of new lists.
