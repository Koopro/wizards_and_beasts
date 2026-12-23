# Alpha Smoke Checks — 0.1.0-alpha.1

> **Status:** Live, updated as work lands · last changed 2026-12-14.

The vertical slice, by hand. Everything here is a scenario the automated gate
(`test` → `runData` → `runGameTestServer` → `build`) does **not** cover, because it needs a
live world, a client, or both.

Run the whole list against a **fresh singleplayer world in Survival**, then again in
Creative for the steps a fresh survival world cannot reach yet. Record failures in
[`KNOWN_ISSUES.md`](../KNOWN_ISSUES.md).

## Preconditions

```
/wandb admin module list
```

Confirm the states match [`ModuleDefaults`](../../src/main/java/at/koopro/wizardsandbeasts/module/ModuleDefaults.java):

| Expect `ENABLED` | Expect `PREVIEW` | Expect `DISABLED` |
|---|---|---|
| `WANDS`, `WANDS_AND_SPELLS`, `SKILL_TREES`, `BROOM_FLIGHT`, `POCKET_DIMENSIONS`, `FLOO_NETWORK`, `CHARACTER_SHEET`, `STRUCTURES`, `HANDBOOK`, `GRINGOTTS`, `WANDWOOD`, `MAGIZOOLOGY`, `WIZARDING_FOOD`, `ARTEFACTS`, `FURNISHINGS`, `SCHOLARSHIP` | `PROFICIENCY`, `PLAYER_ABILITIES`, `CREATURES`, `BESTIARY`, `PLAYER_ANIMATION`, `OWLS`, `PLAYER_STATS`, `HERITAGE`, `APPARITION`, `SETTLEMENTS`, `CHAMBER_OF_SECRETS`, `AZKABAN` | `DARK_ARTS`, `MINISTRY` |

A mismatch means either the world was migrated (module state is stored per world) or a
config override is in play — resolve it before continuing, or the rest of the list proves nothing.

---

## S1 — Heritage first join

1. Join the fresh world.
2. **Expect:** the heritage selection screen opens and cannot be dismissed.
3. Cycle with `◀ ▶`. **Expect:** only Wizardkind is selectable; the other seven peoples show but
   refuse. The right-hand panel reads in words — Traits, Magical affinities, Special, each trait with its sentence —
   with no Health/Speed/Armour numbers anywhere.
4. Pick Wizardkind, half-blood, and the condition "Lycanthropy: Bitten"; confirm.
5. **Expect:** the screen closes, the character sheet shows the lineage *and* the condition, and the
   body is the werewolf human form (visibly different from a plain Wizardkind pick).

**Fail modes seen before:** selection completing without assigning a form, which silently
skips all 22 size profiles.

## S2 — Wand obtain and bond

1. Craft a **wandmaker's bench** (`wizards_and_beasts:wandmakers_bench`), a **wand blank**
   (`wizards_and_beasts:wand_blank`), and one core material (e.g. `unicorn_hair`).
2. Use the bench, pick a wood and core, craft.
3. **Expect:** a `wizards_and_beasts:wand` with wood/core/length/flexibility in its tooltip.
4. Hold it. **Expect:** a bonding result — the wand either chooses you or does not, and says so.
5. If it refused, craft a different wood/core pair and repeat.

**Expect not to see:** every wand refusing every player. That was the shipped state before the
bond-math fix; a total refusal rate is a regression, not bad luck.

Creative shortcut: `/give @s wizards_and_beasts:wand`.

## S3 — Cast a spell

1. With the bonded wand in hand: `/wandb magic spell learn lumos`.
2. Press `X` and hold. **Expect:** the spell wheel opens showing the spells you know.
3. Aim at `lumos`, release. **Expect:** the wheel closes and the HUD diamond's active slot
   shows Lumos.
4. Right-click to cast. **Expect:** the cast plays, the slot's cooldown sweep runs down, and
   the GCD ring flashes.
5. Cast again immediately. **Expect:** refusal — the denied sound, an action-bar line, and
   the same reason on the HUD for about three seconds.
6. `/wandb magic spell forget lumos`, then try to cast. **Expect:** "You have not learned this
   spell yet." — a *different* line from the cooldown one.
7. Drop the wand and try to cast. **Expect:** "You need a wand in hand to cast."

**The point of steps 5–7:** three different refusals must produce three different messages.
A generic "can't cast" for all three is a failure.

## S4 — Skill tree

1. Press `K`.
2. **Expect:** the skill web opens and draws the star-chart background.
3. Pick an unlockable node. **Expect:** unlocking it produces a toast (not a chat line — chat
   draws *under* an open screen and would be invisible).
4. Pick a locked node. **Expect:** a refusal toast naming the missing requirement.

## S5 — Floo travel

1. Craft a `floo_fireplace`, a `floo_grate` and `floo_powder`.
2. Place two fireplaces far apart; register both.
3. Throw powder into one and pick the other as destination.
4. **Expect:** arrival at the second fireplace, with travel sickness applied.
5. Repeat several times. **Expect:** an occasional dark-weighted misfire — that is designed,
   not a bug. A *guaranteed* misfire is a bug.

## S6 — Broom flight

Do this on **two** brooms — the starter `broom` and a `firebolt_supreme` — because the impact and
camera maths are now per-broom, and the bug they replaced only showed as a difference between the two.

