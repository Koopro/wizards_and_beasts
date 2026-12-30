# Ministry law as gameplay

> **Status:** Reference · last changed 2026-12-24. Describes the system as designed; where it disagrees with the code, the code wins.

What happens after a wizard breaks the law, as of 2026-10-15. This builds on the evidence-based Trace from
2026-09-17 (KNOWN_ISSUES §5k) and does not replace it. Code lives in `ministry.trace`, `ministry.law`,
`ministry.licence` and `ministry.command`.

## The loop

```
illegal act ─► incident (only if a channel will hear of it, or it is dark enough to stay on the wand)
           ─► reports arrive (Trace, official, Muggle sighting, inquiry) ─► each files EVIDENCE
           ─► evidence ≥ IDENTIFY puts a name to it ─► case ladder: record → warning → investigating → summoned → (time runs out) → Aurors
           ─► unnamed but serious: the Auror Office's board ─► an Auror examines the scene, questions witnesses
           ─► summons answered in Courtroom Ten / surrender / capture (procedural search or a player Auror)
           ─► hearing on the evidence: contest or plead ─► ruling ─► appeal
```

## Fairness rules (all pinned by tests)

| Rule | Where | Test |
|---|---|---|
| A cast is never an offence by itself; only an incident with evidence reaches a hearing | `TraceRules`, `MinistryTrace.file` | `TraceRulesTest`, game test `ministry_trace_nobody_saw_it` |
| Evidence is only ever something the server observed. No command or packet carries evidence content | `Evidence`, `MinistryTrace`, `MinistryCasework` | `CaseworkRulesTest` |
| A dangerous creature in a Muggle's sight is a breach only when the caster brought it (bonded, tamed, ridden, on a lead); a wild one is nobody's | `CastSurvey.answersFor` | game test `ministry_trace_muggles_see_magic` |
| One source, one voice: a witness counts once, residue once | `EvidenceRules.strength` | `EvidenceRulesTest` |
| Players' testimony is capped at 45 and, with nothing the Ministry saw itself, never reaches IDENTIFY (50) | `EvidenceRules` | `EvidenceRulesTest`, game test `ministry_casework_players_alone_cannot_name_anyone` |
| Only a player the server recorded as an eyewitness may testify, once; never about themselves; not if the public despises them | `CaseworkRules.testify` | same |
| Nobody works a case about themselves or one they witnessed; an Auror only adds evidence | `CaseworkRules.take` | `CaseworkRulesTest`, game test `ministry_casework_auror_solves_and_apprehends` |
| Apprehension needs a held case at the Aurors' stage, the suspect within 8 blocks, downed or surrendering | `CaseworkRules.apprehend` | same |
| The graver the charge, the more evidence: 50 / 50 / 60 / 75; appeals +15 | `EvidenceRules.standardFor` | `HearingChoicesTest` |
| An appeal can only help | `AppealRules.review` | `HearingChoicesTest` |
| Aurors are credited for closing a case, never for a conviction; no bounty on cases against players | `MinistryCasework.onCaseClosed` | — |
| Polyjuice cannot frame anyone: an incident records the real caster | `Incident.caster` | — |

## Evidence

| Kind | Weight | Source |
|---|---|---|
| `trace_reading` | 70 | the Trace, on an underage wizard with no adult about |
| `official_report` | 80 | an entity in `ministry_officials` saw it |
| `muggle_account` | 30 | one per Muggle, taken by the inquiry |
| `wizard_testimony` | 30 (all players ≤ 45) | `/wandb ministry testify` |
| `scene_residue` | 35 | an Auror at the scene: `casework examine` or Revelio, within 3 days |
| `residue_trail` | 30 | posted cases: the trail from scene to hideout |
| `witness_interview` | 25 | an Auror sneak-uses a recorded witness |
| `wand_examination` | 100 | the hearing finds it on the wand (last three dark acts) |
| `confession` | 100 | guilty plea (the plea itself is evidence) |

`/wandb ministry dossier` discloses every charge, the evidence on it and the bar it must clear, so the plea is an
informed choice.

## The wizard's choices

| Choice | How | Effect |
|---|---|---|
| Cooperate | go to Courtroom Ten and sit in the chained chair (or `summons answer [contest\|guilty]` there) | answered in person: conduct +3, character reference counts |
| Plead guilty | `… guilty` | conviction regardless of evidence; −25 % fine, half the confiscation; no appeal; conduct +2 |
| Contest / prove innocence | `… contest` | a charge short of its standard is dismissed (`insufficient_evidence`); danger, licensed practice and Hogwarts excuse as before |
| Surrender | `surrender [contest\|guilty]` after the summons lapsed | treated better than capture: no forced confiscation |
| Evade | keep away from the last report | Aurors search the last known spot; after 10 fruitless searches the case goes **cold** until a new report |
| Duel or run | a search that finds you brings Aurors in person (below) | driven off or outrun: one fruitless search; brought down: capture; striking them: `auror_assault` |
| Appeal | `appeal` within `ministryAppealWindowDays` (3) | fee `ministryAppealFeeKnuts` (5 G), refunded if reduced/overturned; overturn withdraws the offence and its heat, forgives or refunds the fine, returns the wand, lifts suspensions |
| Pay | `fine pay` / automatic vault sweep | unchanged |
| Bribe | fence service `bribe_clerk` (Knockturn, trusted contact) | only while INVESTIGATING and nothing dark; caught → `bribery_of_official` (15 G) and an immediate summons. `ministryBribery` |
| Legal alternatives | licence office, Apparition test, Animagus register, surrender contraband at the Ministry | — |

