# Polyjuice appearance & colour inheritance — investigation (2026-12-05)

> **Status:** Snapshot · last changed 2026-12-05. Records what was true when it was written; check the code before acting on it.

Read-only investigation on `dev` @ `2ed29664` (= `origin/dev`, clean tree). No production code changed.
Entry point for the next session. Owner order: `tasks/todo.md` item 1 "Polyjuice: the bottle takes the donor's colour".

---

## 0. Summary

"Polyjuice doesn't take the donor's colour" covers **two separate gaps**. Neither one is a missing colour
assignment. In both cases no data path exists.

| # | Gap | Root cause (one line) |
|---|---|---|
| **A** | **The bottle** stays mud-brown after a hair goes in. Canon says the potion froths and changes colour to suit the donor. | The hair sample stores only `uuid + name`. `BrewTintSource` colours by brew id alone. In the GUI, ground, fixed and on_shelf contexts, Polyjuice is drawn from a **static, untinted sprite**. |
| **B** | **The drinker's body** keeps their own build, size and species. Only the Mojang skin and the nameplate change. | `DisguiseRenderHandler` overrides only `AvatarRenderState.skin` and `nameTag`. Every other appearance source is keyed on the **wearer's** UUID. No snapshot of the donor's body exists anywhere (sample, state or payload). |

Recommendation: ship A now, because it touches no form or heritage code. Ship B after `feat/heritage-remake` merges,
because that branch rewrites every form-render file B needs.

---

## 1. Existing implementation

### Pipeline

```
brew_procedures/polyjuice_potion.json  (steps; no donor step: "hair per glass is canon", CS12)
        │ PotEvaluator → bottled BrewItem (BREW_ID=polyjuice_potion, BREW_QUALITY)
        ▼
BrewItem.interactLivingEntity → takeHair()          item/brew/BrewItem.java:146-182
   only target instanceof Player; splits 1 bottle; refuses if already sampled
   PolyjuiceSample.write(bottle, uuid, name)  → DataComponent POLYJUICE_TARGET = "<uuid> <name>"
        │                                             (persistent + networkSynchronized STRING)
        ▼  (or admin: /wandb brew polyjuice sample  → PolyjuiceCommands)
BrewItem.onConsumed → BrewEffectEntry.run(...)      item/brew/BrewItem.java:218-260
   BrewEffect.PolyjuiceDisguise.apply                brew/effect/BrewEffect.java:328-349
   PolyjuiceService.drink(player, id, name, scaleDuration(6000))   polyjuice/PolyjuiceService.java:69-97
     refuses: NO_SAMPLE / ALREADY_DISGUISED / COMPELLED (Veritaserum)
        ▼
DisguiseSystemAPI.apply → set()                     disguise/DisguiseSystemAPI.java:76-87,159-162
   attachment DISGUISE_STATE (ticks, Optional<UUID> targetId, targetName)   registry/ModAttachments.java:467
   DisguiseSyncS2CPayload.broadcast → trackers + self       network/disguise/DisguiseSyncS2CPayload.java
        ▼ client
ClientPayloadHandlers.handleDisguiseSync → ClientDisguiseState (UUID→(targetId,targetName))
DisguiseRenderHandler (render-state modifier on AvatarRenderer)  client/disguise/DisguiseRenderHandler.java:86-111
   state.skin = PlayerInfo skin | fetched profile → SkinManager lookup | DefaultPlayerSkin.get(targetId)
   state.nameTag = targetName (only if vanilla would draw one)
```

### Lifecycle (server: `event/disguise/DisguiseEvents.java`)
- Tick (`PlayerTickEvent.Post`): `DisguiseSystemAPI.tick`. Counts down without rebroadcasting. Warns at 100 ticks. At zero it reverts with ceremony.
- Death clears it. The attachment is not `copyOnDeath`.
- `StartTracking` sends the state to the new viewer. Login, respawn and dimension change send it to the player themselves.
- Client disconnect (`ClientDisguiseLifecycle`) clears the map and the profile and skin caches.

### How the player's look is built today (dev)