1. Craft or `/give @s wizards_and_beasts:broom`.
2. Use it on the ground. **Expect:** a `wizards_and_beasts:broom` entity spawns and you mount it.
3. Fly: W drives, S reverses, jump climbs, sneak descends, sprint boosts. **Expect:** pitch/yaw
   control, and the flight pose applied to the player model (`PLAYER_ANIMATION` is `PREVIEW` — the
   pose may read wrong at extreme pitch).
4. **Let go of everything mid-air.** Expect the broom to *settle downward*, slowly, and not to
   accelerate into a fall. Hovering forever is the old behaviour and a regression.
5. **Land on flat ground at a controlled descent.** Expect no damage, no durability loss, and a
   quiet touchdown. Check the broom's durability before and after: unchanged is the pass.
6. **Fly flat out into a cliff face.** Expect a real crash — dismount, damage, particles — on
   *both* brooms. The starter broom used to be unable to register any impact at all.
7. **Fly the Firebolt Supreme at about two-thirds throttle into a wall.** Expect to survive. It used
   to be fatal at that speed.
8. **Dismount while hovering over open ground.** Expect to be put down on the ground below, not left
   in the air, and not flung forward at flight speed.
9. **Dismount while parked inside a doorway.** Expect to end up beside the broom, not inside a block.
10. **Fly into water, then (in Creative) into lava.** Expect the flight to end, the rider to be set
    down at the nearest clear footing, the broom to drop as an item, and an action-bar line saying so.
11. Watch the wind and FOV at speed. Then set `broomFovEffect=0` and `broomWindVolume=0` and confirm
    both stop entirely — the accessibility path has to actually work.

## S6b — Floo travel

1. Build two fireplaces far apart. Register the first: look at it and run
   `/wandb world floo register "The Burrow"`. Register the second as `"Grimmauld Place"`.
2. Stand at the first with **no powder** and try to travel. **Expect:** "You have no Floo Powder" —
   and confirm no powder was taken, because there was none to take.
3. Stand somewhere with **no fireplace** and try to travel. **Expect:** "No lit, registered fireplace
   within reach." This used to fail silently, which is the thing being checked.
4. With powder, travel A → B. **Expect:** arrival at B, a toast (not a chat line), travel sickness,
   and green flame at the far end.
5. Travel back and forth several times. **Expect:** an occasional misfire to a different address,
   reported as a FAIL toast naming both where you meant to go and where you ended up. Designed —
   a *guaranteed* misfire is a bug.
6. **Rename a fireplace:** re-register "The Burrow" as "The Burrow Annexe". Open the destination
   list. **Expect exactly one entry**, under the new name. Two entries, or the old name still
   working, is the ghost-registration bug returning.
7. **Break a registered fireplace.** **Expect:** it disappears from the destination list.
8. Confirm nothing in steps 4–7 wrote to chat.

## S7 — Summon a creature

`CREATURES` is `PREVIEW`, so the summon command is the intended access path.

Two groups, and the whole point of this step is that they behave differently — see
[`KNOWN_ISSUES.md`](../KNOWN_ISSUES.md) §4 for which creatures are in which, and
`creature/AlphaRoster.java` for the four conditions an id has to meet to be called alpha-ready.

```
/wandb beast creature list
```

1. **Expect:** the report distinguishes the alpha-ready roster from the placeholder ones.
2. Summon one from the **alpha** roster: `/wandb beast creature summon hippogriff`.
   **Expect:** a hand-built rig, AI beyond wander-and-look, and a loot table on death.
3. Summon one **placeholder**: `/wandb beast creature summon kneazle`.
   **Expect:** a six-to-nine-cube untextured box that idles and wanders, and drops nothing.
   That is the documented state, not a failure.
4. Summon `hungarian_horntail`. **Expect:** a real rig and the breed's fire/venom kit.
5. Wander a fresh world without summoning anything. **Expect:** only alpha-roster creatures
   spawn naturally (`creatureNaturalSpawns`), plus the few kept on for progression reasons.
6. Open the creative tab. **Expect:** no spawn eggs for placeholder creatures
   (`showPlaceholderSpawnEggs`, off by default).

## S8 — Bestiary

1. Craft the bestiary (`wizards_and_beasts:bestiary`) and open it.
2. **Expect:** the full article roster exists, most of it locked (see `KNOWN_ISSUES.md` §4b).
3. Encounter a creature you have not met. **Expect:** its entry unlocks on sight. Unlocking is
   `PREVIEW`-grade — an entry unlocking at the wrong tier is a known limitation, not a new bug.
4. **Expect the art to be thin:** procedural 32px portraits, and no per-entry illustration in the
   detail pane.
5. `/wandb beast bestiary unlock <id>` then reopen. **Expect:** the unlock is reflected.

## S9 — Structures follow their module

1. `/wandb admin module list` — confirm `AZKABAN` and `CHAMBER_OF_SECRETS` are `PREVIEW`.
2. `/wandb world azkaban locate`, then `/wandb world azkaban teleport`.
3. **Expect:** you stand on the pier before the tower, with Dementors in its shaft. Save, reload: both are still there.
4. In a second new world, set both modules to `disabled` before exploring. **Expect:** neither structure generates.

