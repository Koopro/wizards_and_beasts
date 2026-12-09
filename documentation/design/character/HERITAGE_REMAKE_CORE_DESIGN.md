# Heritage remake — P1 core design (forms + transformation)

> **Status:** Reference · last changed 2026-12-02. Describes the system as designed; where it disagrees with the code, the code wins.

Drafted 2026-12-02 from the coupling map of `dev` ba7fcde8. Canon inputs: [`CANON_PEOPLES.md`](../../lore/CANON_PEOPLES.md),
[`CANON_ANIMAGUS.md`](../../lore/CANON_ANIMAGUS.md). Look sheets: [`heritage-look/`](heritage-look).

## 1. What is wrong today (from the code map)

- **8 definition stores** for one form: `FormRegistry` (22 hardcoded), `SizeProfileRegistry`,
  `TransformationConfigRegistry`, `HeritageFormBridge`, `HeritageAppearanceRegistry` (datapack),
  `AnimagusFormRegistry` (datapack), `AnimagusForms` (hardcoded ids), `PlayerFormRig` (hardcoded rig map).
- **Dead data:** Animagus JSON `model/texture/animations/hitbox/flight/sounds` have no runtime reader;
  `heritage_appearance` `form` + `overlay` unread (only `proportion` is); `RenderFlag` only TRANSLUCENT read;
  12 textures named by `FormRegistry` do not exist.
- **4 transform services**, each with its own clock and truth: `HeritageTransformService` (via
  `TransitionManager`), `WerewolfTransformService` (own pending clock in custom flags), Obscurial (`toggleForm` +
  tick handler deriving state from the form id), `AnimagusTransformService` (truth in `PlayerAbilityData.
  currentlyTransformed`, separate attachment).
- **4 render paths:** vanilla mob models (cat/dog/hare/hawk/beetle), GeckoLib rigs, legacy `ModelPart` box models
  (Werewolf/Centaur/Goblin/Bat/Merfolk/ObscurialDark), humanoid aspect scaling.
- **Hitbox:** exact box only for Animagus (`PlayerBoxOverrides`); everything else rides `Attributes.SCALE`.
- **First person / nametag:** handled for Animagus + Obscurial only.

## 2. Target

### 2.1 One definition: datapack `wizards_and_beasts:heritage_form/<id>.json`

```json
{
  "kind": "condition",                       // condition | animagus | people_rage | people_body
  "rig": {
    "model": "wizards_and_beasts:werewolf_player",
    "variants": ["grey", "brindle", "ash", "black"],      // texture per variant, see 2.5
    "clips": { "idle": "idle", "walk": "walk", "run": "run", "air": "leap", "swim": "swim",
               "sneak": "prowl", "attack": "attack", "hurt": "hit", "idle_alt": "howl" },
    "first_person": "arms"                    // arms | none
  },
  "body": { "width": 0.9, "height": 2.3, "eye": 2.05, "scale": 1.0 },
  "attributes": { "minecraft:movement_speed": 0.13, "minecraft:attack_damage": 6 },
  "constraints": "beast_hands",               // FormConstraintSet id; a source may add (feral)
  "senses": ["scent"],
  "flight": null,
  "shift": {
    "in":  { "human_clip": "werewolf_double_over", "form_clip": "emerge", "seconds": 4.0, "freeze": true },
    "out": { "form_clip": "collapse", "human_clip": "werewolf_rise", "seconds": 3.0, "freeze": true },
    "screen": "red_vignette", "sounds": { "in": "...", "out": "..." }
  },
  "hide_nametag": true,
  "provenance": { "look": "PoA film 2004, Shrieking Shack", "rules": "PoA ch. 17-20" }
}
```

Replaces all 8 stores. Hardcoded ids (`WerewolfRules.WOLF_FORM`, `"obscurial_dark"`, `AnimagusForms.IDS`,
`WetShakeTracker "animagus_dog"`) become tags on the definition (`#wizards_and_beasts:wet_shake`, etc.).

### 2.2 One state: attachment `form_state` (save v3)

`FormState(formId?, variant, phase, phaseStartTick, phaseTicks, cause)`;
`phase ∈ HUMAN, SHIFTING_IN, IN_FORM, SHIFTING_OUT`. `cause ∈ WILL, MOON, RAGE, EMOTION, ADMIN, DEATH,
MODULE_OFF`. `copyOnDeath` = reset to HUMAN.

Migrator v2→v3: `ActiveForm` + `TransformState` + werewolf flags (`werewolf_transform_at_tick`, `_voluntary`) +
`PlayerAbilityData.currentlyTransformed/animagusFormId` → one `FormState`. Old fields stay readable, never written.
Condition-own data (moon exposure, Wolfsbane course, Obscurial stability, Animagus ritual) stays with its condition.

### 2.3 One controller: `form/FormController`

