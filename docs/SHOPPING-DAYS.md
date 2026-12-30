# Shopping days: reminders, shop alert and Shopping mode

Decided with Jamie on 2026-12-07. **Status 2026-12-30: the Thursday and Friday reminders are built (`shopping.py`) and so is Shopping mode in the Tasks app (`ShoppingMode.kt`); this page is the decision record, so check the code for exactly what is built.** (Written as design only on 2026-12-07.) Preview (tappable, phone-sized): https://claude.ai/artifact/3yhXZxfy4LQq99QCr3EgnB (Artifact "Clive Tasks: shopping days preview"; tweak panel at `#tweak`). Port to the apps only once Jamie signs the preview off.

## Reminders (everyone, no "who is shopping" button)
- **Thursday 6pm:** push to everyone, "Shopping this weekend: anything to add to the shopping list?". Tap opens the Shopping list. (Shopping is normally Saturday or Sunday, usually Diane, or Diane and Hayley.)
- **Friday 6pm:** one merged notification, "Last call for the shopping list" with a "Make the weekly trip" button. It replaces the existing "Weekly grocery shop?" offer (`shopping_offer`, v0.197.0) that would otherwise go out at the same time. Proposed, not yet confirmed: skip it if the list was added to since Thursday (tweak in the preview).

## Arriving at a shop
- Reuse the existing arrival alert (within about 150 m of a place on the list, or a zone named like a shop; once every 3 hours per place). **No new shops list.** Every phone that arrives gets it. Its tap opens Shopping mode.

## Shopping mode (To-Do app)
- Entry: a row **2 pills high (52 px)** inside the summary card at the top of every page (Home and Shopping tab), in the shopping coral. Nothing else changes on the Shopping tab for now.
- Full-screen list grouped by aisle in walking order; progress bar; a tick puts an item **In trolley** (the word is "In trolley", not "Bought"); each row has a **Not available** button. In-trolley items drop to an In trolley section, where each has a **Remove** button (empty shopping trolley icon; or tap its tick) that puts it back on the list; not-available items go to "Not available, kept for next time" with a **Found it** button (shopping trolley icon) that puts the item in the trolley.
- **Quantities:** a row that needs more than one has a − / + stepper **in place of the tick** ("0/3"); each + puts one in the trolley and the row finishes at 3/3. On a partly done row (1 or 2 of 3) the Not available button becomes a **Confirm** button: it puts what was got in the trolley and carries the rest (1) over for next time (Finish does the same). Taking the in-trolley part back out (untick) puts the whole amount (3) back in the main list and removes the carried 1, so nothing is left saying "need 2". Found it on the carried 1 merges it back into the trolley item.
- **Carry over never snowballs:** next time, the list shows the larger of the carried shortfall and what is newly added, never the sum (carried 1 plus a new 3 shows 3, not 4).
- **Finish asks about what is left:** anything still in the main list that was neither put in the trolley nor marked not available was probably there but not wanted, so Clive asks for each item: **Keep for next week** or **Not needed** (Done only once each has an answer). Then a summary.

## To build
Integration (carry-over merge, Thursday and Friday notifications, arrival alert target), To-Do app (Shopping mode screen, summary-card row, notification taps), changelogs, tests. Check first whether the shopping data already lets an item go from not available back to open, and how "Not available last time" carries a quantity.