## S10 — Handbook

1. `/give @s wizards_and_beasts:ministry_handbook`, open it.
2. **Expect:** a contents page with nine Part tabs on the right edge, a search line and "Begin with" entries.
3. Open Part II (Wands). **Expect:** a list of entries with one redacted "RESTRICTED" row; hovering it shows a hint.
   The book-and-chart switch at the top swaps to a chart of the same entries joined by ink lines.
4. Open an entry, lay a ribbon (ribbon tab above the page), close and reopen. **Expect:** the ribbon on the contents
   page, the entry ticked as read in its Part.
5. Craft a wand (earns `progression/wand`). **Expect:** a violet Ministry memo slides in ("New entry: ...") and the
   redacted row is now readable.

---

## S11 — Character sheet

1. Open the inventory. **Expect:** the Character Sheet tab button, with an icon — never a magenta
   square.
2. Open the sheet. **Expect:** no missing-texture checkerboard anywhere, at GUI scale 2 **and** 3.
3. **Expect an amber corner mark** on any tab whose data comes from a `PREVIEW` module — Attributes
   while `PLAYER_STATS` is `PREVIEW`. Flip it with `/wandb admin module set player_stats enabled` and
   confirm the mark goes away.
4. Click every tab at scale 2 and at scale 3. **Expect:** each one selects; hit areas track the
   drawn tabs at both scales.

## What the automated gate covers instead

| Gate | Proves |
|---|---|
| `./gradlew test` | Pure logic under `src/test/java` — module state resolution, content indexing, spell learning eligibility, requirement evaluation, reject-code mapping, cooldown display maths, spell-wheel selection. Runs under FML, so registry-adjacent code is loadable. |
| `./gradlew runData` | Datagen runs clean and `src/generated/resources` is reproducible. **Warning:** runData stubs placeholder textures into `src/main/resources` — never `git add -A` after it. |
| `./gradlew runGameTestServer` | The dedicated server boots, all registries load, and every datapack file parses. It does **not** run any scenario: the repository has no `@GameTest` classes yet (`KNOWN_ISSUES.md` §8). |
| `./gradlew build` | Compiles and jars. |

Adding `@GameTest` coverage for S3, S7 and S9 is the obvious next step; each needs a structure
template under `data/wizards_and_beasts/gametest/structures/` first. A flaky game test is worse
than the manual step it replaced, so unit-test anything that can be made pure instead.

## Spell tracing (2026-10-21, `feat/spell-tracing`)

Manual — the screen has no automated client test. Fresh survival world, `/wandb magic spell forget lumos` if needed.

1. Hold a Standard Book of Spells written with Lumos, hold right-click 3 s → **Trace Lumos** opens; chip says
   *Basic*; green start mark pulses (static with `reduceScreenEffects=true`); status counts down "Begin within".
2. Press on the green mark, trace to the blue ring → gold progress follows; on arrival "Learned Lumos",
   accuracy shown; Close returns to the game; Lumos **and** Nox are in the spell list; the book is still held.
3. Repeat with a torn page of Alohomora but leave the lines → red X at the slip, "Your wand strayed outside
   the lines.", "Nothing was used up"; page count unchanged; **Try again** opens a fresh path (different shape).
4. Release the mouse halfway → "The gesture was not finished"; let the timer run out → "Too slow".
5. Toggle **Steady hand** before starting → the corridor visibly widens; the toggle is disabled once tracing.
6. Skill web: allocate `frigora_unlock` → the trace opens over the web; press Esc → back on the web, node card
   reads "Lesson not yet traced. Click to trace it."; click the node → trace reopens; pass → Frigora known.
7. Resize the window / change GUI scale mid-challenge → corridor re-rasterises, still aligned with the markers.
8. Dark Arts spell (with `dark_knowledge` held): edges are red; after a fail, Try again is disabled with
   "You can try again in 10s" until the delay passes.

## Vanishing Cabinet (2026-10-22, `feat/vanishing-cabinet`)

Manual. You need a survival world, two cabinets (from the recipe or `/give`) and a wand.

1. Place both cabinets. Each is two blocks tall, faces you, and shows a gold latch at mid-height.
2. Sneak and click cabinet A with the wand: "The cabinet hums…". The wand does **not** cast. Sneak and click
   cabinet B: "The cabinets are linked…".
3. Click A (no sneak, any item in hand): you come out in front of B, facing away from it. Click B straight away:
   nothing happens (cooldown). Click B again: you come out at A.
4. As a second player, click A: "The door will not open for you." As the owner, sneak and click with an empty
   hand: "Anyone may now step through…". The second player can now travel.
5. Put a block in front of B's doors and click A: "Something blocks the way out…". You do not move.
6. Sneak and click A with the wand: "Touch your wand to it again…". Within 5 s do it again: "The link is broken."
7. Re-link, then break B: you get one cabinet back, and A reads "Just a cabinet…".
8. Link a cabinet in the Nether to one in the Overworld and travel both ways. Then try a cabinet inside a trunk
   (pocket realm): it refuses to link.

## Mirror of Erised (2026-10-22, `feat/mirror-of-erised`)

Manual. You need a survival world and a mirror (`/give @s wizards_and_beasts:mirror_of_erised`).

