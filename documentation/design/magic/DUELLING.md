# Duelling

> **Status:** Live · last changed 2027-01-01.

How wizards fight one another: what a spell does to somebody who can answer it, how duelling NPCs decide, and what comes
from the books. Code: `spell/control`, `spell/protego`, `entity/wizard`, `duel`.

## The rules

| Rule | Where | Basis |
|---|---|---|
| A Shield Charm raised at the last moment (8 ticks) sends the spell back to whoever cast it. An older one only blocks. | `ProtegoRules.turnsBack`, `ProtegoShieldEntity.sendBack` | That shields send spells back is **canon**: Harry's Stunner comes back from Bellatrix (*Order of the Phoenix* ch. 36). The timing is **original design**, close to how film duels and *Hogwarts Legacy* play. |
| After a stun or bind, the next one within twelve seconds holds for half as long, later ones for a quarter. Hexes that slow or silence are counted apart. Players and duelling wizards only. | `ControlFatigueRules` | **Original design**, for fairness. |
| The heavier the spell, the longer the wand is up: 9, 12 or 18 ticks, with the spell's colour at the tip. | `DuelTactics.windup`, `CastChargeMotes` | **Interpretation.** Nonverbal magic gives "a split-second advantage" because a spoken spell is announced (*Half-Blood Prince* ch. 9). |
| Finite Incantatem takes off one's own jinx while sneaking, even with an opponent in front of the wand. | `SpellCastTargetedHandler` | The counter-spell is **canon**; the gesture is ours. |
| A formal duel is offered and taken with a bow: face the other, both wands in hand, and sneak for 15 ticks. Only a duelist can offer one. `/wandb magic duel` still works. | `duel/DuelBow` | The bow is **canon** (*Chamber of Secrets* ch. 11); the gesture is ours. |

## How a duelling NPC decides

The weights in `data/wizards_and_beasts/wizard_npcs/` stay the character of a kind. `DuelTactics.worth` multiplies them by what
the moment asks for: force against a shield, Expelliarmus or a Stunner against a raised wand, a shove against somebody too near, and
no second Stunner for somebody who has only just got up.

`manner.style` says how a kind carries a duel, `manner.wits` (0 to 1) how likely it is to answer a hex with Finite, wake a stunned
friend with Rennervate, or step out of a bolt's way.

| Style | What it does |
|---|---|
| `duellist` | keeps the usual distance and circles |
| `pressing` | comes close and does not let go |
| `warding` | shields as soon as the opponent's wand goes up, wide enough for a friend beside them |
| `lurking` | stays far off and steps behind something after each spell |

Friends do not raise their wands at the same target within 16 ticks of each other. A spell that strikes a wizard with the wand up
takes the spell from them. An Auror leads away an outlaw who went down twice in short order, unless another of their side still stands
within 16 blocks or a player holds the case.

## Measured (2027-01-01)

120 seconds for each fight, a wizard who keeps moving sideways. "Stunned" is the share of the fight.

| Against | Stunned before | now | Time on their feet between stuns before | now |
|---|---|---|---|---|
| three Snatchers | 65 % | 28 % | 2.4 s | 5.4 s |
| two Aurors | 57 % | 28 % | 2.7 s | 5.9 s |
| one Auror veteran | 38 % | 17 % | 7.6 s | 10.0 s |

Sixteen fights each between NPCs (Aurors : Dark wizards, the rest drawn after five minutes):

| Pair | Before | Now |
|---|---|---|
| Auror, masked Death Eater | 0 : 16 | 6 : 9 |
| recruit, recruit | 1 : 13 | 6 : 8 |
| Auror veteran, Death Eater leader | 0 : 16 | 9 : 4 |
| Auror recruit, Death Eater leader | 0 : 16 | 0 : 16 |
| Auror veteran, Dark recruit | 0 : 0 | 16 : 0 |

Twenty duellists at once cost the server about 1.4 ms a tick more than before (5.1 to 6.4 ms in a software-rendered client).

## Left as it is

- Shields absorb the Cruciatus Curse here; the books say nothing blocks an Unforgivable. Decided earlier, see
  [KNOWN_ISSUES](../../KNOWN_ISSUES.md).

## Sources

- Shield Charm: <https://harrypotter.fandom.com/wiki/Shield_Charm>
- Stunning Spell: <https://harrypotter.fandom.com/wiki/Stunning_Spell>
- Reviving Spell: <https://harrypotter.fandom.com/wiki/Reviving_Spell>
- General Counter-Spell: <https://harrypotter.fandom.com/wiki/General_Counter-Spell>
- Nonverbal spells: <https://harrypotter.fandom.com/wiki/Nonverbal_spell>
- Duelling: <https://harrypotter.fandom.com/wiki/Duelling>
- Battle of the Department of Mysteries (Sirius ducks and blocks Bellatrix's spells):
  <https://harrypotter.fandom.com/wiki/Battle_of_the_Department_of_Mysteries>