| Source | Keyed on | File |
|---|---|---|
| Mojang skin (texture, slim/wide, cape) | `state.skin`, which the **disguise overrides** | vanilla `AvatarRenderer`, `DisguiseRenderHandler` |
| Heritage/condition **form** (goblin, house-elf, centaur are always on; wolf, bat, harpy, merfolk, Animagus on trigger) | **wearer** `ClientFormDataState.get(player.getUUID())` | `client/form/FormRenderStateModifier.java:47-77` |
| Non-HUMANOID form render. **Cancels vanilla submit**, so `state.skin` is never drawn | wearer's `FORM_DATA` | `mixin/client/LivingEntityRendererMixin.java` |
| Size (`state.scale` from the SizeProfile: half-giant 1.6, giant 3.5) | wearer | `FormRenderStateModifier.java:68-75` |
| Heritage proportion (pose-stack scale and bone offsets) | wearer `ClientHeritageIdentityState` | `client/heritage/appearance/HeritageAppearanceRenderState.java:55-84` |
| Heritage overlay (vampire pallor and similar) | put on the render state but **no renderer consumes it** | same |
| Clothing (Curios robes act as a second skin layer and hide the jacket and sleeves) | wearer | `client/equipment/EquipmentRenderStateModifier.java` |
| Tints (Gillyweed, Floo flame), petrify | wearer | `client/gillyweed`, `client/floo`, `client/petrify` |

There is no per-player hair, skin or eye colour system on dev. No `DynamicTexture` or `NativeImage` is used for players.

---

## 2. Root cause, exactly

### A. Bottle colour
1. **No data.** `PolyjuiceSample` (`polyjuice/PolyjuiceSample.java`) is `"<uuid> <name>"`, so nothing on the stack describes the essence.
2. **No tint path.** `BrewTintSource.calculate` (`client/brew/BrewTintSource.java:62-70`) returns `ClientBrewData.brew(brewId).color()`.
   That value is the constant `-8754374` (`0x7A6B3A`, mud) from `data/.../brews/polyjuice_potion.json`. The stack's sample is never read.
3. **Untintable sprite.** `assets/.../items/brew.json` sends `polyjuice_potion` in the `gui/ground/fixed/on_shelf` contexts to
   `models/item/polyjuice_potion.json`. That model is a single `layer0` with **no `tints`**. Even with (1) and (2) fixed,
   the inventory icon could never change colour. Only the hand-held 3D `item/brew` fallback is tinted.
4. **Shared component.** Amortentia reuses `POLYJUICE_TARGET` to mean "aimed at", via `BrewItem.takeHair`. A fix must
   gate the colour on the Polyjuice brew id, or Amortentia bottles would recolour too.

### B. Drinker's body
1. `DisguiseRenderHandler.modify` changes **only** `state.skin` and `state.nameTag`.
2. All W&B body sources in the table above resolve by the wearer's UUID. Consequences:
   - **Goblin, house-elf or centaur drinker.** The heritage form is non-HUMANOID, so `LivingEntityRendererMixin` cancels vanilla
     rendering and draws the form model with the form texture. **The donor's skin is never visible.** Only the nameplate changes.
   - **Half-giant or giant drinker** with a human donor. They keep a 1.6× or 3.5× render scale (`state.scale` plus the heritage proportion).
   - **Human drinker** with a goblin or half-giant donor. They render a human-sized player wearing the donor's *Mojang account skin*. In W&B
     that skin is not the donor's real look: the donor's look is their form and size.
3. **No snapshot of the donor's body.** Sample, state and payload carry only the UUID and name. A client can only know a donor's heritage if
   the donor is online and tracked (`HeritageIdentitySyncS2CPayload`). An offline or far-away donor, which is the main use case, has
   no body to copy.

### Checked and working (no change needed)
- Sync to trackers and to self. Late trackers get the state via `StartTracking`. Rejoin, respawn and dimension change resync.
- Persistence: the attachment codec keeps the state across a restart. Death clears it. Expiry ticks run server-side only.
- **Slim/wide follows the disguise.** On 1.21.11, `EntityRenderDispatcher.getRenderer(S state)` picks the renderer from
  `avatarrenderstate.skin.model()` at submit time. The cape follows `state.skin` too.
- Identity is untouched: UUID, permissions, team, vault and record never read the disguise. `PolyjuiceTest.theStateCarriesNothingThatCouldGrantAnything` guards this.
- The disguise reaches the inventory preview and the Character Sheet figure, because both go through `createRenderState`.

### Smaller defects found
- `DisguiseRenderHandler.PROFILES` caches a **failed** profile fetch for the whole session. One transient Mojang error or rate
  limit leaves that donor on the default skin until the player relogs. A short retry TTL is needed for failures only.