1. Place it: a gilded mirror two blocks tall on clawed feet, facing you.
2. Click it: the mirror screen opens. The vision fades in from the dark. In a fresh world an italic clue line
   should appear under the vision (a creature and a biome, a spell and a kind of place, a fireplace, or a shop).
   Hover the engraved top rail to see the inscription and its reading.
3. Click it again: a different vision, no clue, "It is hard to look away.", and Slowness plus Hunger.
4. Click a third time: the effects are stronger. A fourth time: "Only your own face looks back at you, tired."
   and "Enough for today."
5. Sleep through to the next day: the mirror shows visions again.
6. As a giant (or centaur, house-elf, vampire…), the visions are that heritage's own. A player who lost a
   companion sees it named.
7. Break it: you get one mirror back, whichever half you broke.

`ArtefactShowcaseCapture` (`WB_ARTEFACT_SHOWCASE=1`, world `wb_cabinet_capture`) photographs it in
`run/screenshots/artefact_showcase/`.

## Sword of Gryffindor and the Sorting Hat (2026-10-22, `feat/sword-of-gryffindor`)

Manual. You need a survival world and `/give @s wizards_and_beasts:sorting_hat`.

1. Wear the Hat (head slot or the Curios head slot): a patched, slumped brown hat on your head in third person.
2. Without the Hat, let a Warden (or a basilisk, or a Dementor) beat you below a third of your health while you
   fight back: nothing happens.
3. With the Hat, do the same: "Something heavy and gleaming falls out of the Sorting Hat…", and the sword is in
   your inventory. It has an epic name and never loses durability.
4. Repeat the fight: no second sword. Throw the sword into the void (or blow it up), then fight again: it comes
   back.
5. Kill a basilisk with the sword: "The blade drinks the basilisk's venom…". It now glints, and its tooltip says
   it is impregnated.
6. Hold Riddle's diary in the off hand and use the sword: the diary is destroyed and the sword stays (needs the
   Dark Arts module).

## Wandmaking (2026-10-22, `feat/wandmaking`)

Manual. You need a survival world and a bench. (Since 2026-11-26 the bench has no tier: making is act by act,
see "Wandmaker's bench" below; refining asks for the bench's tools.)

1. Ollivanders, at the wandmaker's friend tier: thunderbird tail feather, wampus cat hair, troll whisker and
   White River Monster spine are for sale. Knockturn (trusted contact) sells the first three and rougarou hair.
2. Make a holly + rougarou hair wand at the bench. Its tooltip shows a Dark Arts bonus and
   extra misfire. A holly + unicorn hair wand shows a Dark Arts penalty and −misfire in green.
3. Right-click the bench holding a finished wand: "Mending a Wand" opens (plain right-click still opens the
   bench). Polish with honeycomb: the output wand's integrity rises. Take it: the honeycomb and the old wand are
   spent. With the varnish pot on the bench the polish is stronger.
4. Re-fit stiffer with a log of the wand's own wood (spruce for holly). Without the lathe chisel on the bench it
   says "Needs the Lathe Chisel on the bench"; without Wandlore's "Grain of the Wood" it says "Needs Grain of the Wood".
5. "New handle" with any log: the wand's handle changes, and nothing else does.
6. Find a rougarou in a swamp (default spawn setting): it drops rougarou hair.

## Wandmaker's bench (2026-11-26, `feat/wandmakers-bench`)

Manual. Survival world, a bench, a shaped blank (a blank used on a log takes its wood) and a unicorn hair.

1. Place the bench: it takes two blocks. Lay the five tools on it (use each on the bench); they show on the rig.
   Sneak with an empty hand: they come back.
2. Put the blank and the core in. The screen shows the next act ("Turn") and its odds: "Crack ≤ N% ·
   forgives N". Lay the chisel and the number falls.
3. Press Turn: the screen closes and a parchment strip above the hotbar shows marks sliding to a line. Press use
   on each. Use does not open the bench while it plays. At the end: "Turning the blank: done (N%)".
4. Bore: hold use to keep the bit inside the moving band. Marry: press on the core's pulse (unicorn steady,
   dragon uneven, phoenix fast and shifting). Seal: four slow strokes.
5. After the seal, sparks fly and the wand lies in the output slot. A poor making: "a flawed wand (integrity N%)".
6. Miss every stroke of a turn a few times: the blank can split ("The blank splits along the grain"); the core
   stays. Miss a marrying: the core can be lost; the blank stays bored, and another core can be tried.
7. Close the world mid-making and reopen: the stage rule on the screen shows the same stages burnt.
8. The screen is the bench top seen from above. Press the "Mend" and "Restyle" leather tags over its back edge:
   each opens on the same bench (a wand left in one comes back to the inventory). In Mend, press a work on the
   rule (Polish, Stiffer, Suppler, Handle, Adorn) to choose it. In Restyle, drag the wand on the baize to turn it.

## Learning spells (2026-10-23, `feat/spell-acquisition`)

Manual. New survival world.

1. Choose a Wizardkind heritage: a "Your first light" toast. Lumos and Nox are in the spell list, and you still
   have 3 skill points.
2. Open the skill web: the Lumos node costs 0.
3. Open village chests until a spellbook drops. Hold right-click to read it. It always opens a trace, because
   every village book can be read from scratch.
