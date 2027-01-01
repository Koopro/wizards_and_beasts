# Mod Compatibility

> **Status:** Live, updated as work lands · last changed 2027-01-01.

What was tried together with Wizards & Beasts, what the mod does to get along with others, and what does not work. Only
what was seen running is listed as tested.

## Tested

NeoForge 21.11.42, Minecraft 1.21.11, 2027-01-01, in a cloud container with software rendering. Frame rates on real hardware were
not measured.

| Mod | Version | Result |
|---|---|---|
| Sodium | 0.8.11, 0.8.6 | Works. Tent view, creatures behind the entrance and beams look as without it. |
| Iris with Complementary Reimagined r5.9.3 | 1.10.6 | Works with Sodium 0.8.6, after the two fixes below. |
| Lithium, FerriteCore | 0.21.1, 8.2.0 | Work, client and server. |
| Terralith | 2.5.14 | Works. Its biomes get this mod's creatures, plants and buildings (see below). |
| TerraBlender | 21.11.0.0 | Works, also with the world type Wizarding Landscapes. |
| Jade, JourneyMap, Player Animation Library, Entity Texture Features | 21.0.1, 6.0.0-beta.66, 1.1.4, 7.0.8 | Work, also together and with two players. |
| Xaero's Minimap | 26.4.2 | A server with it starts. Not looked at in the client. |

Iris 1.10.6 does not start with Sodium 0.8.11 (`InvalidMixinException` in `BufferBuilder`). That is between those two mods; Iris
names Sodium 0.8.6 as its partner. Entity Model Features 3.2 does not start with Entity Texture Features 7.0.8 either (a class of the
latter is missing); that is between those two as well.

## Biomes of other mods

`KindredBiomes` (`neoforge/biome_modifier/kindred_biomes.json`) treats a biome it does not know as the vanilla biome it is most like.
The likeness comes from the common `c:` and `minecraft:` biome tags, through 22 tags in `tags/worldgen/biome/kin/`. Every
`add_spawns` and `add_features` modifier of this mod then applies to it as if it were that vanilla biome, in the same order, so no
feature order cycle can arise. The `has_structure` tags name the same `kin/` tags.

- Vanilla's biomes and the mod's own are in `kin/named` and are never touched.
- A new creature is covered without further work, as long as its modifier names vanilla biomes.
- To keep a biome out, or move it, a data pack changes the `kin/` tags.
- Biomes without any common tag (Terralith's four skylands) stay without creatures of this mod.
- In an existing world only chunks generated from now on get plants and buildings; creatures appear in old chunks too.
- Measured with Terralith on the same seed, 196 chunks: 160 ms a chunk with it, 170 ms without, so no cost beyond the noise. It works once,
  while the server starts, and never while it ticks.

## Keys

`SharedKeys` looks for key bindings of this mod that another mod uses as well. If neither was changed by the player, this mod's key
moves to Alt and the same key, once, and a chat line says so. `config/wizards_and_beasts-moved-keys.txt` remembers what was moved;
delete it to have the check made again. The game's own bindings (most of them F3 combinations) do not count.

## Shader packs

Iris is asked through its public interface whether a pack is running (`integration/iris/ShaderPacks`), by name, so it is no
dependency.

- **Tent:** the view through the entrance is drawn after the pack has finished the picture, else the pack composes the tent's inside over the
  whole landscape. The view itself therefore has the game's plain light, not the pack's.
- **Beams:** translucent beams (Avada Kedavra) are drawn as a beacon's beam. With the program for block outlines they were invisible. A
  pack makes that beam shine, so the white rod takes on most of the glow's colour, else the curse came out white.
- **Shadows:** a pack draws everything a second time, as the sun sees it. Nothing may be measured from that pass:
  `ShaderPacks.drawingShadows()`. The wand's tip was, and beams began metres beside the wand.
- **New render pipelines** should be made with `toBuilder()` from a stock one. Iris then knows which of the pack's programs draws it.
  Avoid `DEBUG_FILLED_BOX` in the world.

## Common tags

The mod's logs, stripped logs, wooden fences and gates, sweets, drinks, seeds and boats are in the common `c:` tags. Trunks, tents,
Vanishing Cabinets and other blocks tied to their spot are in `c:relocation_not_supported`; residents, officials, Dementors and
spell entities are in `c:capturing_not_supported`. Magical ingredients are left out of the common tags on purpose: a
phoenix feather should not end up in an arrow.

## Not working, not tested

- **Terralith with the world type Wizarding Landscapes.** Terralith replaces the whole overworld, whatever type was chosen, so the landscapes
  are missing. Nothing crashes. Do not add Terralith to an existing world of this type: new chunks would not fit the old ones.
- For Sodium and Iris in the development run, put `enableB3DValidationLayer = false` at the top of `config/neoforge-client.toml`. NeoForge's
  check layer, which only exists in development, breaks both.
- Biomes O' Plenty, Oh The Biomes We've Gone, Distant Horizons, Create and EMI were not tried.