## The summons (2026-12-24)

`CaseRules.decide` never starts at the Aurors' stage. Whatever the charge, the case waits `SUMMONS_TICKS` for an answer. The
letter names the way to the Ministry (`MinistryBuilding.directions`): the telephone box's coordinates and number, or the Floo
address where a world has no box.

- **Answering**: `Courtroom.mayAnswer` lets a summons be answered only inside Courtroom Ten. Sitting down in the chained chair
  opens the charge sheet (`CourtScreen`): each charge, how many Muggles saw it, whether the evidence would carry it, and the
  two pleas. The question stays in the chat for whoever closes the sheet. In a world without the pocket dimension it may be answered anywhere.
- **Not answering**: `FAILED_TO_APPEAR` moves the last known place to wherever the letter found the wizard
  (`OpenCase.seenAt`), so the Aurors come to them. From then on they may give themselves up anywhere.

- **On paper**: the summons, the Aurors' letters and every ruling are letters (`MinistryLetter`, a written book with our own
  envelope), so the way and the deadline can be read again. Giving oneself up and appealing are lines to click in them.

That the Ministry writes by owl is CANON (Chamber of Secrets ch. 2, Order of the Phoenix ch. 2), and so is that the charges are
read out first (Order of the Phoenix ch. 8). A plea of guilty or not guilty is ORIGINAL DESIGN: Harry is only asked questions.

The chained chair and the plum robes are Goblet of Fire's and Order of the Phoenix's (CANON); an owl giving away where it
was delivered is ORIGINAL DESIGN.

## Reputation

| Axis | Kind | Moved by | Read by |
|---|---|---|---|
| Ministry | derived: rank credit − notoriety + conduct × 0.4 | hearings (conduct), appeals won | hearing leniency (`good_standing`), licence office refuses `strong_negative` |
| Public | stored | conviction −2/−5/−10/−25 by verdict, acquittal +2, overturned appeal restores | witness credibility (`strong_negative` is not believed), Auror track's top rank |
| Profession | stored, per profession (resets on a career change) | contracts +2, apprehensions +2, convictions −(×2 for Auror/Hit Wizard/Obliviator), a suspect killed −3 | career promotions (`"type": "standing"` goal) |

Standing re-syncs to the client whenever the Ministry band, rank or conduct moves.

## Licences

New types (appended; wire codec is ordinal): `restricted_magic` (licensed dark practice out of Muggle sight is
not convicted; given to Aurors and Curse-Breakers; office needs E in Defence).
`broom` and `magical_commerce` are no longer issued (2026-12-24): canon knows neither, and nothing asks for them. The
constants stay for the ordinal codec and for scrolls in old saves.
`dangerous_creatures` now has teeth: breeding an XXXX+ beast without it in an official's sight files
`unlicensed_dangerous_creature` (6 G).

**Apparition** never needs the licence to work, only to be lawful. A jump without one (or with a suspended one) files
`unlicensed_apparition` (2 G) when it is noticed: any splinch, a wizard under seventeen, or an official who saw them leave
or arrive. A learner needs that: the test asks for practice. The splinch margin is a quarter tighter without a licence.

**Licence office**: Ministry clerk services `licence_<type>` for every type except Apparition, Animagus, Auror
trainee, broom and commerce. Fee `ministryLicenceFeeKnuts` (`MoneyFlow.LICENCE_FEE`); term `ministryLicenceTermDays` (0 = never
expires, the default). Refused while suspended, with an open case, or to a wizard the Ministry is hunting.

**Brooms** (`ministry.trace.BroomSighting`): flying needs no papers. Every five seconds in the air the rider is looked for
by the same witness survey as a spell (visibility 2 by day, 1 at night, act `broom_flight`), at most one sighting in five
minutes. It is never underage magic, and an invisible rider is not seen. One Muggle is `MODERATE`, four are `SEVERE`.

**Suspensions** are on the Ministry record (`PlayerMinistryRecord.suspensions`), not the scroll, so they hold
whatever copy is carried — the Apparition flag included. Dark convictions suspend restricted magic and Auror
training; any confiscation suspends Apparition; an Azkaban referral suspends four.