4. Close the trace screen of an advanced spell (any book a skill gates), log out and back in, then try again: it
   is still waiting.
5. Craft a book + ink bottle + feather: a blank spellbook. At a study lectern, with a known spell active and ink
   in your pack, use the blank on the lectern: a written copy.
6. Learn Petrificus Totalus from a book and cast it at a zombie: it stops dead.
7. As a goblin, try to read any spellbook: "Only someone who can use a wand can learn spells."

## Creature harvesting (2026-10-23, `feat/creature-harvest`)

Manual. Survival world, Bestiary and Magizoology on (default).

1. Kill a thestral without having studied thestrals: no tail hair. Study them to STUDIED (watch them, read the
   journal page) and kill another: sometimes a hair. A second kill straight after gives none.
2. Bond a thestral to 60 and stand near it: its tail hair is handed to you rather than dropped.
3. Find an occamy and wait near it for a few in-game days without hurting it: eggshells appear at its feet.
4. Apothecary, rank regular: murtlap essence, yeti fur, pukwudgie venom sac and matagot essence are for sale.
   Deliver four murtlap essence to a murtlap order.
5. Craft eight arrows around a pukwudgie venom sac: eight Arrows of Poison (strong).
6. Brew matagot essence, 2 quartz and 2 sweet berries in a brass cauldron: Draught of Peace. Drink it while
   nauseous: the nausea goes.
7. Run `/wandb admin module set ministry enabled` and stand near a goblin teller. Kill a unicorn: a Poaching toast,
   and the offence is on your record. Then bond a thestral to 80: an "Atoned" toast, and unicorns let you near.

## Heritage 2.0 (2026-10-29, `feat/heritage-2`)

Manual. You need a survival world and two players: A (an operator) and B.

1. Run `/wandb player heritage condition set B suppressed`, then `/wandb player heritage condition set B bitten`.
   The second command is refused with a sentence, and B still carries the Obscurus.
2. Run `/wandb player heritage condition clear B`, then `/wandb player heritage set A vampire born_vampire`.
3. A crouches and right-clicks B with an empty hand. B reads "... offers you their blood". B crouches and
   right-clicks A within 30 seconds. B is told the blood takes them, and A's blood bar drops.
4. B eats bread: it does nothing. B stands in the sun at noon: B burns. B's ability wheel shows the bat form.
5. Run `/wandb player heritage condition clear B`, then `/wandb player heritage set B goblin common`. Repeat step 3:
   both players are told a Goblin cannot be turned, and nothing changes.
6. Run `/wandb player heritage set B wizardkind half_blood` and `/wandb player heritage condition set B unleashed`.
   The character sheet shows "Unleashed path - mastery 0 / 100". In dark form, Grasp is refused with "needs 20
   mastery".

## The Apprentice's Path (2026-10-29, `feat/apprentice-path`)

Manual. Start a new survival world with a village nearby, then open the character sheet with C after each step.

1. Choose Wizardkind at the ceremony. You get a "Your path: The ceremony" toast and a Ministry Handbook in your
   pack. The recipe book lists the Wandmaker's Bench, and a chat line names the next step. The Identity page shows
   "Your first days" with the wand step marked Now.
2. Craft the bench and place it beside a jobless villager. Run the wand trial and take a wand. The toast says Lumos
   is on your spell wheel, and it is selected.
3. Hold right-click with the wand and let go. You get the First light toast and two Sickles.
4. Read a village spellbook and pass its trace, or unlock a web lesson and trace it. You get one skill point and a
   duelling dummy.
5. Watch a bowtruckle or a mooncalf calmly until its page reaches Observed. You get five Sickles.
6. Run `/wandb player path off`. The section disappears from the sheet. Run `/wandb player path on` and it comes
   back, with nothing paid twice.
7. In a fresh world, die while the ceremony is open (for example, stand in lava). After you respawn, the ceremony
   opens again.

## Expedition charts (2026-10-29, `feat/apprentice-path`)

Manual. Survival world with the Gringotts module on (the default), standing at a Gringotts teller.

1. Accept a desert expedition. The chart's X marks the nearest desert pyramid. Go there and open one of its chests.
2. Abandon or finish the contract, wait out the board cooldown, then accept a desert expedition again. The new chart's
   X marks a different, farther pyramid, not the one you emptied.
3. Run `/locate structure minecraft:desert_pyramid` to confirm the first site is still the nearest; the chart
   skipped it.

## The Chamber of Secrets (2026-10-29, `feat/chamber-of-secrets`)

Manual. Use a new survival world. In a world created before this change, or with an older config file, run
`/wandb admin module set chamber_of_secrets preview` first, and look in land not yet explored.

1. Walk the Apprentice's Path, or run `/locate structure wizards_and_beasts:chamber_of_secrets`. When the path is
   walked, a Serpent Chart arrives, and the character sheet shows "An adventure".
2. At the X: open the trapdoor in the ring of stones and climb down. Follow the pipes to the blank wall and cast
   Revelio: two bricks outline. Cast Alohomora on one: the doorway opens, and a "hidden seal" toast appears.
   (Without a wand: press the small button above the seal.)
