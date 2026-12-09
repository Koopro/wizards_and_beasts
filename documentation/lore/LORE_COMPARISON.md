# Lore comparison

> **Status:** Reference · last changed 2026-11-11. Research record. Check the cited sources before treating a claim as canon.

Revision 2026-11-11. What the game does, set against what `LORE_RESEARCH.md` found, one subject per row. This page
covers **how creatures fight** (the subject researched with sources this session). Looks, spells, objects and
places are compared in the older audits (`documentation/design/creatures/BEAST_RENAISSANCE.md` §3, `SPELL_CANON_AUDIT.md`,
`CANON_AUDIT.md`); they are not re-compared here and that work is still owed (backlog L-2).

Tags: **[canon]** book or textbook · **[ext]** Rowling's Pottermore / Wizarding World writing · **[film]** ·
**[game]** · **[design]** our own choice. "Before" is the state at commit 24626af9. "Now" is the working tree after
this session, and names how it was checked: **unit**, **GameTest**, or **data only** (profile written, no scenario
of its own; the shared goal is tested through troll, dugbog, centaur and giant).

## Fighting style

| Creature | Reference | Before | Now | Still off |
|---|---|---|---|---|
| Troll | Slow and stupid; a club [canon PS10]. Boulder throw [game]. | Vanilla melee: walks in, hits on a timer, no warning. | Brute: stops, raises its club for 16 ticks, strikes; a target that steps away is missed; 24 ticks of recovery. **GameTest ×2, seen in a client.** | Levitating its club onto its head [canon] not built. River / forest / mountain kinds not told apart. |
| Giant | Fists and stamping [canon DH]. Nothing thrown in any book. Not in the FB textbook. | Vanilla melee plus a **hex bolt** (a giant cannot cast). | Brute with an 18-tick windup; the hex is gone, replaced by a thrown boulder at 5–18 blocks, thrown on the way in. **GameTest, seen in a client.** | The boulder is **[design]**, labelled so in the data. Giants turning on each other [canon OP20] not built. |
| Centaur | Bows and arrows, a warning shot first, never harms foals [canon OP33]. | Vanilla melee plus a hex bolt. | Skirmisher: holds about ten blocks, circles, looses real arrows, kicks only if closed with. **GameTest, seen in a client.** | No warning shot. No bow in the model and no draw clip (`attack` stands in). Sparing the young not built. |
| Pukwudgie | Hunts with poisoned arrows [ext, Ilvermorny]; weak hand to hand. | Vanilla melee plus a poison hex bolt. | Skirmisher at eight blocks, poisoned arrows, runs under 40% health. **Data only.** | No bow in the model. Life-debt [ext] not built. |
| Lobalug | Squirts venom when threatened; never attacks [canon FB]. | Poison to whoever touches it (`thorns`). | Also spits venom at whoever strikes it; still never starts a fight. **GameTest.** | Merpeople using it as a weapon [canon FB] not built. |
| Dugbog | Looks like dead wood; wounds the ankles of passers-by [canon FB]. | Vanilla melee; walked at its target from 20 blocks. | Ambusher: lies still until the target is within 2.5 blocks, it is struck, or five seconds pass; lunges; glides off under 35% health. **GameTest.** | Ankle wound as a slowing effect is not separate from its poison. Mandrake as bait [design from canon diet] not built. |
| Nundu | Moves silently despite its size; breath of disease [canon FB]. | Vanilla melee plus pestilence. | Ambusher: waits to six blocks, then commits fast with a short windup. **Data only.** | "A hundred wizards" scaling not built. |
| Acromantula | Swarms, carries prey off [canon CS15]; venom [canon]. | Declared `ambusher` in data, **ignored by the code**. | The declared profile is now what it fights with (waits, lunges, runs under 20%). **Unit** (rhythm) only. | Canon says pack hunter; left as declared because a test pins it. Owner call (L-1). |
| Wampus cat | Fast enough to outrun arrows; hypnotic gaze, "reputed" [canon FB 2017]. | Vanilla melee. | Harrier: lunges, bites, pulls back to six blocks, returns. **Seen in a client.** | Gaze not built. |
| Manticore | The sting kills; skin repels almost all charms [canon FB]. | Vanilla melee, poison, spell resistance. | Harrier with a shown sting. **Data only.** | Sting is poison, not near-instant death. |
| Graphorn / Erumpent | Horns; hide repels most spells; Erumpent only when sorely provoked, horn fluid explodes [canon FB]. | Vanilla melee with `CHARGE`. | Brute with a long windup and long recovery (a charge that can be sidestepped). **Data only.** | No lowering-the-head clip. |
| Red Cap | Bludgeons the lone at night; any charm drives it off [canon FB, PA8]. | Vanilla melee. | Ambusher that runs under half health. **Data only.** | A spell cast within ten blocks drives it off (11-11, GameTest). |
| Quintaped | Hunts humans [canon FB]. | Vanilla melee. | Pack hunter: cautious alone, relentless beside others of its kind. **Unit** only. | Pack reading is [design]. |
| Werewolf | Relentless at the full moon; seeks humans, ignores animals [canon, ext]. | Vanilla melee. | Brute, short windup, no pause, never retreats. **Data only.** | Ignoring animals not checked. |
| Rougarou, Hodag, Yeti, Chimaera, Kneazle, Crup | Thin canon on how they fight (see research). | Vanilla melee. | Profiles written and labelled [design] in each file. **Data only.** | Yeti's fear of fire [canon FB] built 11-11 (GameTest). Chimaera fire breath is myth only and is still in the data. |
| Merpeople | Spears [canon GF26]; tridents are film only. | Hex bolt of bubbles. | **Unchanged.** | Needs a thrown spear (a fourth missile kind with its own renderer). Backlog C-3. |
| Fire crab | Shoots flame from its rear when attacked [canon FB]. | `flame_burst`. | Unchanged; direction of the flame not checked. | Backlog C-4. |
| Erkling | Cackle lures children; one blow to the head kills [canon FB]. Darts unverified. | Melee with a dread aura. | Unchanged. | Lure not built. |

## What the comparison found beyond single creatures

1. **A declared combat profile did nothing.** `CombatProfile` was parsed for every creature and read by no goal
   except for its approach speed. One creature (acromantula) declared one. Fixed: `CreatureCombatGoal`.
2. **Five creatures that cannot cast threw hex bolts** (centaur, giant, pukwudgie, merperson, snallygaster). The
   first three are fixed; merperson and snallygaster are open. The sixth user of `ranged_hex`, the Obscurus, is
   magic itself and keeps its bolt.
3. **Prey and intruders were bitten by a second path** (`EcologyGoal`, its own timer, no windup). Fixed in the
   second pass: that bite now uses the profile's windup, miss and recovery. My first note here said players are
   never affected; that was wrong, an intruding player is bitten by this path too.
4. **The windup is the attack clip itself.** First built as "stop and play the threat call", which a client
   showed to be nearly invisible, with the club rising after the hit. Now the attack clip starts with the windup,
   so the raise is the warning and the swing lands with the damage. Seen on troll, giant and wampus cat.
5. **Seen in a client (second pass):** troll, giant, centaur, wampus cat. Four defects no server test had caught
   were found and fixed; see `CHANGELOG_AUTONOMOUS.md`.
6. **Seen in a client (third pass):** thirteen more fight as designed; yeti, werewolf and dugbog could not be
   judged (camouflage, daylight). Rows above that still say "Data only" for nundu, pukwudgie, graphorn, erumpent,
   manticore, quintaped, red cap, rougarou, hodag, chimaera, kneazle and crup are now "seen in a client, stills".
