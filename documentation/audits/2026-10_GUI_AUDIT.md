# GUI audit — 2026-10-07

> **Status:** Snapshot · last changed 2026-10-22. Records what was true when it was written; check the code before acting on it.

Eleven player-facing UIs audited in a running client at 1920×1080, GUI scale 3 and 4 (4 is what
vanilla's "Auto" picks at 1080p, so the tightest a player normally sees), against
`GUI_DESIGN_SYSTEM.md`. Shots: `run/screenshots/ui_before`, `ui_after`, `ui_after2`
(harness: `client/debug/UiScreenCapture`, `WB_UI_CAPTURE=<dir>`).

`GUI_AUDIT.md` is the Phase-0 inventory (2026-08) and is kept as history; this document is the current
state. How to build a screen is `GUI_COMPONENTS.md`.

## Shared fixes (every screen)

| Problem | Fix |
|---|---|
| No shared components above panels/buttons: every screen hand-drew its stat rows, bars, tags, empty states and tooltips | `client/gui/ui/`: `UiSurface`, `UiText`, `Ui` (title, section header, stat row, bar, labelled bar, XP bar, chip, callout, empty/loading/error state, tab, preview card, entity preview, night card, scrim), `UiTooltips`, `UiIcons`, `ConfirmDialog`; widgets `ThemedToggle`, `ThemedCheckbox`, `ThemedDropdown` |
| Colours chosen per screen; light ink on light paper recurred | components take a surface, not colours; `UiSurfaceTest` holds every surface's inks to AA — and caught the field notebook's label ink at 4.1 : 1 on the first run (now lifted) |
| `GuiText.drawFitted` shrank glyphs to 65% to fit | now ellipsises (17 call sites). Text is never scaled on player screens |
| Tooltips were vanilla's purple-black card on parchment screens | `UiTooltipStyleHook`: every non-item tooltip on a mod screen uses the `night` style (`gui/sprites/tooltip/night_*`, from `gui_parchment.py`) |
| A data-named icon with no texture drew the magenta checkerboard | `UiIcons.icon16` draws a gilt monogram instead |
| `ThemedButton` icon-only buttons offset their icon by the label gap | gap only applies when there is a label |

## Screens

Legend: ✅ fixed and seen in the client · ➖ checked, no change needed · ⏳ open

### Character Sheet — `client/gui/character`
Identity: parchment dossier, three columns. Keeps it.
- ✅ "Heritage" printed twice (a block heading over a row with the same label).
- ✅ Identity labels were English typed into the code — now `character_sheet.identity.*` keys.
- ✅ "Special characteristics" ran into the next column — fitted with an ellipsis.
- ✅ Animagus row printed the id of the current form ("Human default") — now the Animagus animal, or "—".
- ✅ Patronus is named by its entity name when the game has one.
- ✅ Tabs were equal-width; "Attributes" was squeezed against its frame — tabs are sized to their labels (hit-testing uses the same edges).
- ⏳ Attributes tab: a stat's derived line ("Spell Damage") sits directly above the next stat's name ("Precision") with no gap, so pairs read wrong. Needs a group gap in `AttributesTab`.
- ⏳ Narrow wax scrollbar (4px) differs from the 8px themed one; consistent with the spell menu, so documented as the compact variant rather than changed.

### Skill Web — `client/skill/gui`
Identity: star chart (`STAR_CHART` skin). Keeps it.
- ✅ Zoom/recenter controls sat inside the chart, covering stars — moved to the header row.
- ✅ At GUI scale 4 the panel lays out at ~0.75 and those controls shrank to 13px around a 12px icon (pre-existing) — floored at icon + 4.
- ➖ Footer, vocation button, node tooltips (now on the night card via the hook).
- ⏳ The constellation name at the chart's top edge ("Monoceros") is clipped by the well when the region sits at the top.

### Spell Menu — `client/spell/gui`
Identity: parchment index + rune-socket plate. Keeps it.
- ✅ Long spell names printed through the "Coming soon" tag ("Alarte Ascen" + "Coming soon") — names fitted to what the status leaves; the tag is a short chip ("Soon").
- ✅ Category headings were enum constants ("COMBAT", "DARK ARTS") — translated names with a hairline.
- ✅ The top socket's label sat on the screen title; socket names were cut without an ellipsis ("Aguame") — plate moved down, top/bottom labels get the plate's width ("Avada Kedavra", "Expelliarmus"), side labels ellipsise, full name and category in a socket tooltip.
- ✅ The detail card was an empty box until a spell was picked — empty state "No spell chosen" with what it will show.

### Ability Wheel — `client/ability/wheel`
Identity: radial wheel over the world. Now on the night surface.
- ✅ **Every ability icon was the missing-texture checkerboard** (all 15 definitions name `textures/ability/placeholder.png`, which does not exist) — gilt monogram sockets via `UiIcons`.
- ✅ A flat grey square behind the wheel — night-card sockets around a night-card hub; hover lifts the socket; selected gets a gilt-light ring; toggled keeps its green ring; quick-slot badges sit on a well.
- ✅ The hub shows the hovered ability's name and description (not just the name); the prompt wraps instead of being cut.
- ⏳ Real ability icons (art): 15 abilities still draw monograms. Data-driven, so painting `textures/ability/<id>.png` and pointing the JSON at it is all that is needed.

### Bestiary — `client/bestiary/gui`
Identity: field notebook (`FIELD_NOTEBOOK` skin), handwritten journal pages. Keeps it.
- ✅ Front page was a column of sentences ("Encountered: 0 / Observed: 0 / …") — section header, tier stat rows, a "Pages begun n / 107" bar, studies completed, the how-to as a caption.
- ➖ Index list, pips, search field, entry pages.
- ⏳ Search field has no placeholder text.

### O.W.L. — `client/owl/screen`
Identity: exam parchment. Keeps it.
- ✅ Results: one sentence per subject ran off the sheet ("Defence Against the Dark Arts — E (Exceeds Expectations)") — a table: subject, grade word, grade letter on a chip (green pass / red fail / muted not examined).
- ✅ Results: "Done" hung 14px off the sheet — both buttons inside, on one row.
- ✅ Profession: "Choose" buttons covered the wage ("1G 2…"), scroll arrows sat on a button — two-line rows, Choose in its own column, "Not qualified" chip for the rest, wheel scrolling with the themed scrollbar.
- ✅ Profession: confirmation was vanilla's grey `ConfirmScreen` — `ConfirmDialog` on the same parchment.
- ➖ Exam intro.

### Ministry — `client/ministry/gui`
Identity: Ministry memo (`MINISTRY_MEMO` skin) with a turning seal. Keeps it.
- ✅ Blank licence: the message was centred across the card and ran through the seal — an empty state beside the seal, with what fills a licence.

### Brewing — no screen (in-world cauldron + action bar + JEI)
- ✅ The start message printed raw ticks ("Started brewing: X (600t)") — "The brew begins: X. Ready in about 30 seconds."
- ⏳ 25 cauldron lang strings carry inline `§` colour codes; the rule now says colour belongs to the code. Converting them means moving each colour to its call site.
- ➖ JEI category.

### Wandmaking — `client/wand/gui/WandmakersBenchScreen` (container)
Identity: workbench skin on vanilla slot layout (container art stays vanilla-positioned by design).
- ➖ Flexibility cycler, slots, hint line.
- ⏳ The workshop-tier bar under the hotbar has no label (its tooltip explains it). Its track is painted into the container art (`gui_chrome.py`), so a caption needs an art change.

### Ollivander — `client/wand/gui/OllivanderTrialScreen`
Identity: workbench skin, trial cards. Keeps it.
- ➖ Cards, resonance bars, "Take this wand". Tooltips now on the night card via the hook.

### Admin UI — `client/admin`
Identity: Ministry purple frame around parchment content, its own widget set (`AdminTheme`, `Admin*`).
- ➖ Already derives every colour from `WizardsPalette` (`AdminTheme`); its dark frame is the same family as `UiSurface.NIGHT`, its paper is `PAGE`. Kept as its own set: it is an operator tool with denser controls (26px rows, inline value editors) and changing it would touch 40+ panels for no player benefit.
- Shared now: tooltips on the night card (hook), `ConfirmDialog` / `ThemedToggle` / `ThemedCheckbox` follow the same state model as `AdminConfirmDialog` / `AdminToggle` / `AdminCheckbox`.

## Developer tools (vanilla controls allowed)
`BeamDebugScreen`, `BeamStyleScreen`, `MorphDebugScreen`, `WandLookPreviewScreen` — vanilla buttons and
English literals are acceptable on tools no player reaches; listed so a future audit does not flag them.

## Open items, by size

1. Ability icon art (15 icons) — art only.
2. `AttributesTab` group spacing.
3. Bestiary search placeholder; skill-web constellation label clipping.
4. Bench tier-bar caption (art change in `gui_chrome.py`).
5. Cauldron lang `§` codes → colour at call sites.


## Finishing pass — 2026-10-15

The first pass reached eleven screens. This one measured all 41 `Screen` classes plus the HUD overlays
(per file: English literals, hex colours, `fill` calls, kit and `GuiScaleHelper` use, vanilla vs themed
buttons, tooltips), checked every `translatable("…")` key the client names against the merged `en_us`,
scanned `textures/gui/**` for files nothing loads, and listed unread constants in the shared GUI classes.

### Fixed

| Screen / area | Was | Now |
|---|---|---|
| Spell wheel | Flat translucent square, flat slots, armed ring a stray `0xFFFFD24A`, ring up to 132px from centre whatever the screen (clipped at GUI 3 on 768p), hub text unbounded over the sockets | Night sockets with hover lift + wash (the ability wheel's language), armed = `GILT_LIGHT` outline, hub card sized to the ring's inside with ellipsised name, radius fitted by `SpellWheelModel.radius` (unit-tested at GUI 1–4, 1080p/768p/720p/480p/ultrawide) |
| Apparition selector | Flat fills, no title rule, no scroll — 16 places × 22px = 352px against 270px at GUI 4 on 1080p, so the last rows were off-screen; mouse only; "m" hardcoded | Night panel, `Ui.title`, `ScrollList` with a night scrollbar, ↑/↓/W/S + Enter/Space, hover only takes the selection when the mouse moves, truncated names get a tooltip, blocked rows in the surface's bad ink, distance via lang |
| Imperio picker | Vanilla buttons labelled with enum constants (`FOLLOW_CASTER`), no panel | Parchment modal, `ThemedButton`s, command names and what each does (tooltip) from lang |
| Diary (write, possession), Two-way mirror (call, view) | English in code; `§4§o` / `§8` / `§5` codes | Lang keys; colour and italics from styles |
| Config board, chapter page, Blood Quill gate | Every string English in code; chapter page did not scroll (Heritage: 20+ rows × 26px, rows after the 12th unreachable at GUI 3 on 1080p); no tooltips although all 91 config values carry a comment; cards had no keyboard focus state; four cards overflowed a 320px-wide screen | Lang keys; NeoForge `wizards_and_beasts.configuration.<key>[.tooltip]` convention with humanised key / spec comment fallback; scrolling page (whole rows, wheel, parchment scrollbar, clipped not hidden so Tab reaches every setting and the page follows focus); tooltips on control and label; focus = hover on cards and the « Return link; cards wrap to the width |
| Skill web node card | `"Level: "`, `"Cost: … SP"`, `"No description."` in code | `screen.wizards_and_beasts.skill_tree.card.*` |
| Obscurial HUD | Every label English in code, tiers drawn as model strings | `hud.wizards_and_beasts.obscurial.*` through `ObscurialHudTheme.text/tier`; quickbar fill is the theme's `PANEL_BG_SOFT` |
| `ScrollList` | Night lists had no scrollbar | `renderScrollbar(g, UiSurface)` — skin, parchment, or a night well with a gilt thumb |
| Capture harness | 1920×1080 at GUI 3/4 only | `WB_UI_CAPTURE_SCALES`, `WB_UI_CAPTURE_WINDOW`; steps for every screen above |

### Tokens and assets

- Removed: `Ui.HEALTH_RED`, `Ui.MAGIC_BLUE` (no readers; `GUI_COMPONENTS.md` updated),
  `WizardsAndBeastsUiTokens.SkillTree.CONTROL_MARGIN` (the controls left the chart on 2026-10-07).
- Kept on purpose: `WizardsPalette.PLATE_2/EDGE_HI/THUMB` (parsed by `gui_mockups.py`),
  `WizardsMetrics.SPACE_XXXL/PANEL_CONTAINER_W` (documented scale entries).
- Deleted art: `gui/bestiary/{screen,left_panel,right_panel,row,header,entry_placeholder}.png` and their
  `gui_chrome.py` entries plus its now-unused `sheet`/`well` helpers. The field-notebook skin replaced them;
  nothing loaded them (AUDIT_PUNCHLIST "seven orphaned Bestiary chrome PNGs" — `scroll_track/thumb` were
  already gone). Only generated art was removed. `art_sync_check --only gui_chrome,gui_parchment,config_textures`: in sync.
- Not orphans although no literal path names them: `sprites/<skin>/button_{hover,off}` (built from
  `ControlState`), `sprites/tooltip/night_*` (vanilla appends `_background`/`_frame`), `skill_tree/chart/region_*`
  and `star_*` (built from tree ids and sizes), the creative-tab backgrounds (`backgroundTexture`).

### Checked, no change

Lang: every literal key the client names resolves (the misses the scan lists are prefixes completed at runtime,
or vanilla's `gui.cancel`/`gui.done`). Remaining hex literals are semantic (coins, blood splatter, mirror glass,
wand-bench tier ramp, toggled/pinned ability rings) or alpha-composed from palette tokens. Gringotts, Floo
network/registration, Marauder's Map, Pensieve, Handbook, Heritage and Vocation selection, Location, Pocket
configurator, Hermione's bag, Niffler pouch and the skill-access notice already use the kit and a scaler (or
clamp to the screen) and draw no English from code. Developer tools (`BeamDebug`, `BeamStyle`, `MorphDebug`,
`WandLookPreview`, the admin `EntityViewer`) keep their own look and English, as before.

### Scaling

Validated arithmetically (the spell-wheel radius in `SpellWheelModelTest` across GUI 1–4 on 1920×1080,
1366×768, 1280×720, 854×480, 2560×1080) and by construction for the list screens (rows = what fits).
**Not yet seen in a running client** — this pass ended before the capture run. To shoot it:

```
WB_UI_CAPTURE=gui_finish WB_UI_CAPTURE_WORLD=wb_gui_finish_capture WB_UI_CAPTURE_SCALES=1,2,3,4 \
WB_UI_CAPTURE_ONLY=spell_wheel,apparition,imperio,mirror_call,mirror_view,diary_write,diary_possession,config,config_heritage,config_gate \
./gradlew runClient
```

then again with `WB_UI_CAPTURE_WINDOW=2560x1080` and `=1280x720`. `run/saves/wb_gui_finish_capture` is a
fresh copy of `wb_admin_capture_visual`.

### Still open

1. In-client screenshots of this pass (above).
2. From 2026-10-07: ability icon art, `AttributesTab` group spacing, bestiary search placeholder, constellation
   label clip, bench tier caption, cauldron `§` codes.
3. Config value names and descriptions are the humanised key and the TOML comment until
   `wizards_and_beasts.configuration.*` keys are written (the screen picks them up with no code change).
4. The Obscurial HUD badges are placed at fixed offsets measured on the English words.

## UI overhaul — 2026-10-21 (branch `feature/ui-overhaul`)

Material: **parchment**, as since 2026-09-23. A dark "night sheet" for the system screens was built and
shown on 2026-10-21; the user preferred parchment, so it was removed and only the structural redesign kept.
Plan and per-milestone status: `tasks/todo_ui_overhaul_2026_10_21.md`.

### Spell Menu — `client/spell/gui` (redesigned)
- Was: 310x250 design scaled 0.72–1.35 by `Layout.panel` while text stayed native, so at GUI 4 rows shrank
  under unshrunk names; socket labels fought for 38px; details a fixed column of y-offsets.
- Now: `SpellMenuLayout` (pure, unit-tested at 320x240 … 960x540) computes every rectangle in native pixels;
  painting, hit-testing, widget bounds and drop targets all read it. WIDE (library | wand | details) from
  440 GUI px wide, STACKED (library | wand over details) below.
- Library: search field (a letter typed with nothing focused starts a search), category filter chips (`ThemedChip`,
  disabled when nothing is known in the category), clipped list with headings, pips for proficiency,
  the bound socket's chevron, recharge time.
- Wand: engraved sockets in HUD order (hover ring, drop-target flare), at native 30px; empty sockets show
  their direction as an ink chevron (`Ui.arrow`), bound-spell rows under/beside the diamond as larger targets.
- Details: only fields the spell has (description only where the lang key exists, damage only if > 0),
  status chips (category, bound where, recharging), proficiency bar over its real range, requirement with
  ✔/✕, power lines; scrolls with the wheel and shows a track when taller than its well.
- Keyboard: ↑/↓ walk the list, 1–4 bind, Esc closes. Sync while open rebuilds the list (a refused bind no
  longer looks accepted until reopen).
- Seen in the client: 1920x1080 at GUI 2/3/4, 1366x768 and 1280x720 at GUI 3 (`run/screenshots/ui_overhaul*`).
- ⏳ At 1280x720 GUI 3 (STACKED) the details card is ~3 lines tall and relies on scrolling.

### Heritage gate — `client/heritage/gui` (redesigned)
- Was: three ◀ ▶ cyclers (heritage, lineage, condition) on parchment, a 424x240 design scaled up to 2.25x
  while text stayed native; lore cut at the panel floor; trait headings ran out of their column.
- Now: parchment, `HeritageSelectionLayout` (pure, unit-tested 320x240 … 960x540). All eight heritages
  listed with a gem in their signature colour and a "Soon"/"Closed" chip from `HeritageRules.refusalKey`
  (tooltip says why); lineages as chips; condition as a cycler only where the lineage can carry one;
  dossier scrolls (adds the lineage note and the condition's description, where the lang has them);
  preview + traits column (traits scroll, headings wrap). Under 360 GUI px content: two columns, traits
  close the dossier.
- Confirm card over the dimmed sheet: what is sworn (with any condition), "!"-marked final warning,
  Not Yet / Seal It (green). Enter seals, Esc backs out, Tab/Space work the buttons.
- Unchanged: first-join gate (Esc swallowed), admin preview sends nothing, server re-checks the rules,
  `HeritageSelectC2SPayload` payload.
- `HeritageDossierRenderer` now takes a `UiSurface`; the Control Center's `HeritagePreview` keeps parchment.
- Seen: 1080p GUI 2/3/4, 1366x768 + 1280x720 GUI 3, confirm card GUI 3/4 (`run/screenshots/ui_overhaul_m3*`).

### Wandmaker's Bench — `client/wand/gui` + `wand/gui/WandmakersBenchMenu` (redesigned)
- Was: 176x196 generated sheet on the workbench paper whose wells were kept in step with the menu by hand;
  station slots unlabelled; status cut to one line ("Place a shaped blank and…"); tier bar unlabelled under
  the hotbar (open item 4 of the 10-07 audit); title on the sheet's frame rule.
- Now: 180x232 on the shared parchment, drawn procedurally from the menu's own constants
  (`GUI_W/GUI_H`, `slotOrigins()`), which the menu's `Slot`s also use — frames cannot sit off a slot.
  Station row Blank + Core → Wand (larger gilt-ringed result frame), captions under each, the slot that
  takes the carried blank/core outlined, arrow turns gilt when a wand is ready. Flexibility cycler on paper.
  Status wraps to two lines. "Bench tier" row: caption, bar over its real 0–3 range, value; tooltip on the
  whole row. Inventory 4px lower and 2px in, clear of the frame rule.
- Slot order unchanged (0 blank, 1 core, 2 output, 3–29 inventory, 30–38 hotbar), so `quickMoveStack` is
  untouched. `WandmakersBenchGeometryTest` pins order, bounds and no-overlap.
- Retired: `textures/gui/wandmakers_bench.png` and `gui_chrome.py`'s `a_wandmakers_bench` with its
  bench-only helpers. New kit: `Ui.slot`, `Ui.resultSlot`, `Ui.slotTarget`.
- Seen: 1080p GUI 3/4 and 720p GUI 3, empty and with a blank + core seated (`run/screenshots/ui_bench_after`).
- ⏳ Not exercised by hand in a live client: shift-click, drag-split, taking the wand. Code paths unchanged.

### Hermione's Bag — `client/item/HermionesBagScreen` + `item/trinket/HermionesBagMenu` (redesigned)
- Was: vanilla `generic_54` recoloured onto paper with a row of beads in the title band — the mod's
  signature artefact opened as a double chest.
- Now (user: "it's a pink bag, that needs to shape the design"): the bag half is pink beads set brick-fashion
  on rose silk with the odd pearl, gilt piping, a gilt kiss-lock clasp across the top, the name on a satin
  tag, and the 54 slots sunk into deep rose satin lining (rose slot wells). The player's inventory is a
  parchment strip below, so bag and pockets are two things at a glance. The held bag's hotbar slot is
  ringed in bead pink with a tooltip saying why it will not move.
- Geometry in the menu (`GUI_W/GUI_H`, `slotOrigins()`), read by its slots and the screen's frames;
  capacity (54) and slot order unchanged, so `quickMoveStack` is untouched. 180x239 — fits the 240px floor.
  `HermionesBagGeometryTest` caught the hotbar frames touching the strip's inner rule at 237 high.
- Art: `gui_chrome.py` `container/hermiones_bag/{fabric,lining,clasp_bar,clasp_ball}.png` (64/8 tiled);
  the old `container/hermiones_bag.png` and its generator are gone. Kit: `Ui.slot(g, x, y, face, shadow, lip)`.
- Seen: 1080p GUI 3/4 and 720p GUI 3 with items packed (`run/screenshots/ui_bag`, harness step `hermiones_bag`).
- ⏳ Not exercised by hand: shift-click both ways, drag-split, the pinned slot refusing a swap.

### M6 — character sheet, skill web, handbook, bestiary (2026-10-22, parchment, layout fixes only)
Audited from clean GUI-4 shots (the harness now parks the cursor top-left; before, it sat mid-screen over the
sheet's Skills tab and its tooltip covered every page).
- ✅ Attributes: a stat group's effect line ended where the next stat's name began ("Spell Damage" read as the
  heading of "Precision"). Groups are 33px with a rule between them; a gap before the Attributes section.
  (Closes the 10-07 open item.)
- ✅ Skills: pathway names ran under their E/M/A counters ("Dark Arts SpecE 3/3"); counters first, name
  ellipsised to what is left; the build header's value fitted the same way.
- ✅ Reputation: each axis's pole names sat on the next axis's title; a rule and space after every axis.
- ✅ Every tab: 17 hard cuts (`plainSubstrByWidth`, e.g. "Professional Reputati") now end in an ellipsis
  (`UiText.fit`).
- ✅ Skill web: constellation labels near the chart's rim slide inboard instead of being cut ("Monocer").
- ✅ Handbook: the landing text ran through the progress block's rule; it is bounded above it with an ellipsis.
  The seal grid now has a caption under it naming the part under the cursor (or how to use it) — the seals
  carry no words, and the tooltip covered the seals being read.
- ✅ Bestiary: search placeholder ("Search creatures"). (Closes the 10-07 open item.)
- ⏳ Handbook landing flavour's second sentence does not fit the left page at its current crest/title sizes.

### M7 — remaining screens (2026-10-22; spell HUD untouched at the user's request)
Captured all 25 remaining player screens at GUI 4 (new harness steps: niffler_pouch, gringotts, floo_network,
floo_registration, marauders_map, vocation_selection, skill_access_denied, pensieve, hud).
- ✅ Gringotts: exchange, Dragot and bulk buttons were fixed design widths that shrank with the panel while their
  labels did not ("29K →…", "Withdraw…"); each now takes half its column. The move buttons' glyphs were U+25B8/
  U+25C2, small triangles that render as dots; now ◀ (into the vault column) and ▶ (into the wallet).
- ✅ Marauder's Map: two footer lines a scaled 10px apart (7px at GUI 4) overprinted each other and the frame; now
  one line — position first, the charted count ellipsised — beside filter buttons sized to their labels.
- ✅ O.W.L. desk: status lines wrap to two lines instead of being cut ("…Exceeds Expecta"); the button row is
  split by what each says ("Choose Your Path" read "Choose Your…").
- ✅ Pensieve: text stops short of the scrollbar column ("0s agc").
- ✅ Niffler's pouch: object-led like Hermione's bag — tufted black velvet fur with a blue-grey sheen and stolen
  coins caught in it, slots sunk into brown suede, the name on a coin-gold tag; inventory on a parchment strip.
  Geometry in `NifflerPouchMenu` (`slotOrigins(rows)`, adult 3 rows / baby 1), `NifflerPouchGeometryTest`.
  Title translated (`container.wizards_and_beasts.niffler_pouch[.named]`; was English literals). Retired
  `tools/pouch_textures.py` and its two sheets; art in `gui_chrome.py` `container/niffler_pouch/`.
- ➖ Checked, no change: ability wheel, apparition, config board/chapter/gate, diary write/possession, Floo network
  and registration, Imperio, ministry licence, mirror call/view, Ollivander trial, O.W.L. results/sitting/profession,
  skill-access notice, vocation selection, HUD (no spell HUD changes).

### M8 — final validation (2026-10-22)
- Capture sweep: the ten redesigned screens at 1920x1080 GUI 2/3/4, 1366x768 and 1280x720 GUI 3 (50 shots,
  `run/screenshots/ui_m8`), reviewed per screen.
- ✅ Gringotts at 720p: the coin move buttons scaled below the width of their arrow and drew blank; they keep a
  native minimum (shared by layout and painting). That pushed them over the Wallet figures, so the figure
  columns now slide left of the buttons sized to their header words, and a coin whose name no longer fits shows
  its unit letter (G/S/K — the screen's own exchange shorthand) instead of "G…".
- ✅ Branch review (read-only agent over `dev...feature/ui-overhaul`): slot order vs `quickMoveStack` verified for
  bench, bag and pouch (incl. baby pouch and pinned slot); heritage gate keeps Esc swallowed and sends nothing in
  preview; scissors balanced; new lang keys present. Two low risks fixed (heritage first-open guard for a heritage
  without lineages; spell list never forced taller than its well). Kept by design: ↑/↓ walk the spell list
  while the search field is focused.
- ⏳ Gringotts at 720p still shortens "Deposit all/Withdraw all" — the screen scales its whole layout (`Layout.panel`);
  a native-pixel layout like the spell menu's would remove the remaining squeeze.
- ⏳ Not exercised by hand in a live client: bench, bag and pouch transfers (shift-click, drag-split, pinned slot).

### Artefacts from their objects (2026-10-22, after M8)
Same treatment as Hermione's bag and the Niffler's pouch; art in `gui_chrome.py` `artefact/<name>/`.
- **Two-way mirror** (`MirrorChrome`): call screen is silvered glass in an engraved pewter frame with rosette
  corners; the name is breathed onto a patch of fog (`ThemedTextField.bare`: no paper well, an underline for
  focus). View screen: dark glass in the same frame, face drawn into it, name on an engraved pewter plaque,
  pewter buttons (`sprites/mirror/`). Slate inks on the light glass (7.3 / 4.9 : 1).
- **Riddle's diary**: worn black leather cover with a gold-tooled line, aged cream page, ruled under every line of
  the transcript with a faint red margin, the line written straight onto the page, a leather "Write" tab. Riddle's
  reply inks (grey → purple → blood red by tier) are clamped onto the new page stock.
- **Pensieve**: carved stone basin with runes cut round the rim; the list and detail sit in pools of silvery
  memory-stuff (slow currents, low contrast so text stays clear) inside a carved lip; hovered/chosen rows lift as
  a brighter wisp.
- Unchanged: the possession overlay (already its own red-on-dark), the Marauder's Map (its own hand-drawn
  parchment is the object).
- Seen at 1080p GUI 3/4 and 720p GUI 3 (`run/screenshots/ui_artefacts*`).

### Gringotts — rebuilt from scratch (2026-10-22, user: "scrap the structure and redo it")
- Was: a scaled 400x256 ledger sheet, fifteen buttons at fixed design widths (labels and arrows no longer fitted
  at 720p), and the whole screen recreated on every vault sync (the server re-sends "open" after each action).
- Now: the bank's white marble (gold inlay) round two ledger pages, native-pixel `GringottsLayout` + test
  (1080p GUI 2/3/4, 768p, 720p, 320x240; tabs "Vault | Counter" under 360px of content).
  - **Vault page:** each coin a row — real item icon, name, vault count, ◀ ▶, wallet count — so the arrows sit
    between the two figures they move coins between. Amount picker 1 / 10 / 64 / All (the server always took an
    amount and caps it at 4096). Deposit all / Withdraw all; totals on a double-ruled foot (Knut total on hover).
  - **Counter page:** "Exchange, within your vault" (4 trades), Dragots with the rate, a ▲/▼ drift chip and the
    purse, Sell/Buy 1 and 10, Bank business.
  - Controls that cannot act are greyed from the synced vault and inventory, mirroring the server's checks
    (it still decides). Arrow tooltips say how many move ("Deposit 10 Galleons into your vault").
  - `ClientScreenHooks.openGringottsScreen` keeps an open counter instead of replacing it, so the amount, tab
    and focus survive each action.
- Kit: `ThemedChip.skinned(…)` (a `button_select` pressed face). Art: `gui_chrome.py` `artefact/gringotts/`,
  `sprites/gringotts/`. 8 obsolete lang keys removed, 23 added. Capture step `gringotts_filled`.