3. Fill the dry cauldron with Aguamenti or a water bucket: the green gate rises. Empty it: the gate falls.
4. Enter the hall: a "basilisk wakes" toast, a boss bar, and the counsel line. Look away when it rears.
5. Kill it: a "Chamber is cleared" toast, and the Sword of Gryffindor rises over the dais. Only you can pick it up,
   and its tooltip shows the venom.
6. Leave and come back after 2 minutes in a second Chamber where the basilisk was woken but not killed: it sleeps,
   and wakes whole.
7. Wear the Sorting Hat in a fight at low health with the sword out in the world: nothing. Destroy the sword (throw
   it in lava), then fight again: it is returned to you, because you slew a basilisk.

## Superseded: wizarding hamlets (2026-11-01, `feat/living-world`)

The hamlet was retired from current `dev` in `fe6a45bb`. The numbered steps below are historical and must not be run
against current `dev`; the current player-facing route is in [`DIAGON_ALLEY_PLAYTEST.md`](DIAGON_ALLEY_PLAYTEST.md).
They were not completed by a human player; previous scripted hamlet checks do not substitute for the current route.

1. Finish the Apprentice's Path, or `/wandb player path off` and find a hidden cache: you get a Wayfarer's Chart.
2. Follow it. The Spire should be visible over the trees from a distance. Does it read as a leaning tower?
3. Walk in: a toast names the hamlet, once. Look at each building by day and by night. Is anything too dark, or
   floating, or buried? Do the signs read at every rotation? Are the windows lit?
4. Right-click each person: the board opens with a greeting and topics. Ask something. Do the skins read as people?
5. Carry Sickles to the goblin teller, deposit, and buy dittany at the apothecary. Withdraw a Sickle.
6. Buy down a rare good until it says sold out. Reload the world: still sold out. Wait two game days: some is back.
7. Compare two hamlets' apothecaries: the goods differ, the prices match.
8. Hit a person until they fall: a crack, smoke, nothing dropped. They return next dawn with the same name.
9. Two players at one shelf, both buying the last unit.
10. Two players at one board: each sees their own greeting and answers.
11. In the apothecary cellar, Revelio the far wall, then Alohomora. Or use the button above the seal.
12. Try a wand from the wandmaker's board. Sit an O.W.L. at the Reading Room desk.

## Current Diagon Alley Survival playtest (2026-12-14)

Manual, **not yet run by a player**. The Wayfarer's Chart now targets the Leaky Cauldron/Diagon Alley; use the
[`DIAGON_ALLEY_PLAYTEST.md`](DIAGON_ALLEY_PLAYTEST.md) checklist for the full Survival journey. The dev-only natural-find
capture verifies a generated pub start and its public Floo registration in Creative/Peaceful, but does not test chart
delivery, passage use or player navigation.

## Brewing (2026-10-23, `feat/brewing`)

Manual. You need a survival world, a pewter and a brass cauldron on a heat source, and two players for steps 7-8.

1. New player: brew Pepperup (blaze powder + sugar, pewter). It starts normally ("Ready in ...").
2. Brew Skele-Gro (2 dittany, 3 bone meal, 1 ghast tear, brass) without having read anything. The message says
   "An experiment begins". If it works, a toast says you learned it.
3. Hover Magical Drafts and Potions (apothecary): it lists Skele-Gro, Silver Solution and the Mandrake draught.
   Hold right-click for three seconds: a toast names what you learned, and the book stays in your hand.
   Hover again: the known recipes now show their ingredients and cauldron.
4. Open a stronghold library or village temple chest in a new world: a Potion Recipe Page sometimes appears.
   Reading it teaches the one recipe on it.
5. Bottle a brew with no skill and no O.W.L.: the tooltip says "Thinly brewed: lasts 85%". Then run
   `/wandb player skill force_unlock @s potion_potency` and `/wandb player owls set_grade @s POTIONS O`; the next
   bottle says "Finely brewed: lasts 130%".
6. Pull a Devil's Snare by hand: it drops. Find a wild Mandrake on grass in a new world (rare, plains and
   forests); it does not pop off.
7. Hold a Polyjuice bottle and right-click the other player: "You drop one of <name>'s hairs into the Polyjuice".
   The other player sees "Something tugs at your hair". Drinking the bottle disguises you as them.
8. Petrify the other player (`/wandb player condition set petrified true <them>`). Right-click them with a Mandrake Restoration
   Draught: they can move again, and you get the glass bottle back.

## November 2026: houses, Hogsmeade, systems audit, wardrobe and bonds (2026-11-25)

Manual. First run in live clients on 2026-12-01, by a scripted two-client probe rather than by hand; the results
and the preconditions the steps leave out are under "Results" at the end of this section.
Survival world, two players for steps 4, 11 and 13. Work through it in order: the first join leads into the rest.

1. **First join.** New player: the heritage ceremony opens; pick Wizardkind. Get a wand (Ollivander's or the
   path), cast Lumos. Does the first ten minutes read as one path?
2. **Sorting.** Wear the Sorting Hat while unsorted. Within a second the Hat murmurs (own sound, not vanilla) and
   the drawn Sorting screen names the house it leans to. If it is unsure you may plead; take its choice. The
   character sheet now shows the house.
