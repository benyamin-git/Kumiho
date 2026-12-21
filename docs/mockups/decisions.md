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

## 2026-12-20 — Android phone redesign round 2 (current shell + ClyTrade reference)

**Approved:** 2026-12-20 (mockups only — no implementation or planning yet)
**Style direction:** Full — Light / Dark / OLED, six accents (blue default), app/system font; glass recipe unchanged from ClyTrade v0.13.7
**Coverage:** Android phone 411×891; 35 screens; Light, Dark, OLED; English + Persian RTL Home; menu/sheet/dialog overlays
**Visual direction:** One direction — keep the current app's 64dp glass top bar, 80dp Home/Locations/More bottom bar, More sheet, current `Type.kt` scale and inline Appearance; apply ClyTrade's calm hierarchy, readable rows, compact toolbars and visible quiet-field backdrop. Rejected the round-1 "Quiet Deck" shell (3 tabs, 48px top bar, shrunken type, dedicated Appearance page).
**Screens:**
- Home & shell (01–09): connected Light/Dark/OLED; off Light/Dark/OLED; More sheet Dark/Light; Persian RTL Home Light.
- Locations & guide (10–15): Locations Light/Dark/OLED (flat server cards, no search, matching Refresh/Ping all, Recommended title only); speed/locked Dark; Blocked-region guide Dark/Light.
- Logs & Diagnostics (16–25): Logs Light/Dark/OLED (full-page scroll, compact toolbar); level dropdown open Dark; problems/Paused Dark; scrolled Dark; Diagnostics all clear Light/Dark/OLED; needs attention Dark.
- Settings & flows (26–35): Settings top Light/Dark/OLED (Account card + inline Appearance); Appearance lower controls Dark; settings section rhythm Light (Connection expanded); Dark (Kumiho app expanded); Split tunneling Dark; Setup sign-in Light; Setup access Dark; Update prompt Dark.
**Shots:** docs/mockups/phone-redesign/shots/ (35 PNGs, 411×891 @2x); source `mockups.html`, `parts/`, `base.css`, `DIRECTION.md`, `shot.mjs`, `qa.mjs`, `assemble.mjs`.
**Key changes in this pass:** removed Home Change-location/options sheet and pinned the single Connect/Disconnect button above the bottom bar; flag shown with location; Locations search removed and Refresh + Ping all matched; Recommended card no longer repeats `Recommended · Recomended City`; Settings Account card kept on top and Appearance kept inline (matches `/design`), while other collapsible groups use field-level headers + separate grouped panels instead of one enclosing card; Logs becomes whole-page scrolling with dropdown/overflow controls and a single-line health summary; Diagnostics keeps the verdict-first layout; field pool/vignette geometry matched to the 891px phone frame so the quiet backdrop is visible.
**Departures:** No new glass or palette exceptions. Deliberate project deviations from the current app: no Change-location action/sheet on Home; no Locations search; appearance stays inline on Settings with non-card section headers; Logs toolbar uses dropdown/overflow controls; demo-only counts/states (5 countries · 6 servers, prepared-pass guide, update v1.8.0, demo apps). Implementation/planning on hold by user choice.

## 2026-12-21 — Settings button style study

**Approved:** 2026-12-21 — Candidate A (Frosted)
**Style direction:** Full — Light / Dark / OLED, default blue accent
**Coverage:** Android phone 411×891; glass on; Light, Dark and OLED
**Visual direction:** One specimen sheet comparing three Settings button candidates on the quiet field; approved A — 8px borderless glass-tint tonal buttons, solid primary, quiet on-surface text, and a soft loss-tint wash for danger.
**Screens:**
- Button specimen sheet: Settings actions (Install update, Open guide, Dismiss, Sign out) plus pressed and disabled states, in three candidate cards.
**Shots:** docs/mockups/button-styles/shots/01-buttons-light.png, 02-buttons-dark.png, 03-buttons-oled.png
**Departures:** Candidate A keeps the 8px radius and uses existing glass/palette tokens with no new colors; B (capsule) and C (opaque rung fills) were rejected explorations and are not adopted.
