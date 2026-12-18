# Backgrounds

Each person can give every Clive page a slow wash of colour and one of eleven page designs. It is set once in the Clive app and applies everywhere that person signs in.

- **Stored in the house, per person** (`background_service.py`, store `church_drive.background`). Websocket commands `church_drive/background/get` and `church_drive/background/set` (fields `design`, `source`, `sample`, `colour`, `strength`; only ever gain fields). A login not linked to a person gets the defaults and cannot save.
- **Designs** are in `design/clive/backgrounds.json`, made by `node tools/gen-backgrounds.mjs` (`--check` in CI terms: run it and the export). Eleven designs (Drift, Tide, Dune, Cove, Groove, Ripple, Facet, Ribbon, Melt, Prism, Quilt) plus Off. Each has a `phone` drawing (200x412) and a `wide` one (640x360) as `[pathData, opacity]` shapes. They are not repeated: one picture covers the page, drawn in opacity steps in the page ink over the background colour.
- **Served** with the other design files (`church_drive/design`, `/church_drive/clive/backgrounds.json`), so a design change needs no app release.
- **Colour** source: none, the page's own colours, the person's colour from the Manager site (`person_<slug>` in `design/clive/cards.json`) or one of ten sample colours. Colour strength 10 to 40 % (default 25), design strength 4 to 40 % (default 16). The wash drifts slowly.
- **Where it shows:** the Home Assistant dashboard (`src/clive-background.js`, wide drawings, fixed behind the cards), the Clive apps (Background page in the sidebar, `Backgrounds.kt` in core), the Manager website (`web/manager/background.js`, the published copy of `backgrounds.json`, falling back to the house's). Default is Off, so nothing changes until someone chooses.