3. **House scarf.** Before step 2, wear a plain scarf: grey on charcoal. After sorting, the same scarf shows your
   house colours, worn and in third person. Craft a scarf in another house's colours (scarf + dyes): it keeps
   them on you.
4. **Seen by others.** The second player, unsorted, wears a plain scarf: you see it grey; sort them, you see it
   change without either of you relogging.
5. **House Cup.** Earn and lose house points. After the 7-day cycle the Cup is settled: a
   toast, a chat line, the feast sound and a Daily Prophet story. A tie gives no Cup.
6. **Exam week.** Outside exam week the O.W.L. desk refuses ("not exam week"). The Prophet announces the sitting
   2 days ahead; for 3 days of every 7 the desk seats you, once. Sit one subject. Results still come at once.
   With work that would pass, an owl reminds you the day before.
7. **Vocation.** Try to commit to a vocation without its O.W.L. (Duelist: DADA; Scholar: Potions; Herbologist:
   Herbology; Magizoologist: Care of Magical Creatures; Wandlore: Charms; Explorer: Transfiguration): refused.
   Earn the grade, commit again: accepted. Try its own mechanic (Wandmaker mends another player's wand; Healer
   heals at range; Curse-Breaker disarms a warded tomb chest; Magizoologist bonds at half the curve).
8. **Hogsmeade.** Find a Hogsmeade (plains or taiga, snowy roofs in the snow; one about every 2000 blocks). Walk
   the high street to the shack. Each shop has a keeper behind its counter: Honeydukes, Three Broomsticks, Hog's
   Head, Zonko's, Scrivenshaft's, the post office.
9. **Owl and Kneazle.** Feed a wild owl rabbit or chicken; feed a Kneazle cod or salmon. Hearts or a bond
   message, then it follows at 70 (owl) / 50 (Kneazle). The owl leaves feathers from 60. Feeding again before
   the cooldown is refused (parrot hurt / cat hiss).
10. **Brooms.** Mount a school broom and a Firebolt. Mount, wind at low and high speed, boost, a light crash into a
    wall and a hard one, dismount, polish: every one is now the mod's own sound. Do the gusts blend or stutter?
11. **Formal duel.** `/wandb magic duel challenge <player>`, they `accept`. Bow, the 3-2-1, then duel; `yield`
    ends it with no incident filed.
12. **Wand tooltip.** Hover a cracked or corrupted wand: a Stability row shows. Cast with it: it hits as weakly as
    the tooltip says.
13. **Killing Curse.** With the Dark Arts module on: a mob between caster and target takes the curse, and a wall
    still stops it.
14. **Fiendfyre.** Cast it near a Horcrux: the fire roams, the caster's control is rolled each second, and the
    Horcrux shatters with its sound. Stand clear.
15. **Amortentia.** Sneak and sniff a bottle: three scents, one of them your house. Right-click another player with a
    bottle to add their hair; whoever drinks it sees hearts toward them, and nobody else does.
16. **Obliviator.** Do magic in front of a villager in a Muggle village: within about a minute an Obliviator
    arrives, witnesses forget, the record stays.
17. **Painful memories.** Lose a companion, or survive a Dementor: a painful memory is recorded and the Patronus is
    harder. A Swooping Evil's sting removes the newest one.

### Results: first live run (2026-12-01, dev ef4b6af4)

How it was run:
- Two real clients (NovA, NovB) and one dedicated server, all on hidden desktops, on fresh worlds with seed 20261201.
- The clients were driven from inside by the dev-only `client/debug/NovemberSmokeProbe` + `NovemberSmokeScript`
  (`WB_NOV_SMOKE=a|b`, `WB_NOV_SMOKE_ONLY=<steps>`).
- There were six runs in total. Runs 1-2 failed on harness bugs and do not count. The verdicts below come from runs
  3-6, and each verdict is the last valid observation of that step.
- Evidence: logs and screenshots in `C:/tmp/wb-lw-alpha/nov_run{3,4,5,6}_logs/` (local only).

Two shortcuts were used throughout, and every verdict assumes them:
- The wand came from `/wandb item wand give` with the bond forced, so the probe never visited Ollivander's.
- The trace was passed by sending back the server's own path, not drawn by hand.

Clients were muted, so nothing here judges how anything sounds. Sound checks only confirm which sound event arrived.

**Preconditions this section did not state.** Two of them blocked the run until fixed:
- On a fresh server, operators cannot use the `/wandb` admin commands. `adminUuids` ships as a closed allow-list
  holding the authors' UUIDs and the Dev account, so testers must add their own UUIDs to it first.
