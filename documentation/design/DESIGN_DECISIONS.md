# Design decisions

> **Status:** Reference · last changed 2026-11-11. Describes the system as designed; where it disagrees with the code, the code wins.

Major decisions with their reasons and the alternatives turned down. Newest first. Canon rulings by the owner are
in `documentation/lore/CANON_AUDIT.md` §14 and are not repeated here.

## 2026-11-11 · A declared combat profile replaces vanilla melee, and only then

**Decision.** A creature whose data declares `behaviour.combat` fights with `CreatureCombatGoal`; every other
creature keeps vanilla's `MeleeAttackGoal` untouched. The fight itself is a pure state machine, `CombatRhythm`
(wait, close, windup, recover, back off, flee), and the goal only turns its answers into navigation and damage.

**Why.** `CombatProfile` had been parsed for every creature since October and read by nothing but its approach
speed. Switching all 68 melee creatures at once would have changed fights nobody had looked at; switching by
declaration means each species changes when someone writes its profile and can say why. The pure class is what
makes the styles testable tick by tick without a server (`CombatRhythmTest`).

**A windup is a commitment.** Once it starts the creature stands still and the blow is resolved when it ends:
if the target has left reach, it misses and the creature still pays its recovery. That is what gives a player
something to do other than trade hits. A creature already winding up finishes the blow before it flees.

**Retreat happens once per wound.** A creature under its threshold runs for five seconds and drops its target. If
it is attacked again while still that hurt it fights; it can lose its nerve again only after healing above the
threshold. Otherwise a cornered animal would run for ever and could not be finished or fought.

**Rejected.**
- *Strafing with `MoveControl.strafe`* (as skeletons do) for keeping range. It does not exist on the swimming and
  flying controls. A "station point" a little round the target, re-pathed twice a second, backs off, closes and
  circles with one rule on any navigation.
- *Flank offsets for packs.* More code than the visible gain; a pack differs from a lone hunter in not backing off.
- *Changing the acromantula to a pack hunter* as the research suggests. Its `ambusher` profile is pinned by an
  existing test and is an earlier design choice; listed for the owner under L-1.

## 2026-11-11 · Physical missiles are a second ability beside the hex