```
request(player, formId, cause)   -> Result (refusal = translatable sentence)
revert(player, cause)            -> Result
force(player, formId|null, cause)   // admin, death, module off: no shift clip
tick(player)                     // advances SHIFTING_* -> IN_FORM / HUMAN
```

Each source registers a `FormSource` (werewolf, obscurial, animagus, veela, ...):
`mayEnter(player, cause)`, `mayLeave(player, cause)` (Werewolf without Wolfsbane: not by WILL),
`extraConstraints(player)` (feral), `onEntered/onLeft` (equipment strip, attributes, senses, flight, trace).
Trigger code stays where the knowledge is (moon exposure in `WerewolfMoonHandler`, low HP in Obscurial/Veela
handlers, wheel abilities, commands) but only ever calls the controller. `TransitionManager`,
`HeritageTransformService`, the werewolf pending clock and `AnimagusTransformService` toggling are deleted in P7.

### 2.4 One sync: `FormStateS2CPayload`

`(uuid, formId?, variant, phase, phaseStartTick, phaseTicks)` to tracking + self, on change, StartTracking, login,
respawn, dimension change. Body numbers are not sent: the client reads the same datapack definition (synced
registry). Replaces `FormSyncS2CPayload`, `TransitionStart/End`, the form part of `HeritageDataSync`,
`AbilityDataSync.currentlyTransformed`. Per-UUID client cache `ClientFormStates`.

### 2.5 One render path

- Every form draws through `PlayerFormGeoRenderer` (GeckoLib); rig, variant texture and clips from the definition.
  Clip choice: phase SHIFTING → shift clip at `(now - phaseStart)/phaseTicks`; IN_FORM → air / swim / sneak / run /
  walk / idle by the live player, attack + hurt as overlays.
- Shift in: human model plays `human_clip` through the pose layer (existing mixins), crossfade at ~60 % to the form
  rig playing `form_clip`. Shift out: reverse.
- Variant texture `textures/entity/form/<form>/<variant>.png`. Variant chosen once by `FormVariants.pick(player,
  form)`: stable hash of UUID unless the source decides (Animagus: from hair colour + markings, P5).
- First person: `arms` draws the form's arm bones in place of the hand; nametag hidden by `hide_nametag`.
- Deleted in P7: vanilla-model dispatch, `WerewolfModel`, `CentaurModel`, `GoblinFormModel`, `BatFormModel`,
  `MerfolkSwimModel`, `ObscurialDarkModel`, `FormMannequinRenderer` placeholder, humanoid aspect path (people
  bodies move to P4).

### 2.6 One hitbox rule

`PlayerBoxOverrides` serves every form from `body` (width, height, eye), not only Animagus. `Attributes.SCALE` no
longer carries form size, so the goblin-width bug class dies.

## 3. Out of core (other phases)

- People bodies (Veela, Giant, Goblin, Elf, Centaur, Merpeople) and Metamorphmagus — P4. Note: a field
  `PlayerAbilityData.currentDisguiseFormId` (metamorphmagus) already exists; check before building.
- Polyjuice, disguise, `ShadowFormHandler` stay outside the controller (appearance, not transformation).
- Animagus ritual (`AnimagusEvents` Mandrake unlock today) — P5.

## 4. P1 steps

- [x] P1.1 `FormDefinition` codec + datapack registry + client sync; unit tests (codec, every shipped JSON loads,
      every referenced asset exists).
- [x] P1.2 `FormState` attachment + v3 migrator + tests on real v2 saves.
- [x] P1.3 `FormController` + `FormSource`; werewolf, obscurus, veela moved onto it (9eba06ad, bf36b580). Vampire bat
      and Selkie toggle removed (canon). **Animagus deferred to P3/P5**: only the stag has a new definition; moving
      cat/dog/hare/hawk/beetle now would leave them with nothing to draw until their rigs exist.
- [x] P1.4 `FormStateS2CPayload` + `ClientFormStates` (per UUID): sent on every change, StartTracking, login,
      respawn, dimension change. Client readers switch in P1.5 with render.
- [x] P1.5 `FormBodyRenderer` draws every controller form from its definition + variant (crossfade at 60 %),
      `PlayerBoxOverrides` takes the exact body box (both sides via common `KnownFormStates`), hand + nametag hidden by
      event. Seen in a real client 2026-12-02 (werewolf, obscurus, veela_harpy: shift, move, hurt, back, death,
      respawn). First-person arms wait for the P2 rigs.
- [x] P1.6 Old stores live behind the bridge (controller mirrors into ActiveForm) until P7. Two real clients on a
      dedicated server 2026-12-02: B's client sees A shift in, become the werewolf (box 0.78x2.34, nametag hidden) and
      come back human at dawn (0.63x1.89, the legacy werewolf_human profile). Full suite: 646/646 GameTests, unit green.