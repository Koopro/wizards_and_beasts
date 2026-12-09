# Known limitations and blockers

> **Status:** Reference · last changed 2026-11-12. Describes the system as designed; where it disagrees with the code, the code wins.

Revision 2026-11-12. What this renaissance could not do, would not do without the owner, or has not verified.

## Needs an owner decision

| # | Item | Why it waits |
|---|---|---|
| K1 | Projectile spells drawn as jets (beyond the Stupefy example) | Owner 2026-11-13: "idk" — undecided; Stupefy stays the only jet |
| K2 | Eight projectile charms carry muddy stand-in colours; Expelliarmus orange | **Colours applied** (owner yes, 2026-11-13). Open: spell icons still in the old tints; regenerating them (`spell_sigils.py`, HUD icons frozen) — owner: "not yet" |
| K3 | ~~Spell HUD drew under F1~~ | **fixed** af15d121 with the owner's OK (hideGui check only, look unchanged) |
| K4 | ~~Gilt test failing since fd46a020~~ | **resolved** in fb916b89 by a parallel session |
| K7 | Spell icons for the nine recoloured charms keep their old tints | owner rejected the `spell_glyphs.py` medallions on sight (2026-11-13); HUD sigils frozen. A new icon direction would need one example shown first |
| K5 | Basilisk v2 | uncommitted, verdict pending |
| K6 | Audio: 103 events on vanilla sounds | pipeline exists (`tools/sound_synth.py`); first 10 events synthesised, reel with the owner; wiring waits for the verdict |

## Technical limits

- **No custom shaders.** Beams and bolts use stock pipelines (`LIGHTNING` additive, `DEBUG_FILLED_BOX` translucent).
  Additive light cannot draw darker than the background: on a bright day sky thin additive effects wash out. Dark
  or saturated effects must use the translucent type.
- **Shader packs** (Iris/Oculus) were not tested; translucent emissive wards and custom pipelines are the usual
  breakage points.
- **Bow pull frames** on creatures: GeckoLib's item layer resolves the held bow with no owner, so it always shows
  the undrawn bow.
- **Camouflaged creatures** cannot be photographed by the entity showcase until it can switch camouflage off.
- **One-shot creature clips** (attack, flinch, call) are not driven by any harness.

## Not verified in this round

- Dedicated server run with the new particle providers (client-only code, registered from the client event; no
  server class touches them — verified by reading, not by a server boot in this round).
- Multiplayer: a second client watching the casts (the impact payload goes to every tracking player, unchanged).
- Low graphics / Decreased particles: the spell tint particles thin with the setting by design; not captured.
- Spell clash and Protego breach in a real duel: the `fx` scene forces the breach and sends the flash and clash
  particles (all three seen drawing); a true two-wizard clash has not been played.

## Revision 2026-11-14 (round R6, branch feat/visual-r6)

- **Verified since this page was written:** dedicated server boot and a real two-client duel on it (2026-11-13,
  IMPLEMENTATION_LOG); dedicated server booted again 11-14 with the deco block entities and the Diagon pocket in the
  build: `Done (4.07s)`, 0 ERROR/FATAL, only dev and vanilla warnings.
- **Decreased/Minimal particles:** no mod-side thinning exists; every ambient and spell particle goes through vanilla
  `ClientLevel.addParticle`, which drops a third on Decreased and nearly all on Minimal. Verified by reading, not
  captured.
- **Shader packs: still untested.** Iris 1.10.8 + Sodium 0.8.14 (NeoForge 1.21.11) and Complementary r5.9.3 were
  downloaded and hash-checked (`C:/tmp/wb-r6-run/dl`), but loading third-party jars into a test client was not
  permitted in this session; needs the owner's OK.
- **Werewolf player form** (transformed player) not seen in game: same rig file as the mob, which was seen; the form
  harness drives Animagus forms only. `PlayerFormRigTest`, `FormEntitySpaceTest` green.