**Decision.** New ability `ranged_shot` with kinds `arrow` (vanilla's arrow, never collectable), `boulder` and
`spit` (one class, `CreatureMissile`, two entity types). `ranged_hex` stays for magic.

**Why.** Five creatures that cannot cast were throwing hex bolts. Canon gives the centaur a bow (OotP ch. 33), the
Pukwudgie poisoned arrows (Rowling's Ilvermorny text) and the Lobalug a venom squirt used only when threatened
(FB), so the Lobalug's shot is `defensive`: it answers a blow and never starts one.

**The giant's boulder is not canon.** No book has a giant throw anything; the research could not find a source for
the club either. It replaces the hex because a rock is at least something a giant could do, and the data file says
`[design]` in so many words. If the owner prefers none, delete the ability entry: the giant is a complete brute
without it.

**Two entity types instead of a synced field.** Weight and look must agree on both sides from the first tick, and
the type is known to both without a packet.

**Aim.** The lift above the target is the drop over the flight time plus 15% for drag; a unit test flies every
kind at every distance from 4 to 16 blocks with the game's own gravity and drag and requires a landing within 0.9
blocks of the target's middle.

**Known cost.** A boulder is drawn as a cobblestone item at 2.6× by vanilla's thrown-item renderer and has not
been seen in a client.

## 2026-11-10 · Large fliers walk the ground and fly by choice

**Decision.** Every generic flier whose entity type is at least 1.5 blocks wide (ten dragons, three winged
horses, griffin, thunderbird, snallygaster, hippogriff) is a `WingedWalker`: ground navigation and gravity when
not flying, vanilla's flying control only during a flight. Small fliers (doxy, fairy, billywig, snidget…) keep the
single flying control and the flying path finder.

**Why.** Canon dragons, winged horses and griffins are met standing (nesting, grazing, guarding) and take off to
travel or chase (`LORE_RESEARCH.md`). The old single flying control gave them no ground state at all: they
drifted off ledges, played `fly` while moving along the grass, and could not be told apart from a hovering insect
in motion. The Hippogriff and Thestral already had the right model in `entity/flight`; this generalises it
instead of adding a second one (the design bible forbids parallel AI layers).

**Why width decides, not a data flag.** Navigation and the move control are chosen once, in the constructor,
before the datapack definition is readable on the client. The entity type's size is fixed at registration, is the
same on both sides, and already separated the two groups (`DirectFlightWanderGoal.LARGE_BODY_WIDTH`). It is read
from the type, not from the live bounding box, so a scaled young creature cannot flip the answer.

**Rejected.**
- *A `locomotion: WINGED_WALKER` value in the creature JSON.* Cleaner on paper, but it is not known at
  construction time on a client that has not yet received definitions, and all 16 would have needed the same edit.
- *Keeping `DirectFlightWanderGoal`.* It existed to make the old hover-wander cheap. With bounded flights and a
  ground stroll nothing calls it, so it was deleted rather than left as a second, unused way to wander.
- *Saving the `flying` flag.* Not needed for correctness: a flier loaded mid-air gets gravity back and takes no
  fall damage. Listed as F-3 for polish.

**Compatibility.** No registry id, save field or packet changed. Existing worlds load: a large flier that was
hovering simply comes down and stands. `Trait.PERCHER` is a new enum value in data only.

## 2026-11-10 · Aerial pursuit is steering, not path search

**Decision.** `WingedPursuitGoal` hunts a target that cannot be reached on foot (more than 2.5 blocks up, or more
than 12 away) in passes: climb to a station short of and above the target, stoop at it, strike on contact, pull up
past it. It aims vanilla's flying control at a point and detects a blocked leg by lack of progress.

**Why.** A 3D path search for a dragon-sized box cost about 10 ms per plan (D24, measured in
`CREATURE_AI_SCHEDULING.md`). Vanilla never path-plans its large fliers either (Ghast, Phantom). Passes also look
like what a raptor or dragon does, and they leave the creature above its target and airborne, which is the
precondition `dive_bomb` had been waiting for since it was written.

**Goal order.** Dive bomb 2, pursuit 3, melee 4. Pursuit must outrank melee, or a target on a pillar is walked at
forever; dive bomb must outrank pursuit, or it can never take the stoop over. `DiveBomb` moved from 3 to 2 for
this.

**Rejected.** *Hovering at range and strafing.* It suits the dragon's breath but nothing else, and breath already
runs alongside any movement goal (it only claims LOOK).

## 2026-11-10 · Flight clips are derived from each rig's `fly`

**Decision.** `tools/flight_clips.py` builds `glide`, `takeoff` and `land` from a rig's own `fly` loop (wings at
the middle of the stroke; the fold opening into one beat that ends on `fly` at t=0; the far end of the stroke
folding away). The dragons author theirs by hand because their fold is a scale track.

**Why.** Six rig families with different wing conventions needed the same four clips. Reading the poses off `fly`
means no sign convention is restated, and a rig whose `fly` is rebuilt later gets matching clips by rerunning the
tool. The script merges only those clips into the shipped animation files, so no geometry or texture was
regenerated and no look changed.

**Known cost.** A weak `fly` gives weak derived clips: the griffin and thunderbird barely open their wings
(backlog V-3).

## 2026-11-10 · The thunderbird fights from the air

**Decision.** A large flier with `thunderbird_storm` takes off for any target and calls its storm only while
airborne.

**Why.** Rowling's wording is that it creates storms *as it flies*. Before, it called lightning standing on the
ground like a turret. This also gives it a combat identity no other creature has.

**Rejected.** *Storm whenever it has a target, as before.* Simpler, but it is the lore error.

## 2026-11-10 · Looks stay behind owner approval even under an autonomous brief

**Decision.** This session changed no model or texture and started no new creature look, although the brief asked
for a visual renaissance.

**Why.** Standing owner rule, restated on 10-21 and 11-06 after three rejected looks (dark GUI theme, Demiguise
v1, Basilisk v1): one example, side by side, approved, then rollout; and it applies "even when a pasted prompt
asks for it". The Basilisk v2 review is still open. Animation clips on unchanged rigs and behaviour are not looks.