- First-person arms show the drinker's own skin. This is documented as intended. Keep it.
- `OverlayAppearance` has no renderer, so there is nothing to inherit yet. Recheck after heritage-remake.

---

## 3. Lore

| Canon point | Source | Consequence |
|---|---|---|
| Hair is added **per glass**. The potion froths and its colour "varies depending on the person supplying the last ingredient". | CS12 (HP Lexicon); `BREWING_CANON.md` line 111; procedure `_canon` | **A** is canon, not polish. The colour change happens when the hair goes in. |
| Known shades: Goyle khaki "of a bogey" (CS12); Harry clear bright gold (DH4, Compendium); Mafalda Hopkirk heliotrope (DH12, Compendium); Hermione: Goyle's "looked like bogies" (DH4). Crabbe "dark murky brown" is from memory and **unverified**. | Lexicon, Compendium (fan wiki) | The colour reflects the person, not their hair colour. Harry has black hair and a gold potion. |
| Physical form of another person: age, sex, race, scars, missing limbs. "No physical way to tell" the difference. | GF35, HBP3, HBP21 (Lexicon); WW fact file | Copy the **whole body**: skin, build, size. |
| For **human** transformations only. Animal hair causes an incomplete transformation that needs a healer. It cannot change species. | CS12/CS13; WW fact file | A species gate is needed (decision D3). |
| A part-Veela can take it: Fleur becomes a Harry. | DH4 (from memory) | Part-human heritages (Veela, half-giant, merpeople on land, born vampire in human form) should be allowed. |
| Clothes and belongings do not change. The Seven Potters had to change clothes; Harry's glasses were handed out. | DH4 (from memory); potterlex | Keep the drinker's own robes, Curios and armour. |
| The mind, magic and memories stay the drinker's. Crouch Jr kept his own skills. | GF35 | Abilities, inventory, heritage *data*, conditions and progression are **never** copied. |
| Lasts an hour. Doses "can be renewed by continuing to drink". | Lexicon | Today a second dose of the **same** donor is refused. Canon suggests a top-up (decision D5). |

### What is copied

| Layer | Copy? | Note |
|---|---|---|
| Mojang skin, slim/wide, cape | **yes** (already done) | |
| Everyday **body**: heritage default form, size profile, heritage proportion | **yes** (new) | Visual only in v1 |
| Hitbox and reach (SCALE attribute) | owner decision (D2) | Gameplay change. Server-side restore needed. |
| Clothing, armour, Curios, held items | **no** | Canon |
| Drinker's condition forms (wolf, Obscurus, bat) and Animagus | **no**, the drinker's own | Drinker's magic (D4) |
| Donor's conditions (lycanthropy and others) | **never** | Private (Lupin kept his secret). Already never broadcast. |
| Abilities, heritage stats, skills, inventory, identity, UUID | **never** | Security property |

---

## 4. Recommended implementation

### A. Bottle colour (dev now, S–M)
1. **`PolyjuiceSample` becomes a record component.** Fields: `{id, name, essence:int, body:Optional<DisguiseBody>}`.
   - Persistent codec: `Codec.either(legacy STRING, RECORD)`. An old `"<uuid> <name>"` string decodes as `essence=NONE` and `body=empty`.
     Save data and stacks synced from old worlds keep working.
   - StreamCodec: UUID, name (bounded to 64), int, optional body.
   - `read`/`write` keep their signatures, so Amortentia and `PolyjuiceCommands` are unaffected. `write` gains an overload.
2. **`PolyjuiceEssence.colourFor(UUID donor)`.** Pure and deterministic. Uses a hash into a curated palette in which every entry is tagged with a
   canon citation or marked fan extrapolation: gold, khaki, heliotrope, murky brown, plus extrapolated shades. The value is computed on the server at
   `takeHair` and stored, so all clients agree and an offline donor needs no lookup. Base mud is excluded so a sampled bottle
   always reads as changed.
   *Alternative rejected:* sampling the donor's hair pixel, as `AnimagusHairSampler` on heritage-remake does. It runs client-side, so the server would
   need to ask a client. The hair-pixel result also contradicts canon: Harry has black hair and a gold potion.
3. **`BrewTintSource.calculate`.** If the brew id is `POLYJUICE` and the sample has an essence, return the essence colour. Otherwise
   return the brew colour. This gates out Amortentia.
