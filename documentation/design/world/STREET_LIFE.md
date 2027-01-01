# Street life: opening hours, customers and the loose Niffler

> **Status:** Reference · last changed 2027-01-01. Where it disagrees with the code, the code wins.

What the people of Diagon Alley, Hogsmeade and the hamlet do with their day. It builds on the settlement posts and the street shifts
([`LIVING_WORLD.md`](LIVING_WORLD.md)); creatures have their own document
([`CREATURE_ECOLOGY.md`](../creatures/CREATURE_ECOLOGY.md)).

## Opening hours

`npc_roles/<role>.json` may carry `"hours": {"opens": 1000, "closes": 12500}`, in ticks of the day. A role without it is always there
(the Leaky Cauldron's landlord, Gringotts, the scholar). Each role is up to 400 ticks late at both ends, always by the same amount.

| State | What happens |
|---|---|
| Morning, somebody near | the keeper Apparates in before the street door and walks to the counter; lamps on, board turned |
| Evening, somebody near | the last customer is told, the keeper walks out, lamps off, door shut, and Disapparates |
| Nobody near | the same, at once |
| Door used while shut | three knocks; after two seconds somebody comes down and serves for a minute, longer with a customer at the counter |

The clock is read, never counted, so sleeping or `/time set` needs no catching up. `SettlementData.Post.off_duty` is saved: a keeper at
home is not a keeper lost. The room, its doors, lamps and shelves are read from the blocks when a shop opens or shuts (`ShopRoom`), so
templates need no marks and a rebuilt shop works. A locked door always opens from the inside.

## Customers

`Outing` is what a stroller does between turns up and down: into an open shop (three at most in one), along the shelves, to the counter,
out again, or a talk with somebody. Rain sends them in and keeps them there. With a player in the street a shift changes one by one
through the shops, from corners no player sees into; with every shop shut people Disapparate. None of them is ever saved.

## The loose Niffler

`NifflerHunt`: one day in four, drawn from the world's seed, once a day, only with somebody in the alley. Running, it slips through the
fingers; over its loot or crept up on it can be caught. What it picked up is given back. The goblin pays five Galleons and the Daily
Prophet prints a line. Left alone, the goblin has it after two minutes.

## Canon, adaptation, own design

| Point | Basis |
|---|---|
| Goblins keep Nifflers to dig for treasure | canon: *Fantastic Beasts and Where to Find Them*, entry Niffler ([summary](https://harrypotter.fandom.com/wiki/Niffler)) |
| A Niffler loose among purses | adaptation: the film *Fantastic Beasts and Where to Find Them* (2016), bank and jeweller |
| Diagon Alley crowded with shoppers by day | canon: *Philosopher's Stone* ch. 5; *Prisoner of Azkaban* ch. 4 |
| Any shop's opening hours, knocking, the board on the door | own design; no source gives hours |
| That this Niffler escapes from Gringotts, and the reward | own design |
| Herds changing grounds by the hour | own design after real grazing animals |