## The Aurors who come

A search that finds a wizard (not in creative or spectator) sends a squad instead of a verdict (`AurorSquads`). The
wanted level sets how many and which kinds may come (`min_wanted` in `wizard_npcs/`), a lapsed summons adds one, four
at most. They Apparate in 7 to 12 blocks away and wait three seconds.

- **Surrender**: use an empty hand on one of them. The case is answered as contested.
- **Arrest**: stunned, petrified or badly hurt with an Auror within 5 blocks for three seconds. Their spells never kill.
- **Away**: 48 blocks from all of them, two minutes, another dimension, or all of them driven off (a beaten Auror
  Disapparates). The search counts as fruitless and the case stays open.

Squads are not saved; the case is, and sends them out again. Everything after the arrest is `MinistryTrace.arrest`.

## Player Aurors

Anyone with the Auror profession or Ministry rank ≥ Auror (`ministryPlayerAurors`). `/wandb ministry casework`:
board, take (hold 3 days, 3 at once), drop, examine, interview, apprehend. Career track `career_tracks/auror.json`
pays in experience for evidence, interviews, identifications, apprehensions and closed cases; reaching `auror`
writes `MinistryRank.AUROR` on the record (`ministry_rank` on a career rank).

**Posted cases** (`ministry_cases/*.json`, `ministryNpcCases`): when an Auror reads the board and fewer than three
are posted, the Office posts one near a village 200–600 blocks away. Examine the scene (bearing and distance to
the hideout), follow the trail, or ask villagers nearby; once identified the culprit is waiting at the hideout,
glowing. The culprit is a `dark_wizard` of the template's `variant`, with the `escort` it lists, and duels back. A blow that would bring them down from the Auror holding the case takes them alive (bounty,
`MoneyFlow.MINISTRY_BOUNTY`); a stunned culprit within 8 blocks is taken; a dead one fails the case.

## Admin

- Ministry → **Cases** tab and `/wandb admin ministry cases`: every case, unsolved incident and posted case with
  stage, holder, strength against the bar, and every item of evidence with its source.
- Player → Ministry facet: conduct, suspensions, case number/stage/holder, each incident's evidence, last ruling
  and appeal. Actions **Close case** (no hearing, nothing filed) and **Lift suspensions**; the rollback snapshot
  now covers the dossier.
- Settings: appeal window and fee, licence fee and term, player Aurors, posted cases,
  bribery.
- Operator commands: `/wandb ministry dossier <player>`, `casework post <template>`.

## Sentences (2026-12-23)

`azkaban/prison`: `AzkabanSentences` does it, `SentenceRules` holds every number, `PrisonerState` is the player's
attachment, `AzkabanSite` reads the cells from the drawing. `MinistryTrace.impose` begins a sentence on `AZKABAN_REFERRAL`.

| Phase | What happens |
|---|---|
| `TAKEN` | Three seconds of darkness while the island loads |
| `CELL` | The only phase in which `sentenceTicks` runs, and only online. Belongings are stored whole. Eight strokes on the cauldron, the bunk or the bars take 45 s off. 75 strokes on the door open it; a Dementor within 8 blocks hears it. The first stroke near one only warns (the bar above says so too); scraping on for more than 1.25 s costs half the work and 30 s more. A letter in the cell says how the days are served |
| `LOOSE` | Out of the cell. The gate is sealed for five minutes. A Dementor feels the prisoner from 14 blocks, 5 creeping, 3 as an animal; its Kiss brings them back (+3 min). Death does too A Dementor that does not feel the prisoner (creeping, or as an animal) only chills them: `DementorEntity.passedOver` |
| `ESCAPED` | More than 72 blocks from the shaft: `azkaban_breakout` filed, `fugitive` set, a case at `AURORS_ASSIGNED` without incidents. Arrest or surrender leads back to a cell without a trial (+6 or +3 min) |

A pardon, a successful appeal, or switching off a module or `azkabanSentenceMinutes` frees prisoners with their belongings.
Nobody in custody can Apparate, break or place blocks.

Lore (harrypotter.fandom.com/wiki/Azkaban): life for an Unforgivable is Goblet of Fire's (CANON), as is a wizard's
mind failing the Dementors; Sirius Black slipping out as a dog is Prisoner of Azkaban's (CANON). Handing in wands at the
gate is Hogwarts Mystery's (OFFICIAL SUPPLEMENTARY). The lengths, the chores, the sealed gate against the prisoner and
the sailors' passage are ORIGINAL DESIGN.

## Not done

- Dark wizards do not spawn by themselves: only posted cases and the spawn egg bring them.
- No GUI for casework or the dossier; both are chat with clickable buttons.
- Credit for closing a case is given only if the Auror is online when it closes.
- Ministry clerks are not `ministry_officials`, so officials are still only goblin tellers.
