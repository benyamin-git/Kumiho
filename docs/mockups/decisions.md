# Kumiho mockups — decisions

**Approved:** 2026-12-12
**Style direction:** Full
**Coverage:** Light, Dark, OLED; Android phone 411×891; connected and off
**Visual direction:** One direction — glass on the phone Home summary panels over a quiet field
**Screens:**
- Phone Home, connected: quiet-field backdrop; glass live-rates panel; glass connection-facts panel; opaque accent deck, actions and bottom navigation.
- Phone Home, off: today's idle screen unchanged (no rates or facts until connected); quiet field behind the solid deck.
**Shots:** docs/mockups/glass-home/shots/01-home-connected-light.png, 02-home-connected-dark.png, 03-home-connected-oled.png, 04-home-off-light.png, 05-home-off-dark.png, 06-home-off-oled.png
**Departures:** Ban 2 (glass surfaces) approved for the phone Home; quiet-field backdrop (soft pool + vignette, no art); glass is phone-only for now, GUI/TV/TUI untouched.

## 2026-12-13 — app-wide phone glass and appearance rebuild

**Approved:** 2026-12-13
**Direction:** Full; pure-grey house neutrals (supersedes the purplish neutrals in `glass-home`)
**Scope:** Android phone only. TV, TUI and Windows GUI keep their surfaces; the GUI inherits the shared palette retint.
**Glass:** one quiet field and one 9 dp Haze material for the whole phone app. Chrome and page cards blur; a sheet samples the whole screen as a second Haze source across its own dialog window at the same 9 dp tier and keeps the thin fill (the opaque sheet rung without backdrop blur), while dialogs stay on the solid rung; grouped settings panels, server rows and doctor checks are tint-only sub panels; chips are the control tint. The Home accent deck, switches, logs rows and theme previews stay solid. The Settings **Appearance** block owns the **Glass effects** switch, default on.
**Appearance:** ClyTrade anatomy — info line, `THEMES` eyebrow, one live theme card per theme, a three-per-row accent grid with real triads, font specimen cards, glass toggle. No apply button.
**Departures:** Ban 2 (glass) is now app-wide on the phone. The earlier `glass-home` mockups are superseded by the pure-grey palette and must not be reused as-is.