- The Ministry and Dark Arts modules ship **disabled**. Azkaban did too when this was run; it is on since 2026-12-23.
  - Steps 13 and 16 need Ministry on (without it the Trace is off, and the record command says "the Trace is
    disabled").
  - Step 17's Dementor needs Azkaban on; with it off the Dementor is inert.
  - Steps 13 and 14 need Dark Arts on.

| # | Verdict | What was seen |
|---|---|---|
| 1 | PASS, step is stale | The ceremony opens on join. A new player knows no spell, so Lumos cannot be cast until it is learned. The chapter screen opens, the trace passes, and Lumos is cast from the wand. **The step text is out of date** since the textbook remake: Lumos comes from *The Dark Forces*, not from day one and not from Grade 1. The path's first hint sends the player to a Wandmaker's Bench beside a villager. |
| 2 | PASS / **FAIL** | The Sorting screen opens within 1 s, with the Hat's own `sorting_hat_speech` sound, and the house is announced in chat and synced to the client. **The character sheet does not show the house**: nothing under `client/gui/character` reads it (found in code). |
| 3 | PASS | A plain scarf has no house livery while the wearer is unsorted, then takes `house_serpent` after the Sorting. A scarf in Gryffindor colours keeps them on a Slytherin. The crafting itself was skipped: the probe gave the recipe's result directly. Colours were checked through the renderer's livery resolver, not in the pixels. |
| 4 | PASS | A sees B's plain scarf grey, B is sorted (Ravenclaw), and A sees it change without either player relogging. |
| 5 | PASS | A cycle with no points gives no Cup, which is correct. A cycle with points (Slytherin 22, earned by bonding) gives the feast chat line, the toast "Slytherin wins the House Cup", the `house_cup_feast` sound, and a Prophet story. The Prophet prints the standings. Losing points was **not reached**: the Killing Curse on a cow with nobody watching filed no incident, so no -50. |
| 6 | PASS | Outside exam week the desk shows the toast "The examiners are not here…". The Prophet announces "papers will be sat in 3 days" and then "EXAMINATIONS BEGIN TODAY". The sitting opens, and results come at once. The probe handed in an empty paper, so every subject was T and no points were awarded. |
| 7 | PASS, minor defect | Duelist is refused without a DADA O.W.L. ("Cannot Declare · Needs an O.W.L. in Defence Against the Dark Arts at A or better") and accepted with an A. **The toast title shows the raw id `duelist`**: `VocationCommitC2SPayload.java:56` uses the id path instead of `vocation.wizards_and_beasts.duelist.name`. The Wandmaker, Healer, Curse-Breaker and Magizoologist mechanics were **not run**. |
| 8 | PASS | `/locate` found a Hogsmeade 1784 blocks away. Keepers were present for Honeydukes, the Three Broomsticks, the Hog's Head, Zonko's and Scrivenshaft's, plus one more NPC with role `keeper`. The snowy roofs and the walk to the shack were not judged. |
| 9 | PASS | Owl: eats rabbit (`parrot.eat`), a second feed inside the cooldown is refused (`parrot.hurt`), and it follows after 6 feeds. Kneazle: eats cod (`cat.eat`), hisses inside the cooldown, and follows after 10 feeds. Feathers from 60 were not checked. |
| 10 | PARTIAL, **defects** | Mount, `broom_wind_slow`, `broom_boost_school`, `broom_boost_firebolt` and dismount all play the mod's own sounds. Problems: (a) pressing into a wall floods the action bar with "Your broom's bristles are badly frayed" (65-123 times per pass, about 5 a second); (b) not one `broom_crash_minor` or `broom_crash_severe` sound reached the rider in three passes; (c) the speed guard once set a school broom down mid-boost (server measured 6.64 > 1.37 blocks/tick). Polish was not exercised: the broom entity was gone after dismount. Whether the gusts blend or stutter can't be judged with sound muted. |
| 11 | PASS | The challenge works (A is a duelist), B gets "NovA challenges you…", B accepts, both see "Face each other and bow", and the yield gives "NovB wins the duel; NovA yields." Whether an incident was filed was not checked with the Ministry module on. |
| 12 | PASS, step needs a note | The normal tooltip shows "Condition: Sound", and "Condition: Worn" at integrity 0.5. The Stability figure ("-50% power from the wand's condition") is only shown with **Shift held and the Wandlore figures node learned**, and the step does not say so. Diffindo on an iron golem did 5.77 damage with the intact wand and 2.89 with the cracked one: exactly half. |
| 13 | PASS | With Dark Arts and Ministry on: the cow between caster and target died and the sheep behind it lived (`spell_impact_avada`), and a stone wall stops the curse. |
| 14 | NOT PROVEN | The cast fires (`blaze.shoot`, cooldown on the wheel). In 2 runs the locket lying about 6 blocks ahead did not shatter, no `horcrux_shatter` sound played, and no "turned" line appeared. The fire lives 20 s, and the probe moved away after 1.5 s. Needs a look by hand (the Fiendfyre GameTest is also among the known flakes). |
| 15 | PASS | Sniffing gives three scents, one of them "lake water against the glass, and cool green stone" for Slytherin. Then "You drop one of NovB's hairs…" and the tooltip says "Brewed for NovB". The drinker sees hearts over NovB (screenshot) and gets the line "NovB is right there. You could just... talk to them." B's view was hidden behind a Sorting screen the probe had left open, so "nobody else sees them" rests on the code: hearts are sent to the drinker only. |
| 16 | NOT VERIFIED | No Obliviator appeared in 3 attempts. One had the Ministry module off; two had harness casting faults. Rerun by hand with Ministry on. |
| 17 | PASS / not checked | Near death (a 17-point blow that left A on 3 hearts) gives "A memory you would rather not keep."; the Swooping Evil's sting gives "The sting draws a bad memory out, and it is gone." The Dementor (Azkaban on) did no damage in 60 s, so it formed no memory. **The Patronus penalty was not checked**: it is server-only, with no command to read it. |