4. **`items/brew.json`.** Change the polyjuice case to `minecraft:condition` with `property: minecraft:has_component`, `component:
   wizards_and_beasts:polyjuice_target`.
   - on_true: a two-layer model with `layer0` = bottle (untinted) and `layer1` = greyscale liquid, using `tints: [constant -1, wizards_and_beasts:brew]`.
   - on_false: the current mud sprite.
   - The new sprites need a **Mojang-style look gate**, with side-by-side screenshots for the owner before rollout (MOJANG_STYLE.md, show-look rule).
5. **`takeHair` moment.** The bottle "froths": a short particle burst tinted with the essence colour, plus a brewing sound. Optional tooltip:
   "a hair of …". Off by default. Ask the owner, because a tooltip makes the donor obvious.

### B. Drinker's body (after heritage-remake merge, M–L)
1. **`DisguiseBody(String heritageId, String variantId)`** in `disguise/`. It holds the donor's *heritage and variant only*, captured at
   `takeHair`, so it is the donor's everyday body when the hair was taken. It **never** includes a condition. Ids are validated against
   `Heritage.byId` / `HeritageVariant.byId` on decode. Unknown ids decode as empty, which falls back to skin-only (today's behaviour).
2. **`DisguiseState`** gains an optional `body` field, written with `optionalFieldOf`. The save format stays backward-compatible.
   Replace the "exactly 3 components" structural test with an **allowlist** test: every component is an int, a UUID, a String or a
   `DisguiseBody`, and `DisguiseBody` holds only strings. The security property is then still asserted.
3. **`DisguiseSyncS2CPayload`** gains `heritageId` and `variantId` strings, each bounded to 32. Empty means skin-only. Add a codec round-trip and bounds test
   in `PacketCodecBoundsTest`.
4. **One client resolver: `client/disguise/DisguiseBodyResolver.effective(UUID wearer)`.** It is pure and unit-tested. It returns either the body to render
   (form id, `SizeProfile`, heritage and variant for the proportion lookup) or null, meaning "use your own".
   Precedence:
   - Not disguised, or disguised without a body: own body.
   - Wearer currently in a **transformed** or Animagus form (`TransformationState.TRANSFORMED` or an `animagus_*` form): own form wins (D4).
   - Otherwise: the donor body from `HeritageFormBridge.getDefaultFormId(donorHeritage, donorVariant, null, NORMAL)`.
5. **Consumers call the resolver. They do not depend on modifier order** (render-state modifiers have no guaranteed cross-class order):
   - `FormRenderStateModifier`: form id, model type, texture and size profile come from the resolver.
   - `HeritageAppearanceRenderState`: heritage and variant for `clientResolve` come from the resolver.
   - heritage-remake `PeopleBodyRenderer` (goblin, elf, centaur rigs keyed on heritage identity): use the resolver. On that branch the size is the
     SCALE attribute, which is server-side. See D2.
   - `SizeLerpTracker` keeps its key on the wearer UUID, so the scale eases into and out of the disguise for free.
6. **Server `PolyjuiceService.drink`:**
   - Species gate (D3): a new `Result.WRONG_KIND` if exactly one side is non-human (goblin, house-elf, centaur or full giant). Same-kind
     pairs are allowed.
   - Top-up (D5): the same `targetId` extends the clock. A different donor is still refused.
7. **Admin `/disguise`:** an online target gets a body snapshot. An offline target gets skin-only (unchanged).

### C. Small fix (any time, S)
- `DisguiseRenderHandler.fetch`: re-ask after about 60 s when a fetch failed. Keep successful results for the session.

### Rendering cost
- One `ConcurrentHashMap` read per player per frame, which already happens, plus one registry lookup when disguised.
- No new layers, no mixin and no textures beyond two item sprites.
- **No new mixin.** The existing `LivingEntityRendererMixin` already reads `FORM_DATA`, so changing what the modifier writes is enough. This follows the Mixin policy (event or render-state first).

---

## 5. Sync changes

| Change | Where | Compat |
|---|---|---|
| Sample record (+essence, +body) | `ModDataComponents.POLYJUICE_TARGET` codec + stream codec | `either` keeps legacy strings. Both ends run the same mod version. |
| `DisguiseState.body` | attachment codec, `optionalFieldOf` | Old saves load as skin-only |
| Payload +2 bounded strings | `DisguiseSyncS2CPayload` | Same-version only (normal for this mod) |
| Hitbox (if D2 = yes) | `SizeSystemAPI` modifier with its own source id, added on apply and removed in `clear()`, on death and on login when not disguised | Must be idempotent on relog |

No countdown is broadcast, and none should be.

---

## 6. Regression test plan

**Existing tests:**
- `src/test/.../polyjuice/PolyjuiceTest.java` (sample codec, state ticks and sentinel, structural security test, component codec, shipped brew)
- `BrewEffectComponentTest`, `ShippedBrewDataTest`, `RecipeKnowledgeTest`
- GameTests `DisguiseTests` (apply/clear, indefinite, timed expiry, overwrite, Polyjuice refuses to stack, resolver)
- `CanonDepthTests` (Revelio unmasks), `BrewSourceTests`, `AmortentiaTests`

### Unit tests (pure, fast)
| Test | Kills mutant |
|---|---|
| Legacy string `"<uuid> Name"` decodes with essence NONE and no body | dropping the `either` branch |
| Record round-trip (NBT/JSON + StreamCodec); malformed input reads as NONE | swapped fields, missing bounds |
| `colourFor` is deterministic, always in the palette, never equal to the base mud colour | `return brew.color()` |
| Tint selection: Polyjuice+sample → essence; Polyjuice no sample → mud; **Amortentia+sample → Amortentia colour** | brew-id gate removed |
| `DisguiseBody` decode of an unknown heritage → empty | missing validation |
| `DisguiseState` old NBT without `body` loads; allowlist structural test | a new identity-bearing field |
| Payload codec: empty body = skin-only; strings over 32 rejected | bound removed |
| Resolver precedence table: no disguise; disguise without body; disguise + body; wearer TRANSFORMED; wearer Animagus; non-HUMANOID donor | `||`↔`&&`, precedence flips |
| Species gate table across 8 heritages (and variants: half vs full giant) | gate inverted, or a half-giant classed as non-human |
| Same-donor top-up extends; different donor refused | top-up removed or applied to every donor |

### GameTests (mock players)
1. **Hair → essence:** `takeHair` from a donor with a committed half-giant heritage. The bottle has essence ≠ mud, and the body snapshot = giant/half.
2. **Successful transformation:** drink → `DisguiseState.body` equals the sample body. Nausea is applied.
3. **Nothing else copied:** the drinker's `HeritageAPI.getPlayerHeritage`, abilities, skill data, inventory, UUID and permission level are unchanged after drinking. The donor is unchanged.
4. **Expiration:** with the duration set to 3 ticks, tick 3 times → body and state cleared. The 100-tick warning fires exactly once.
5. **Simultaneous:** two drinkers with different donors and one donor shared by both. Clocks and bodies are independent, and clearing one leaves the other.
6. **Reconnect:** serialise the attachment, deserialise it and call `resyncSelf`. The state matches, and the remaining ticks are preserved.
7. **Death:** the disguise is cleared, and so is the hitbox modifier (if D2).
8. **Species gate:** a goblin drinker with a human sample → `WRONG_KIND`, and the bottle is not consumed (decide).
9. **Amortentia unaffected:** an aimed bottle keeps its colour and its effect.

### Client verification (hidden desktop client, see reference memory)
- Three-player capture: human↔goblin, human↔half-giant, plus a control. Screenshots before, during and after expiry, and after a viewer relog (the late-tracker path).
- Bottle icon: unsampled vs three donors, in the GUI, in hand and on a shelf. Side-by-side for the owner.

### Mutation testing
No PIT is configured (`build.gradle`). Options:
- Add `info.solidsoft.pitest` scoped to `at.koopro.wizardsandbeasts.polyjuice.*`, `disguise.*` (pure classes) and `client.disguise.DisguiseBodyResolver`. The unit tests above are written to kill the mutants listed.
- Or seed 5 manual mutants:
  - flip the resolver precedence
  - drop the tint brew-id gate
  - remove `withTicks` clamp
  - swap viewer and subject in `onStartTracking`
  - drop `body` from the codec

  Confirm each one turns a test red.

---

## 7. Risks and compatibility

| Risk | Mitigation |
|---|---|
| **`feat/heritage-remake` (C:/tmp/wb-heritage, 360 files, unmerged)** rewrites `FormRenderStateModifier`, `HeritageAppearanceRenderState`, `ClientFormDataState`, `SizeLerpTracker`, `FormModelRenderer`, and adds `PeopleBodyRenderer` and `AnimagusHairSampler` | Do **A** on dev now; it touches none of these files. Do **B** only after that merge, or build on top of the branch. Do not touch the worktree. |
| Render-state modifier order across `LivingEntityRenderer` and `AvatarRenderer` | Single resolver; never read another modifier's output |
| Visual scale ≠ hitbox (already a known gap in AUDIT_PUNCHLIST) | Owner decision D2; v1 is visual-only and documented |
| Donor heritage broadcast to trackers | Heritage identity is already public to trackers. Conditions are excluded by construction. |
| Old stacks and saves | `either` codec, `optionalFieldOf`; unit tests for legacy input |
| Shared component with Amortentia | Gate on brew id; GameTest 9 |
| Animagus on heritage-remake samples **own** skin hair (`player.getSkin()`), not the disguise | Correct by canon: the Animagus shape is the drinker's own. Confirm it reads the entity skin, not `state.skin`. |
| Nameplate vs tab list and chat still show the real name | Out of scope. That is identity, not appearance. Note for the owner. |
| Art | Mojang-style sprite pair; look gate before rollout |

---

## 8. Ordered plan

| Step | What | Size |
|---|---|---|
| 0 | Owner decisions D1–D6 (below) | — |
| A1 | `PolyjuiceSample` → record component with `either` legacy codec + unit tests | M |
| A2 | `PolyjuiceEssence` palette, canon-tagged, + tests | S |
| A3 | `takeHair` writes the essence; froth particles | S |
| A4 | `BrewTintSource` Polyjuice gate + tests | S |
| A5 | Sprites (bottle + greyscale liquid), `brew.json` `has_component` case. **Look gate.** | M |
| A6 | GameTests 1 and 9; full unit + GT run; hidden-client icon capture | S |
| C1 | Profile-fetch failure TTL | S |
| — | *merge `feat/heritage-remake` (owner)* | — |
| B1 | `DisguiseBody` + sample body snapshot at `takeHair` | S |
| B2 | `DisguiseState.body`, allowlist structural test | S |
| B3 | Payload + client state + bounds tests | S |
| B4 | `DisguiseBodyResolver` (pure) + precedence tests | M |
| B5 | Wire into the form modifier, heritage appearance and `PeopleBodyRenderer` | M |
| B6 | Species gate + same-donor top-up in `PolyjuiceService` | S |
| B7 | (if D2) hitbox via SCALE modifier with restore paths | M |
| B8 | GameTests 2–8; three-player hidden-client capture; owner look | M |

### Owner decisions
- **D1** Colour source: canon palette hashed by donor UUID *(recommended)*, or the donor's skin hair pixel.
- **D2** Hitbox follows the donor's size: no in v1 *(recommended)*, revisit after heritage-remake (SCALE attribute).
- **D3** Species gate: refuse when exactly one side is non-human (goblin, elf, centaur, full giant) *(recommended)*, or a botched
  "cat hair" half-form (later feature), or no gate.
- **D4** Drinker's own transformation (wolf, bat, harpy, merfolk tail, Animagus) wins while active, and the disguise returns afterwards
  *(recommended)*. The alternative is that the transformation ends the Polyjuice.
- **D5** A same-donor dose tops up the clock (canon) *(recommended)*, or keep refusing every second dose.
- **D6** Show "a hair of <name>" on the Polyjuice tooltip? *(recommended: no; the froth colour is the tell)*

### Sources
- [HP Lexicon: Polyjuice Potion](https://www.hp-lexicon.org/magic/polyjuice-potion/): colour by donor (CS12), renewed doses, scars and limbs (GF35), indistinguishable (HBP3)
- [HP Lexicon CS12 event](https://www.hp-lexicon.org/event/december-25-1992-harry-and-ron-use-polyjuice/), [HP Lexicon ?p=5040](https://www.hp-lexicon.org/?p=5040): Goyle khaki
- [Harry Potter Compendium (fan wiki)](https://harry-potter-compendium.fandom.com/wiki/Polyjuice_Potion): Harry gold, Hopkirk heliotrope, half-breed rule (summarised by search; the page returns 402 to fetch)
- [Wizarding World fact file](https://www.harrypotter.com/fact-file/plants-and-potions/polyjuice-potion): human transformations only, no species change
- [potterlex](https://potterlex.com/polyjuice_potion): belongings not transformed (secondary)
- Repo: `documentation/lore/BREWING_CANON.md` §12 and the cue table; `brew_procedures/polyjuice_potion.json` `_canon`
