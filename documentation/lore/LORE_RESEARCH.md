# Lore research

> **Status:** Reference. Research record. Check the cited sources before treating a claim as canon.

Researched lore with sources, kept so the same research is not repeated. Each entry separates **book canon**
(the seven novels; *Fantastic Beasts and Where to Find Them*, the 2001/2017 textbook, "FB"), **official extended**
(Pottermore / Wizarding World writing by Rowling), **film**, and **unverified** (fan wikis, single sources).
A fan wiki is cited only as a pointer to the primary source it names; where no primary source could be reached,
the claim is marked unverified.

Earlier research lives in `documentation/lore/CANON_AUDIT.md` (§14 holds the owner's twelve rulings),
`documentation/lore/SPELL_CANON_AUDIT.md` and the lore matrix in `documentation/design/creatures/BEAST_RENAISSANCE.md` §3. Those stay
authoritative for what they cover; this page adds to them.

## Large fliers (researched 2026-11-10, for the flight framework)

How these tables were made: a web search per species, read as result summaries. The linked pages were **not**
opened and read in full, and the *Fantastic Beasts* textbook itself was not consulted. Rows marked "Book canon"
are what the search results and the Lexicon summaries attribute to the books; treat the link as a pointer to
check, not as a quotation. Rows tagged *(recalled)* were not in the search results at all: they are written
from memory of the texts. Re-read the primary text before a row decides anything a player would notice.

### Winged horses: Abraxan, Aethonan, Granian (and the Thestral)

| Claim | Level | Source |
|---|---|---|
| Four breeds are listed together: Abraxan (immensely powerful giant palomino), Aethonan (chestnut, popular in Britain and Ireland), Granian (grey, particularly fast), Thestral (black, can turn invisible, held unlucky). | Book canon (FB) | [HP Lexicon: winged horse](https://www.hp-lexicon.org/?p=6719) |
| Abraxans pull the Beauxbatons carriage; "elephant-sized"; drink only single-malt whisky. | Book canon (*Goblet of Fire*) *(whisky: recalled)* | [HP Lexicon: winged horse](https://www.hp-lexicon.org/?p=6719) |
| Owners must cast a Disillusionment Charm on a winged horse regularly. | Book canon (FB) *(recalled)* | same |
| An Aethonan mare pulls Picquery's chariot. | Film only | [Potterlex: Aethonan](https://potterlex.com/aethonan) |
| The Ministry rating of winged horses. | **Unverified here**: sources disagree (XX–XXXX is usually given as a range). | — |

Design consequence: the three breeds are one animal that differs by size, colour and speed, which is how the rig
(`tools/winged_horse.py`) and the data already treat them. They are horses first: they stand, graze and walk, and
fly when they travel or are frightened. So they belong on the walk-and-fly framework, not on a hover flight. A
struck winged horse with nothing to fight leaves by air (Granian has no attack at all in the data).

### Griffin

| Claim | Level | Source |
|---|---|---|
| Originates in Greece; front legs and head of a giant eagle, body and hind legs of a lion. | Book canon (FB) | [HP Lexicon: magical hybrids](https://www.hp-lexicon.org/?p=6614) |
| Feeds on raw meat. | Book canon (FB) | same |
| Often employed by wizards to guard treasure; fierce, though a few skilled wizards have befriended one. | Book canon (FB); *second half recalled* | same |
| Ministry rating XXXX. | Unverified here (one fan source with a placeholder). | [Potterlex: Griffin](https://potterlex.com/griffin) |
| Griffins guard gold in northern mountains. | Greek myth, not Potter canon | [Theoi: Grypes](https://theoi.com/Thaumasios/Grypes.html) |

Design consequence: a guard and a raptor. The data already gives it `hoard_guard` and `dive_bomb`. It should
watch from height and stoop, so it carries the new `PERCHER` trait (lands on the highest ground in reach) and
its dive is finally reachable through the aerial pursuit. The mountain habitat is myth, used as a design choice
and labelled as such.

### Thunderbird

| Claim | Level | Source |
|---|---|---|
| Native to Arizona; "can sense danger, and create storms as it flies". | Official extended (Rowling, *History of Magic in North America* / Ilvermorny writing) | [HP Lexicon: Thunderbird](https://www.hp-lexicon.org/?p=28100) |
| Closely related to the phoenix; its tail feather is a wand core (Shikoba Wolfe). | Official extended *(wand core: recalled)* | same |
| Frank: rescued from traffickers in Egypt, returned to Arizona; multiple wings, cloud-and-sun patterned plumage. | Film (2016) | [SlashFilm: Newt's creatures](https://www.slashfilm.com/545973/fantastic-beasts-magical-creatures) |
| "Senses *supernatural* danger". | Official social-media rewording; conflicts slightly with the line above. | reported in search results, not re-read at source |

Design consequence: the storm belongs to its *flight* ("as it flies"), not to standing on the ground. With a real
ground/air state the `thunderbird_storm` ability can be tied to flying (backlog L-3). It perches high (`PERCHER`).

### Dragons

| Claim | Level | Source |
|---|---|---|
| Ten breeds; XXXXX; cannot be domesticated; kept on reserves (Romania is where Charlie Weasley works). | Book canon (FB, *Philosopher's Stone*, *Goblet of Fire*) | [Wizarding World: everything about dragons](https://www.wizardingworld.com/features/everything-you-need-to-know-about-dragons) |
| The Horntail's flame reaches about fifty feet; the First Task dragons are nesting mothers guarding eggs on the ground and take off to chase. | Book canon (*Goblet of Fire*); *nesting mothers: recalled* | [HP Lexicon: dragons](https://www.hp-lexicon.org/?p=6625) |
| The Gringotts dragon climbs out and flies off. Never formally identified as an Ironbelly in the text. | Book canon / official note | Wizarding World article above |
| "The Ironbelly is the only bipedal breed", "slower in flight", "six tonnes". | **Unverified**: one fan site; six tonnes is FB as recalled. | — |

Design consequence: canon dragons are met on the ground (nesting, chained, guarding) and take to the air to chase.
That is the walk-and-fly model exactly: stand and walk under gravity, take off for a target that is out of reach
or far away, strike in passes, breathe fire when in range. A dragon that hovered permanently a few blocks up, as
before, matched nothing in the books.

### Snallygaster

Rowling's writing names it only briefly as an American beast (part bird, part reptile; FB 2017 edition: related to
the Occamy, serrated steel fangs, bullet-proof hide), all *recalled*. Not researched today; see `BEAST_RENAISSANCE.md` §3.

## How creatures fight (researched 2026-11-11, for combat identity)

Researched by a sub-agent with web access; its own notes on how each row was checked follow. The "Design consequences" list at the end is what `LORE_COMPARISON.md` compares the game against.

### How to read this

**Levels:** Book canon (novels, chapter given; or *Fantastic Beasts* textbook = "FB", 2017 edition text unless noted) · Official extended (Pottermore / harrypotter.com writing by Rowling) · Film · Game (named) · Myth/folklore · Unverified.

**Status column (how the claim was checked):**
- **O** = page opened and read (through a fetch tool that paraphrases; wording is close paraphrase, not guaranteed verbatim).
- **S** = seen only in a search-result summary.
- **M** = recalled from the book text by the researcher, NOT re-verified online in this session; the URL is only a pointer to the chapter/entry. Treat as "very likely, check the book before quoting".

**Source caveats**
- harrypotter.fandom.com returned HTTP 402 for every request (pages and API), so NO fandom page was opened. Anything that is usually stated only there is marked Unverified.
- The FB textbook text was read from an unofficial transcription site (hognet.cloudcurio.us, pages `.../Fantastic_Beasts/<NAME>`), which carries the 2017 edition entries (it includes Hodag, Snallygaster, Wampus Cat). HP Lexicon entries were used as a second check.
- beyondhogwarts.com is a fan paraphrase of FB; it disagreed with the transcription in three places (Erkling rating, Runespoor heads, a troll-skin line). Recorded as conflicts.
- Not in the FB textbook at all (so no M.O.M. rating exists): **Giant, Pukwudgie, Hinkypunk, Blast-Ended Skrewt**.

URL shorthand used in tables:
- `FB-T/<NAME>` = https://hognet.cloudcurio.us/Books.hog.net/Fantastic_Beasts/<NAME>
- `LEX/<slug>` = https://www.hp-lexicon.org/creature/<slug>/
- `LEXCH/<bk>/<ch>` = https://www.hp-lexicon.org/source/the-harry-potter-novels/<bk>/<ch>/
- `BH` = https://beyondhogwarts.com/harry-potter/books/fantastic-beasts-a-complete-list-of-magical-beasts
- `ILV` = https://www.harrypotter.com/writing-by-jk-rowling/ilvermorny
- `WW` = https://www.harrypotter.com/writing-by-jk-rowling/werewolves
- `WP-MC` = https://en.wikipedia.org/wiki/Magical_creatures_in_Harry_Potter
- `EIP` = https://eip.gg/enemies-hl (Hogwarts Legacy enemy guide; the page itself says it is pre-launch material)

---

### 1. Centaur

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX — not for danger; classified Beast at their own request; "treat with respect" | Book canon (FB) | FB-T/CENTAUR ; BH | O |
| Reputed skilled in archery (plus healing, divination, astronomy); FB names no other weapon | Book canon (FB) | FB-T/CENTAUR | O |
| Herds of 10–50, forest dwellers, mistrust wizards and Muggles equally, have their own means of hiding | Book canon (FB) | FB-T/CENTAUR ; LEX/centaur | O |
| "Excellent archers"; attack Umbridge after her insults; "do not harm foals" (the young) | Book canon (OP33), via Wikibooks summary | https://en.wikibooks.org/wiki/Muggles%27_Guide_to_Harry_Potter/Magic/Centaur | O |
| Umbridge casts *Incarcerous* (ropes) on Magorian; herd carries her off | Book canon (OP33) | LEXCH/op/op33 | O |
| Warning arrow thuds into a tree above Umbridge; ~50 centaurs with bows drawn; herd charges; volley of arrows into Grawp's face (draws blood, does not stop him) | Book canon (OP33) | LEXCH/op/op33 | M |
| Battle of Hogwarts: herd charges with hooves and bows, arrows fall among Death Eaters | Book canon (DH36) | LEXCH/dh/dh36 (page confirms only "arrival of the centaurs"); shmoop summary confirms arrows: https://www.shmoop.com/study-guides/harry-potter-7-deathly-hallows/chapter-36-summary.html | O / S |
| Prefer to observe rather than take part; Firenze banished for helping humans | Book canon (PS15, OP27) | LEX/centaur | O |
| Hooves/kicking as a weapon | Book canon (OP33/OP27 — Firenze's hoof-shaped bruise) | — | M |
| Spell resistance | none stated anywhere found | — | — |

### 2. Giant

| Claim | Level | Source | St. |
|---|---|---|---|
| No M.O.M. rating (not an FB entry) | — | hognet index of FB entries (no GIANT) via FB-T/WAMPUS_CAT nav | O |
| ~20 ft tall; "violent by nature"; fights between giants common and often fatal; tribes under a Gurg; Golgomath killed Karkus | Book canon (GF24, OP20) | LEX/giant ; LEXCH/op/op20 | O |
| Kill Muggles who wander in; deaths blamed on mountaineering accidents; "overload 'em with information an' they'll kill yeh jus' to simplify things" | Book canon (OP20) | LEXCH/op/op20 | O |
| Mistrust wizards and magic used against them | Book canon (OP20) | LEX/giant | O |
| "Some immunity to magical attacks" / tough skin | Book canon (OP — Stunners bounce off half-giant Hagrid, OP31), as summarised by Wikipedia and Wikibooks infobox ("tough skin") | WP-MC ; https://en.wikibooks.org/wiki/Muggles%27_Guide_to_Harry_Potter/Magic/Giant | O (summary pages); primary line M |
| Battle of Hogwarts: giants try to "crush anyone in their path"; smash fist through castle windows; stamp; fought by Grawp, Buckbeak, thestrals (aerial harassment of the eyes) | Book canon (DH31, 32, 36) | LEX/giant | O (crushing, opponents) / M (fist, eyes) |
| A giant's rampage in the West Country passed off as a hurricane | Book canon (HBP1) | LEX/giant | O |
| **Clubs** | Film (DH Part 2 giants carry clubs) — NOT confirmed in book text by any page opened | — | M / unverified |
| **Thrown objects / boulders** | **Unverified — no source found.** (Grawp uproots trees, OP30, M; nothing about throwing boulders in combat) | — | — |

### 3. Troll (mountain / forest / river)

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX; up to 12 ft, over a tonne; prodigious strength, low intelligence; violent and unpredictable | Book canon (FB) | FB-T/TROLL | O |
| Mountain troll: largest, most vicious, bald, pale grey. Forest: pale green, some thin hair. River: short horns, purplish, may be hairy, lurks beneath bridges | Book canon (FB) | FB-T/TROLL | O |
| Eats raw flesh, any prey from wild animals to humans; smarter ones trained as guardians | Book canon (FB) | FB-T/TROLL | O |
| 12-ft mountain troll carries a **club**; beaten when its own club rises and drops on its head | Book canon (PS10) | LEXCH/ps/ps10 | O |
| …the spell was Ron's *Wingardium Leviosa*; Harry's wand went up its nose | Book canon (PS10) | LEXCH/ps/ps10 | M |
| Security trolls "comparing the size of their clubs"; Gondoline Oliphant "clubbed to death by trolls" (1799) | Book canon (PA14) / card | LEX/troll | O |
| Mountain trolls ride Graphorns (and get scarred) | Book canon (FB) | FB-T/GRAPHORN | O |
| "Skin difficult to penetrate with a Stunning Spell" | Unverified — only in fan paraphrase BH; not in FB transcription. Wikipedia says "a certain degree of immunity to magical attacks", uncited | BH ; WP-MC | O |
| Club overhead swings (knock the club into its face with Flipendo), **boulder throw**, charge (dodge so it hits a wall) | Game (Hogwarts Legacy) | EIP | O |

### 4. Acromantula

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXXX; legspan to 15 ft; pincers click when excited or angry; poisonous secretion; near-human intelligence and speech but untrainable; carnivorous, prefers large prey; dome-shaped ground webs; wizard-bred, Borneo | Book canon (FB) | FB-T/ACROMANTULA ; LEX/acromantula | O |
| All spiders fear the basilisk above all | Book canon (CS15) | LEX/acromantula | O |
| Colony captures Harry and Ron, carries them to Aragog, then swarms; escape by the Ford Anglia | Book canon (CS15) | LEXCH/cs/cs15 | O (capture, rescue) / M (swarm detail) |
| Maze spider: lone Stunners/Impediment only aggravate it; pincers gash Harry's leg; two simultaneous Stunners (Harry + Cedric) bring it down | Book canon (GF31) | LEXCH/gf/gf31 (confirms attack only) | M |
| Driven into the castle by Death Eaters, fight on Voldemort's side | Book canon (DH31–32) | LEX/acromantula ; Wikibooks Acromantula | O |
| *Arania Exumai* repels them | Film (Chamber of Secrets) | — | M |
| Venom spit at range, burrowing, web shots; weak to fire; underside is weak point | Game (Hogwarts Legacy) | EIP | O |

### 5. Nundu

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXXX; gigantic leopard, moves silently despite size | Book canon (FB) | FB-T/NUNDU | O |
| Breath causes disease virulent enough to wipe out whole villages | Book canon (FB) | FB-T/NUNDU ; LEX/nundu | O |
| Never subdued by fewer than a hundred skilled wizards working together | Book canon (FB) | FB-T/NUNDU | O |
| Mane/throat sac inflates when it roars | Film (FB 2016) | LEX/nundu | O |
| No weakness stated anywhere | — | — | — |

### 6. Dugbog

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXX; looks like a piece of dead wood while still; finned paws, very sharp teeth; glides and slithers through marsh | Book canon (FB) | FB-T/DUGBOG ; LEX/dugbog | O |
| Does "severe injury to the ankles" of human walkers (FB does not literally say "bites") | Book canon (FB) | FB-T/DUGBOG | O |
| Eats small mammals; favourite food Mandrake | Book canon (FB) | FB-T/DUGBOG | O |
| Tongue lash, lunges; flip onto its back for a weak point | Game (Hogwarts Legacy) | EIP | O |

### 7. Pukwudgie

| Claim | Level | Source | St. |
|---|---|---|---|
| Not in the FB textbook; no M.O.M. rating | — | hognet FB index | O |
| Short, grey-faced, large-eared, distant relative of the goblin; own powerful magic; hunts with "deadly, poisonous arrows"; plays tricks on humans; fiercely independent, dislikes humans, "exceptionally dangerous" to them | Official extended (Rowling, "Ilvermorny") | ILV ; LEX/pukwudgie | O |
| William charges a Hidebehind with poisoned arrow nocked; shoots Gormlaith through the heart from a windowsill (ranged ambush) | Official extended | ILV | O |
| Terrified of the Horned Serpent; nearly disembowelled by a Hidebehind (i.e. loses in melee) | Official extended | ILV | O |
| Poison arrows, starts fires, lures people to their deaths, appears/vanishes, shape-shifts | Myth/folklore (Wampanoag) | https://en.wikipedia.org/wiki/Pukwudgie | O |

### 8. Merpeople

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX (respect, not danger; Beast by own request); sirens/selkies/merrows; organised communities; love of music | Book canon (FB) | FB-T/MERPEOPLE ; BH | O |
| Armed with **spears** (7-ft merman with spear; village paintings show spear hunts of the giant squid) | Book canon (GF26) | LEX/merpeople | O |
| Use Lobalugs as a weapon | Book canon (FB, Lobalug entry) | FB-T/LOBALUG | O |
| Keep Grindylows as pets | Book canon (FB, GF26) | FB-T/GRINDYLOW ; LEX/merpeople | O |
| Did not attack Harry; watched, restrained; "appeared to be scared" of his wand | Book canon (GF26) | LEXCH/gf/gf26 | O |
| **Tridents** | Film (Goblet of Fire) at best — not in any book source opened; Lexicon: "tridents are not mentioned" | LEX/merpeople | O (absence) |

### 9. Lobalug

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXX; 10 in long, a rubbery spout and a venom sac; North Sea floor | Book canon (FB) | FB-T/LOBALUG ; LEX/lobalug | O |
| When threatened it contracts the venom sac and **blasts the attacker with poison** (defensive only) | Book canon (FB) | FB-T/LOBALUG | O |
| Merpeople use it as a weapon; wizards extract the venom for potions (strictly controlled) | Book canon (FB) | FB-T/LOBALUG | O |

### 10. Graphorn

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX; two very long sharp (golden) horns; walks on large four-thumbed feet; "extremely aggressive nature" | Book canon (FB) | FB-T/GRAPHORN ; LEX/graphorn | O |
| Hide tougher than a dragon's and "repels most spells" | Book canon (FB) | FB-T/GRAPHORN | O |
| Mountain trolls ride them, but more often bear Graphorn scars | Book canon (FB) | FB-T/GRAPHORN | O |
| Mouth tentacles; affectionate with Newt | Film (FB 2016) | LEX/graphorn | O |
| Charge / boss fight | Game (Hogwarts Legacy) | not opened | — |

### 11. Erumpent

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX; thick hide "repels most charms and curses" | Book canon (FB) | FB-T/ERUMPENT | O |
| Horn pierces everything from skin to metal and contains a deadly fluid that makes whatever is **injected** explode | Book canon (FB) | FB-T/ERUMPENT ; LEX/erumpent | O |
| "Will not attack unless sorely provoked", but a charge is usually catastrophic | Book canon (FB) | FB-T/ERUMPENT | O |
| Males explode each other in mating season | Book canon (FB) | FB-T/ERUMPENT | O |
| A horn explodes when hit by a spell (Lovegood house) | Book canon (DH20–21) | LEX/erumpent | O |
| Female chases Jacob, tree explodes, slips on ice | Film (FB 2016) | LEX/erumpent | O |

### 12. Manticore

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXXX; sting causes instant death; skin repels almost all known charms; croons softly while devouring prey; Greek, rare | Book canon (FB) | FB-T/MANTICORE ; LEX/manticore | O |
| Speaks, but too violent to be a Being | Book canon (FB intro) | LEX/manticore | O |
| 1296: savaged someone and was let off because no one dared go near it | Book canon (PA11) | LEX/manticore | O |
| Shooting tail spines | Myth/folklore only (classical manticore) — not in HP canon | — | M |

### 13. Chimaera

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXXX; lion head, goat body, dragon tail; "vicious and bloodthirsty" | Book canon (FB) | FB-T/CHIMAERA ; LEX/chimaera | O |
| Only one known slaying; the wizard then fell to his death from his winged horse, exhausted | Book canon (FB) | FB-T/CHIMAERA | O |
| **Fire-breathing** | Myth/folklore only (Homer). No HP source says it; closest is Fiendfyre taking chimaera shape (DH31) | LEX/chimaera | O |

### 14. Quintaped

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXXX; low-slung body, thick reddish-brown hair, five club-footed legs; "particular taste for humans" | Book canon (FB) | FB-T/QUINTAPED ; LEX/quintaped | O |
| Only on the Isle of Drear (Unplottable); has resisted every capture attempt; legend: transfigured MacBoons who slaughtered the McCliverts | Book canon (FB) | FB-T/QUINTAPED | O |
| No attack method described anywhere | — | LEX/quintaped | O |

### 15. Red Cap

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXX; lives in holes on old battlegrounds or wherever human blood has been spilled | Book canon (FB) | FB-T/RED_CAP | O |
| Tries to **bludgeon** lone Muggles to death on dark nights | Book canon (FB; PA8 "waiting to bludgeon those who had got lost") | FB-T/RED_CAP ; LEX/red-cap | O |
| Easily repelled by charms and hexes | Book canon (FB) | FB-T/RED_CAP | O |
| Throws boulders from towers; repelled by crosses / Scripture; dyes cap in blood | Myth/folklore | LEX/red-cap (cites Arrowsmith 1977) | O |

### 16. Snallygaster

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX; part bird, part reptile, distant relative of the Occamy; "fangs of serrated steel" to slice prey; bulletproof hide; naturally curious, hard to scare off; frequent Statute breaches | Book canon (FB 2017) | FB-T/SNALLYGASTER ; LEX/snallygaster | O |
| Isolt and William fought one (no detail) | Official extended | ILV | O |
| Flight / swooping attack | implied (wings), not described | — | — |

### 17. Hodag

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXX; horned, red glowing eyes, long fangs, size of a large dog; preys mainly on Mooncalves, hence night raids on Muggle farms; magic resides in the horns | Book canon (FB 2017) | FB-T/HODAG ; LEX/hodag | O |
| Frog-headed; hunts (watched by Isolt and William) | Official extended | ILV | O |
| No attack on humans, weakness or spell resistance stated | — | — | — |

### 18. Wampus cat

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXXX; cougar-like, Appalachia | Book canon (FB 2017) | FB-T/WAMPUS_CAT | O |
| Can walk on its hind legs; can outrun arrows; yellow eyes **reputed** to have the power of hypnosis and Legilimency | Book canon (FB 2017) | FB-T/WAMPUS_CAT | O |
| "Fast, strong and almost impossible to kill" | Official extended | ILV ; LEX/wampus-cat | O |
| Only the Cherokee have obtained its hair (wand core) | Book canon (FB 2017) | FB-T/WAMPUS_CAT | O |

### 19. Occamy

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX; winged, two-legged, feathered serpent to 15 ft; "aggressive to all who approach", particularly in defence of its eggs; shells of purest soft silver; eats rats and birds, sometimes monkeys | Book canon (FB) | FB-T/OCCAMY | O |
| Choranaptyxic (grows/shrinks to fit space) | Film (FB 2016) | LEX/occamy | O |
| Lexicon gloss that the aggression "may be overstated" is the Lexicon editor's reading, not FB text | Unverified (editorial) | LEX/occamy | O |

### 20. Runespoor

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX; three heads, 6–7 ft, orange with black stripes | Book canon (FB) | FB-T/RUNESPOOR | O |
| Left head (as seen by the wizard facing it) = planner; middle = dreamer (can stay still for days); right = critic, constant irritable hissing, **fangs extremely venomous** | Book canon (FB) | FB-T/RUNESPOOR | O |
| Heads attack each other; often the right head is bitten off | Book canon (FB) | FB-T/RUNESPOOR | O |
| CONFLICT: Lexicon lists right = planner, left = critic (probably the snake's own viewpoint); BH has planner/critic swapped again. Follow FB wording. | — | LEX/runespoor ; BH | O |

### 21. Erkling

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. **XXXX** (transcription) vs XXX (fan paraphrase BH) — conflict; XXXX is the textbook value as far as checked | Book canon (FB) | FB-T/ERKLING ; BH | O |
| Elfish, ~3 ft, Black Forest; high-pitched cackle entrancing to children, lures them from guardians to eat them | Book canon (FB) | FB-T/ERKLING ; LEX/erkling | O |
| Last known attack: six-year-old Bruno Schmidt killed it with a blow of his father's collapsible cauldron | Book canon (FB) | FB-T/ERKLING | O |
| **Darts** | **Unverified.** Not in FB or Lexicon. Believed to come from the *Goblet of Fire* video game (2005); two searches found no page confirming it | — | S (negative) |

### 22. Kappa

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX; Japanese water demon, scaly monkey, hollow of water on its head; feeds on human blood | Book canon (FB) | FB-T/KAPPA | O |
| Webbed hands "itching to strangle unwitting waders" | Book canon (PA8) — strangling is NOT in the FB entry | LEX/kappa | O |
| Trick it into bowing: water spills, strength gone | Book canon (FB) | FB-T/KAPPA | O |
| Cucumber carved with your name buys safety | Book canon (FB) | FB-T/KAPPA | O |
| Snape: "more commonly found in Mongolia" (contradicts FB) | Book canon (PA9) | LEX/kappa | O |
| Drags victims under by wrestling; iron, ginger, sesame repel | Myth/folklore | https://en.wikipedia.org/wiki/Kappa_(folklore) | O |

### 23. Grindylow

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XX; horned pale-green water demon; eats small fish; aggressive to wizards and Muggles alike | Book canon (FB) | FB-T/GRINDYLOW | O |
| Very long fingers with a powerful grip, but **easy to break** (brittle) | Book canon (FB; PA8 Lupin) | FB-T/GRINDYLOW ; LEX/grindylow | O |
| Attack in the lake; Fleur was overcome by them | Book canon (GF26) | LEX/grindylow | O |
| Group grabs ankles/robes from weed beds; *Relashio* (boiling jets underwater) drives them off | Book canon (GF26) | LEXCH/gf/gf26 (does not describe it) | M |
| Tentacled look | Film (GoF) | WP-MC | O |

### 24. Hinkypunk

| Claim | Level | Source | St. |
|---|---|---|---|
| Not in FB; no rating | — | BH ; hognet index | O |
| One-legged, wisp-of-smoke creature; lures travellers into bogs with a lantern | Book canon (PA9/PA10 Lupin) | LEX/hinkypunk ; WP-MC | O |
| Misdirected Ron into waist-deep quagmire in the exam (misleading, not attacking) | Book canon (PA16) | LEX/hinkypunk | O |
| **Fire attack** | Game only: *Prisoner of Azkaban* game (2004) hinkypunks throw their lanterns/fire, beaten with Lumos Duo then Flipendo | https://www.supercheats.com/playstation2/questions/harrypotterandtheprisonerofazkaban/7879/hi-i-m-stuck-on-the-neville.htm | S |

### 25. Pogrebin

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXX; Russian demon barely a foot tall; follows in a human's shadow, crouches and looks like a round rock when looked at | Book canon (FB) | FB-T/POGREBIN ; LEX/pogrebin | O |
| After hours of tailing, victim sinks into futility and lethargy; when they kneel weeping it leaps and tries to devour them | Book canon (FB) | FB-T/POGREBIN | O |
| Repelled by simple hexes, Stupefying Charms — or a kick | Book canon (FB) | FB-T/POGREBIN | O |

### 26. Yeti

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX; up to 15 ft; devours anything that strays into its path | Book canon (FB) | FB-T/YETI | O |
| **Fears fire**; may be repulsed by skilled wizards; believed related to the troll | Book canon (FB) | FB-T/YETI ; LEX/yeti | O |

### 27. Doxy

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXX; double rows of sharp venomous teeth; antidote should be taken if bitten; beetle-like wings | Book canon (FB) | FB-T/DOXY | O |
| Infest curtains; Doxycide spray knocks them out; keep antidote to hand | Book canon (OP6) | LEX/doxy | O |

### 28. Chizpurfle

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XX; 1/20-inch crab-like parasite with large fangs; infests Crup fur / Augurey feathers; gnaws wands to the core, feeds on potion dregs; attacks Muggle electrics. No threat to people — nothing to implement for combat | Book canon (FB) | FB-T/CHIZPURFLE ; LEX/chizpurfle | O |

### 29. Fire crab

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXX; tortoise-like, jewelled shell (prized as cauldrons); **shoots flames from its rear end when attacked** — purely defensive | Book canon (FB) | FB-T/FIRE_CRAB ; LEX/fire-crab | O |
| O.W.L. task: feed and clean one without serious burns | Book canon (OP31) | LEX/fire-crab | O |

### 30. Blast-Ended Skrewt

| Claim | Level | Source | St. |
|---|---|---|---|
| Not in FB; illegal manticore × fire-crab hybrid; no rating | Book canon (GF13, GF24) | LEX/blast-ended-skrewt | O |
| Fire blast from one end propels it several yards; males have stings, females belly suckers to draw blood; kill each other in confinement | Book canon (GF13, GF16) | LEX/blast-ended-skrewt | O |
| Adult 10 ft, sting arched over back; armour deflects spells; uses blast to launch at opponent; only weak spot is the soft underside; Harry stops it with an Impediment Curse to the belly | Book canon (GF31) | LEX/blast-ended-skrewt | O |

### 31. Streeler

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXX; giant snail, changes colour hourly; trail so venomous it shrivels and burns all vegetation it crosses; venom kills Horklumps | Book canon (FB) | FB-T/STREELER ; LEX/streeler | O |
| Effect of the trail on humans | not stated (Lexicon: unclear) | LEX/streeler | O |
| **Venomous spikes on the shell** | Unverified — not in FB or Lexicon | FB-T/STREELER | O (absence) |

### 32. Lethifold

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXXX; black cloak ~½ inch thick, glides at night; attacks the sleeping, suffocates, digests the victim in bed, leaves no trace; tropics only | Book canon (FB) | FB-T/LETHIFOLD ; LEX/lethifold | O |
| Belby: Stupefying Charm and Impediment Hex failed; **Patronus is the only spell known to repel it** | Book canon (FB) | FB-T/LETHIFOLD | O |

### 33. Werewolf

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXXX (wolf state only); "actively seeks humans in preference to any other kind of prey"; monthly at full moon; no cure | Book canon (FB) | FB-T/WEREWOLF ; BH | O |
| Loses human mind, attacks even friends; Wolfsbane lets it keep its mind; told from a wolf by snout, pupils, tufted tail | Book canon (PA9, PA17–18) | LEX/werewolf | O |
| Little danger to other creatures (so Animagus companions are safe) | Official extended; Book canon (PA18) | WW | O |
| Bites/scratches leave permanent scars; powdered silver + dittany seals a fresh bite; **silver bullets do not kill** | Official extended | WW | O |
| Greyback attacks while in human form | Book canon (HBP) / Official extended | WW ; LEX/werewolf | O |
| Pack hunting | not stated in any source opened | WW | O (absence) |

### 34. Sphinx

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX; loves puzzles and riddles; guards treasure and secret hideaways for 1000+ years; "usually only dangerous when what it is guarding is threatened" | Book canon (FB) | FB-T/SPHINX ; LEX/sphinx | O |
| Maze sphinx blocks the path; right answer = pass | Book canon (GF31) | LEX/sphinx ; LEXCH/gf/gf31 | O |
| …wrong answer = she attacks; silence = you may walk away unharmed | Book canon (GF31) | LEXCH/gf/gf31 | M |
| Beast (not Being) because of violent tendencies | Book canon (FB intro) | LEX/sphinx | O |

### 35. Griffin

| Claim | Level | Source | St. |
|---|---|---|---|
| M.O.M. XXXX; eagle front, lion hind; "fierce", yet a handful of skilled wizards have befriended one; used to guard treasure; eats raw meat | Book canon (FB) | FB-T/GRIFFIN ; LEX/griffin | O |
| No attack method, weakness or spell resistance stated | — | LEX/griffin | O |

---

### Verification of the claims in the brief

| Claim in brief | Verdict |
|---|---|
| Centaur bows and arrows | Correct. FB "archery"; arrows used in OP33 and DH36. |
| Giants' strength | Correct (books). |
| Giants' **clubs** | Not confirmed in book text; film imagery at best. |
| Giants' **thrown objects** | Unverifiable — no source found. Design choice. |
| Lobalug squirts venom sac | Correct (FB), but only when threatened; offensive use is by merpeople. |
| Fire crab flames from rear | Correct (FB), only when attacked. |
| Erumpent horn injects exploding fluid | Correct (FB). Add: will not attack unless sorely provoked; hide repels most charms and curses. |
| Manticore sting | Correct (FB): instant death; skin repels almost all charms. |
| Quintaped | Only "taste for humans" and uncapturable; no attack method in canon. |
| Red Cap bludgeoning | Correct (FB, PA8). |
| Pukwudgie poisoned arrows | Correct, but Official extended (Ilvermorny), not FB. |
| Merpeople spears / **tridents** | Spears correct (GF26). Tridents not in the books (film at best). |
| Graphorn horns and hide | Correct (FB): hide tougher than dragon, repels most spells. |
| Nundu breath | Correct (FB). |
| Dugbog ankle-biting, looks like dead wood | Dead wood correct. FB says "severe injury to the ankles", biting is inference from "very sharp teeth". |
| Troll clubs | Correct (PS10, PA14). Boulder throw is Hogwarts Legacy only. |
| Streeler venom trail | Correct (FB), but canon effect is on vegetation and Horklumps; effect on people not stated. "Venomous spikes" unverified. |
| Kappa strangling and bow weakness | Strangling is PA8 (not FB); bow trick is FB. Both book canon. |
| Grindylow fingers | Correct: strong grip, brittle (FB, PA8). |
| Hinkypunk lantern luring **and fire** | Luring correct (PA). Fire is game-only (PoA 2004 game), weakly sourced. |
| Pogrebin | Correct (FB): stalk, despair, pounce on the kneeling; hex/Stunner/kick. |
| Erkling **darts** / luring cackle | Cackle correct (FB). Darts unverified (probably GoF game). |
| Yeti fears fire | Correct (FB). |
| Doxy venomous bite | Correct (FB, OP6). |
| Runespoor head roles | Correct; note left/right is from the viewer's side. Venom is in the critic (right) head. |
| Occamy aggressive to all who approach, defends silver eggs | Correct, verbatim FB. |
| Wampus cat hypnosis/Legilimency, hind legs, outrun arrows | All correct — FB 2017 edition; hypnosis/Legilimency are "reputed". |
| Hodag / Snallygaster | FB 2017 gives appearance and diet; no combat behaviour toward humans for the Hodag. Snallygaster: steel fangs, bulletproof hide. |
| Sphinx riddles; violence only when treasure threatened | Correct (FB, GF31). |
| Griffin | Only "fierce", guards treasure. |

---

### Design consequences

Styles: brute melee · ambusher (waits then commits) · harrier (hit-and-withdraw) · skirmisher (keeps distance and shoots) · pack hunter.

1. **Centaur** — skirmisher in a herd; ranged: arrow, with a warning shot before hostility [canon OP33]; closes to hoof melee only when cornered [design]; never attacks child/"foal" targets [canon]; no spell resistance [canon by silence].
2. **Giant** — brute melee: fist smash, stomp/crush [canon DH]; ranged: none in canon — thrown boulder is [design], club is [film/design]; weakness: partial spell resistance but infighting (giants turn on each other) and flying harassers at the eyes [canon OP20/DH].
3. **Troll** — brute melee with club [canon PS10]; ranged: none in canon, boulder throw [game: Hogwarts Legacy]; weakness: stupid — its own club can be levitated onto its head for a knockout [canon]. River troll = ambusher under bridges [canon FB]; mountain = biggest/most vicious; forest = mid tier [canon colours, design stats].
4. **Acromantula** — pack hunter that swarms and carries prey to the nest [canon CS15]; melee pincers + venom [canon]; ranged venom spit/web [game HL]; weakness: single stunners fail on adults, combined casts work [canon GF31]; flees basilisk [canon]; fire weakness [game].
5. **Nundu** — ambusher (silent stalker) that then commits [canon FB]; ranged: disease breath cone/aura [canon]; weakness: none — only massed attackers (the "hundred wizards" rule → scale with player count) [canon].
6. **Dugbog** — ambusher: inert "dead wood" until a walker is adjacent, then ankle strikes (slow/leg wound) [canon FB]; ranged: none (tongue lash is [game HL]); weakness: lure with Mandrake [canon diet → design]; flipped-on-back weak point [game].
7. **Pukwudgie** — skirmisher; ranged: poisoned arrow, lethal from concealment [canon Pottermore]; weak in melee, flees Horned Serpent [canon]; hostile-by-default to humans but can owe a life-debt [canon].
8. **Merpeople** — skirmisher from water with spear (thrust/throw) [canon GF26]; deploys Lobalug as venom sprayer and Grindylow "hounds" [canon FB]; trident [film only]; neutral until village/hostages threatened; wary of a drawn wand [canon].
9. **Lobalug** — passive; defensive venom squirt when threatened [canon FB]; ranged: spit; never initiates [canon]; weakness: tiny, no melee [design].
10. **Graphorn** — brute melee charger with horns [canon FB]; ranged: none; hide repels most spells → strong spell damage reduction [canon]; weakness: none in canon; trolls that try to ride it get gored [canon flavour].
11. **Erumpent** — neutral until sorely provoked, then catastrophic charge [canon FB]; horn hit injects fluid → delayed explosion on target/blocks [canon]; hide repels most charms and curses [canon]; weakness: poor footing (slips on ice) [film]; males detonate each other [canon].
12. **Manticore** — harrier/brute: tail sting = lethal-grade poison [canon FB]; skin repels almost all charms [canon]; ranged: none in canon (tail spines are folklore only); weakness: none stated → physical damage only [design].
13. **Chimaera** — brute melee, near-unkillable boss [canon FB]; ranged: none in canon (fire breath is myth → [design] if used); weakness: none [canon].
14. **Quintaped** — pack hunter (a whole clan) that specifically hunts humans [canon FB]; ranged: none; weakness: none; uncapturable [canon]. Attack style itself is [design].
15. **Red Cap** — ambusher at blood-spilled sites at night, bludgeons the lone [canon FB/PA8]; ranged: none (thrown boulders are folklore); weakness: any simple charm/hex repels it — trivial for a wand-holder, deadly to the unarmed [canon].
16. **Snallygaster** — harrier from the air with steel fangs [canon FB 2017; swoop is design]; hide immune to projectiles/bullets [canon]; hard to scare off (no flee) [canon]; weakness: none stated.
17. **Hodag** — ambusher/night raider on livestock (Mooncalves), dog-sized [canon FB 2017]; hostility to humans is [design]; ranged: none; weakness: none stated.
18. **Wampus cat** — ambusher/harrier: outruns arrows (dodges projectiles), rears on hind legs, gaze hypnosis/Legilimency (stun or predict-and-dodge) [canon FB 2017, "reputed"]; almost impossible to kill [canon Pottermore]; ranged: none.
19. **Occamy** — territorial guard: aggressive to all who approach, strongest near its nest of silver eggs [canon FB]; ranged: none; weakness: leave the nest radius and it disengages [design from canon]; size change [film].
20. **Runespoor** — slow, often motionless (dreamer head) [canon]; venomous bite from one head only [canon]; weakness: heads fight each other → random self-interrupts; two-headed variant has no venom [canon → design].
21. **Erkling** — lurer: cackle pulls targets away (canon: children) then melee [canon FB]; ranged dart [unverified / game]; weakness: one solid blow to the head kills [canon].
22. **Kappa** — ambusher from shallow water, grabs and strangles/holds waders [canon PA8], drinks blood [canon FB]; weakness: bow (sneak) to it → it bows, spills water, loses strength; cucumber offering = pacify [canon FB].
23. **Grindylow** — pack ambusher from weed beds, grab-and-hold [canon GF26]; weakness: brittle fingers — any hit breaks the grab; Relashio scatters them [canon]; weak solo (XX) [canon].
24. **Hinkypunk** — no direct attack: lure with lantern into bog/hazard [canon PA]; fire bolt [game only]; weakness: ignore the light [canon]; Lumos Duo [game].
25. **Pogrebin** — stalker ambusher: shadows the player as a "rock", applies despair/slowness over time, pounces only when the target is down [canon FB]; weakness: any hex, Stupefy, or a melee kick [canon].
26. **Yeti** — brute melee, eats anything [canon FB]; weakness: fears fire — flees torches/fire spells [canon]; ranged: none.
27. **Doxy** — swarm harrier, venomous bite (poison, needs antidote) [canon FB]; weakness: Doxycide spray knocks out [canon OP6].
28. **Chizpurfle** — non-combat pest; damages wands/potions/redstone-like devices [canon FB]. Skip.
29. **Fire crab** — passive; when attacked turns and shoots flame from the rear [canon FB]; ranged: fire jet backward; weakness: attack from the front [design from canon].
30. **Blast-Ended Skrewt** — brute charger that launches itself with its fire blast; sting + armour that deflects spells [canon GF31]; weakness: soft underside — Impedimenta from below/when reared [canon]; kills its own kind [canon].
31. **Streeler** — passive hazard: venom trail kills plants/crops and Horklumps [canon FB]; damage to players from the trail is [design].
32. **Lethifold** — night ambusher on sleeping players, smother (suffocation DoT) [canon FB]; immune to Stupefy and Impedimenta; only Patronus repels [canon].
33. **Werewolf** — brute melee/berserk at full moon, targets humans and ignores animals [canon FB/Pottermore]; bite infects only in wolf form [canon]; weakness: Wolfsbane = docile; silver does NOT kill (silver+dittany heals bites) [canon Pottermore]; pack behaviour [design].
34. **Sphinx** — stationary guardian: riddle gate; attacks only on wrong answer or when its treasure is touched; lets you walk away if you stay silent [canon GF31/FB]; melee claws [design].
35. **Griffin** — fierce treasure guard, melee beak/claws + flight [design on canon "fierce"]; can be befriended by a skilled player with raw meat [canon FB].

## Research still owed

Anything not listed above or in the three earlier documents has not been researched with sources. Before a
species gets look or ability work, add its table here first.

## Snatchers and poachers (2026-12-24)

| Claim | Class | Source |
|---|---|---|
| Snatchers are roaming gangs paid by the Ministry for rounding up Muggle-borns and blood traitors | CANON | DH ch. 19, 23; https://www.hp-lexicon.org/?p=16259 |
| Scabior and Greyback are among those who catch Harry, Ron and Hermione | CANON | DH ch. 23; https://hp-lexicon.org/source/the-harry-potter-novels/dh/dh23 |
| The strip of red cloth on the left arm | films only | https://harrypotter.fandom.com/wiki/Snatchers |
| A werewolf's bite in human shape scars and leaves wolfish habits, but makes no werewolf (Bill Weasley) | CANON | HBP ch. 29; `CANON_PEOPLES.md` §1; https://harry-potter-compendium.fandom.com/wiki/Bill_Weasley |
| The bite slows for four seconds | ORIGINAL DESIGN | |
| Snatchers leave Death Eaters and deep Dark wizards alone: both serve the same Ministry | INTERPRETATION | DH ch. 23 |
| Snatchers and poachers leave each other alone; a poacher lets whoever keeps ten blocks away be | ORIGINAL DESIGN | |
| The nine and three kinds, their ranks and manners | ORIGINAL DESIGN | |

## Knockturn Alley's people (2026-12-24)

| Claim | Class | Source |
|---|---|---|
| Shops and street sellers there offer shrunken heads, poisonous candles, what look like human fingernails and Flesh-Eating Slug Repellent | CANON | CoS ch. 4; https://www.hp-lexicon.org/?p=2561 |
| An old witch with a tray of the fingernails speaks to Harry | CANON | CoS ch. 4 (from the book; not found again online on 2026-12-24) |
| The alley leads off Diagon Alley and is given over to the Dark Arts | CANON | CoS ch. 4; https://www.harrypotter.com/fact-file/locations/knockturn-alley |
| "Warlock" once meant a wizard trained in duelling and martial magic | OFFICIAL SUPPLEMENTARY | https://harry-potter-compendium.fandom.com/wiki/Warlock ; https://www.hp-lexicon.org/thing/warlock/ |
| Blood-flavoured lollipops lie under "Unusual Tastes" at Honeydukes, for vampires as Hermione supposes | CANON | PoA ch. 10; https://www.hp-lexicon.org/?p=10512 |
| Vampires cannot go out in daylight | OFFICIAL SUPPLEMENTARY | https://harry-potter-compendium.fandom.com/wiki/Vampire |
| A tattooist in the alley, after a shop front called Markus Scarr's Indelible Tattoos | UNKNOWN | said to be film set dressing; no source found on 2026-12-24. The game does not use the name |
| Ink that takes a spell a day | ORIGINAL DESIGN | |
| Nothing stops the Killing Curse, and the rune stops none of the three Unforgivables | CANON / ORIGINAL DESIGN | GoF ch. 14 |
| A wand that chose somebody else serves its buyer worse | CANON | DH ch. 24 |
| Bounties on banshees and other dark creatures | INTERPRETATION | the Bandon Banshee and the witch with the hairy chin, CoS ch. 16 |
| Shifts, passers-by, fortunes, the wager, every price | ORIGINAL DESIGN | |

## People in the streets (2026-12-24)

| Claim | Class | Source |
|---|---|---|
| A woman outside the apothecary's in Diagon Alley is cross about the price of dragon liver: seventeen Sickles an ounce in the first text, sixteen in later editions | CANON | PS ch. 5; https://www.hp-lexicon.org/?p=2514 |
| Boys press their noses to the window of the broom shop | CANON | PS ch. 5 (from the book; not looked up online) |
| Stalls in Diagon Alley sell amulets said to protect against werewolves, Dementors and Inferi; many are useless | CANON | HBP ch. 6; https://harry-potter-compendium.fandom.com/wiki/Diagon_Alley_stalls |
| The Office for the Detection and Confiscation of Counterfeit Defensive Spells and Protective Objects hunts them, under Arthur Weasley | CANON | HBP ch. 5; https://hp-lexicon.org/?p=13433 |
| The trading standards officer takes the amulets for that Office | INTERPRETATION | the building has no desk for it |
| Muggle parents come to Diagon Alley and change their money at Gringotts | CANON | CoS ch. 4; https://www.hp-lexicon.org/character/granger-family/mr-granger/ |
| Magic before the parents of a Muggle-born is no breach | INTERPRETATION | they are let into the alley and told of the school |
| Hogsmeade is the only village in Britain without Muggles; an inn there was the headquarters of the goblin rebellion of 1612 | CANON | PoA ch. 5; https://www.hp-lexicon.org/hogsmeade/ ; https://harrypotter.fandom.com/wiki/Goblin_Rebellion_of_1612 |
| The Shrieking Shack passes for the most haunted building in Britain | CANON | PoA ch. 5 (from the book) |
| Pupils may visit from the third year, with a signed form | CANON | PoA ch. 1; https://harrypottercanon.fandom.com/wiki/Hogsmeade |
| Rita Skeeter's acid green robes and quill, which writes more than was said. Our reporter is a colleague | CANON / ORIGINAL DESIGN | GoF ch. 18; https://litcharts.com/lit/harry-potter-and-the-goblet-of-fire/symbols/quick-quotes-quill |
| The Weird Sisters' black robes, torn on purpose | CANON | GoF ch. 23; https://harry-potter-compendium.fandom.com/wiki/Yule_Ball |
| The busker, his tunes, the grandmother, the first-year's errand, the interview, shifts and prices | ORIGINAL DESIGN | |

## Travellers (2026-12-24)

| Claim | Class | Source |
|---|---|---|
| St Mungo's Healers wear lime green robes with a crossed bone and wand | CANON | OotP ch. 22; https://www.hp-lexicon.org/thing/healer/ ; https://harrypotter.fandom.com/wiki/File:Hannah.jpg |
| Nothing cures a werewolf; Wolfsbane Potion keeps the mind | CANON | PoA ch. 18 (from the book; not looked up online) |
| Curse-Breakers bring gold out of ancient tombs for Gringotts | CANON | PoA ch. 1; https://harrypotter.fandom.com/wiki/Curse-Breaker |
| A Curse-Breaker who works for nobody else | ORIGINAL DESIGN | a search found no source for independents |
| A yellow and black scarf for the Magizoologist | ORIGINAL DESIGN | a nod to Newt Scamander, who was in Hufflepuff; the traveller is somebody else |
| Dittany closes wounds; a bezoar works against most poisons | CANON | DH ch. 14, HBP ch. 18 (from the books; not looked up online) |
| Healers, pedlars and hermits on the open road, their prices, shifts and wants | ORIGINAL DESIGN | |

## Azkaban's people (2026-12-24)

| Claim | Class | Source |
|---|---|---|
| Most prisoners go mad within weeks, some stop eating | CANON | PoA ch. 10, 19; https://harrypotter.fandom.com/wiki/Azkaban |
| Prisoners name others to shorten a sentence; what they say is suspect and still used as evidence | CANON | Karkaroff's hearing, GoF ch. 30 (from the book; not looked up online) |
| Chocolate helps against what a Dementor does | CANON | PoA ch. 5 (from the book) |
| Striped uniform with a number | FILM (OFFICIAL SUPPLEMENTARY) | third and fifth film |
| Sirius Black got out and swam to the mainland as a dog; no other prisoner was known to have done it | CANON | PoA ch. 19 (from the book; not looked up online) |
| A man out of Azkaban in the woods, in a cloak off a washing line | ORIGINAL DESIGN | he is not Sirius, and he is guilty |
| The three prisoners, their stories, the petition, what they know and do | ORIGINAL DESIGN | none of them is somebody from the books |

## The Knight Bus (2026-12-24)

| Claim | Class | Source |
|---|---|---|
| A violently purple triple-decker with gold letters over the windscreen, there out of thin air when a stranded witch or wizard holds out their wand hand | CANON | PoA ch. 3; https://www.hp-lexicon.org/thing-category/transportation/?letter=K ; https://www.harrypotter.com/fact-file/objects/the-knight-bus |
| Eleven Sickles whatever the distance, thirteen with hot chocolate, fifteen with a hot-water bottle and a toothbrush | CANON | PoA ch. 3; https://harrypotter.fandom.com/wiki/Wizarding_currency . One wiki page has seventeen for the last; the others and the book have fifteen |
| Brass beds and candles by night, chairs by day | CANON | PoA ch. 3, OotP ch. 24 (from the books; not looked up online) |
| It goes anywhere on land, nothing underwater; things jump out of its way; Muggles do not notice | CANON | PoA ch. 3 (from the book) |
| Harry rides under a false name with half the Ministry after him: nobody asks a wanted person | CANON | PoA ch. 3 (from the book) |
| Stan Shunpike is the conductor. Ours has another shift and no name | CANON / ORIGINAL DESIGN | PoA ch. 3 |
| Only to places the rider knows, five minutes between two rides, not out of a fight | ORIGINAL DESIGN | |
| The cocoa warms, the bed lets you arrive rested | INTERPRETATION | |
