# Storytelling places

> **Status:** Reference · last changed 2027-01-01. PARTIALLY IMPLEMENTED on `test/storytelling-loop`; the looks wait
> for the owner's verdict.

Places that tell what happened in them without a quest window. Nothing points at them, nothing counts them, and every
one can be understood by looking. Two spells read further: **Aparecium** shows what was written in invisible ink, and
**Appare Vestigium** shows in gold dust who was there and where they went.

## The places

| Place | What is canon | What is ours |
|---|---|---|
| `potter_cottage`, one per world | The house in Godric's Hollow, left as a monument with one upper corner blown away; the rusted gate, the overgrown garden; the sign that comes up for a wizard at the gate and carries visitors' names (DH ch. 17). Hagrid carried Harry out of the ruins (PS ch. 1). A toy broom (DH ch. 10). | Brick, slate and floor plan: no source settles them. The sign's wording is a paraphrase. The trace shows Hagrid and later visitors, and never the murders. |
| `full_moon_cottage` | Wolfsbane Potion lets a werewolf keep his mind (PoA ch. 18); it is costly and hard to brew; werewolves lose their work once they are known (Lupin, OotP). | Silas Wren and his house. |
| `shut_up_house` | A Boggart likes wardrobes, looks like what frightens you most, and is beaten by laughter and *Riddikulus* (PoA ch. 7). | The Marlows. |
| `hidden_room_farm` | The Muggle-born Registration Commission, Snatchers, families in flight, passwords for the wireless (DH ch. 13, 15, 22). Portraits that open to a password (PS ch. 7). | The Thackerays and Aunt Hester. |
| `zoologist_camp` | Niffler behaviour; freeing traded beasts is Newt Scamander's work (*Fantastic Beasts*). | Ottoline Crake. |

The last four share one structure set, `forgotten_places`, so that neighbours are rarely the same story.

## How it works

- `world/story/StoryMarkBlock` is an unseen block that only templates place. Its block entity says what it is: ink,
  a carving, a trace, a portrait to hang, a Boggart in the cupboard below, or the memorial.
- Words are `story.wizards_and_beasts.<story>.<line>` in `en_us.json`. Books are vanilla written books; the component
  `hidden_ink` holds the pages Aparecium brings out.
- Traces are `data/<ns>/old_traces/<id>.json`: figures and footprints over at most 400 ticks. The server sends one
  payload and the client draws it, so it costs the server nothing while it runs.
- A house with a cellar uses the pool element `wizards_and_beasts:cellar_pool_element` with `ground`, the first layer
  above the land. Vanilla takes the second layer for that, and would dig a pit round the cellar.
- Riddle's diary shows nothing to Aparecium, as in CoS ch. 13.

## Sources

- Aparecium, and the diary that stays blank (CoS ch. 13): <https://harrypotter.fandom.com/wiki/Revealing_Charm>,
  <https://litcharts.com/lit/harry-potter-and-the-chamber-of-secrets/chapter-13-the-very-secret-diary>
- Appare Vestigium (*The Crimes of Grindelwald*): <https://hp-lexicon.org/?p=6444>
- The Potters' cottage:
  <https://www.hp-lexicon.org/place/great-britain/england/west-country/godrics-hollow/potter-cottage>,
  <https://www.potterlex.com/potter_cottage> (fan wiki, used for the gate and the sign)
- Hagrid at the ruins: <https://harrypotter.fandom.com/wiki/Rubeus_Hagrid>
- Wolfsbane and Lupin: <https://www.hp-lexicon.org/magic/wolfsbane-potion>,
  <https://en.wikibooks.org/wiki/Muggles%27_Guide_to_Harry_Potter/Characters/Remus_Lupin>
- Boggarts: <https://harrypotter.fandom.com/wiki/Boggart>
- Families in flight: <https://www.hp-lexicon.org/character/cresswell-family/>

Fandom refuses automated page reads, so its pages were read through search results only. Chapter numbers come from
those references and were not checked against the books.

## Rating, 2027-01-01

Our own judgement after three rounds in a real client (two world seeds). The goal is 8.

| Category | Points | Evidence |
|---|---|---|
| Lore | 8 | Table above; chapters taken from references, not checked in the books |
| Minecraft style | 8 | Mostly vanilla blocks and the mod's furniture; round 1 had pink walls and a plain green tent |
| Recognisability | 7 | The cottage, sign and wolf read at once; the animal's trace at the camp does not |
| Visuals and sound | 7 | Cellars and ink became readable in round 2; no sounds of their own |
| Animation | 6 | Traces form, hold a pose and fade, and footprints walk; the figures themselves do not move |
| Gameplay and immersion | 8 | Ink, password, Boggart, loot and trace belong together; not yet played through by a person |
| Integration | 8 | Uses the existing portraits, Boggarts, spell books and loot |
| Technical | 8 | 3797 unit tests and 907 GameTests green, datagen clean |
| Performance | 7 | Traces are drawn by the client; nothing was measured |
| Multiplayer | 6 | The server decides and sends to players near; not seen with two real clients |

## Known gaps

- Each of the four shared places has one floor plan, so a second find of the same kind has the same diary.
- Anyone sees the Potters' cottage; that Muggles cannot is only said on its sign.
