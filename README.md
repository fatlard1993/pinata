# Pinata

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/pinata"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

A rainbow jeb_ sheep hung up for a party: hit it enough times and it bursts, spilling sweets across the grass.

![Village children gathered round a pinata sheep on the grass, cookies, berries and an emerald already scattered at its feet](screenshots/party.jpg)

## Parties

There is no recipe. An operator can place a fully configured pinata with `/pinata spawn`, which is the way to make one worth queueing up for.

Otherwise, with [Village Quests](https://github.com/fatlard1993/village-quests) installed, a village that thinks well of you will now and then offer to put one up: about one villager in twenty is in the mood on any day, and once it has come up the village leaves it at least a week, or three after a party. The offers are for the holidays and stop after 1 January 2027; a pinata an operator hangs up works all year. Nothing is charged. Reputation there buys belonging rather than goods, and a village throwing a party for its children is belonging in its plainest form.

It goes up outside, and whoever offered leads you to it. Every child in the village walks over and stands around it until somebody breaks it or the light starts to go. They head home before dusk, because a child who leaves at dusk is a child walking home in the dark. A hand-placed pinata, or one spawned without `contents=`, carries the same treats a party's does, different every time: sweets, a pudding or two, a toy and fireworks, with ice creams and pies among them where [Let's Cook](https://github.com/fatlard1993/lets-cook) is installed, because a pinata that breaks open onto an empty floor is a sad thing.

## Hitting it

- Hit it; after enough hits (five, unless whoever hung it set otherwise) it breaks and sprays its contents outward as items
- Each hit chimes and sparkles, and the last one bursts it in fireworks. An indestructible one that is still recovering only puffs smoke and thuds like wool, and its sheep stands sheared until the wool grows back and it is ready again
- With [Block Tip](https://github.com/fatlard1993/block-tip), the card names the pinata rather than the sheep inside it, and says whether an indestructible one is ready to smash or recovering

## Hanging one with a command

Both commands are op-only.

- **`/pinata spawn [pos] <config>`**: places a fully configured pinata at the given position (or against the block you're looking at, within 5 blocks), e.g. `hits=5 spread=2.0 indestructible cooldown=60 randomize contents=minecraft:diamond 5, minecraft:gold_ingot 3 | minecraft:emerald 10`
- **`/pinata info <pos>`**: inspects an existing pinata's configuration and remaining state

The config is set per pinata:

- Number of hits required to break (`hits=`, default 5, 1 to 1000)
- Item spread distance (`spread=`, default 0.5, 0 to 10)
- One or more **content sets** (`contents=`, last on the line): comma-separated `item count` entries (count 1 to 64, default 1), with `|` between sets. A word or item it does not know places nothing, and says which
- **Indestructible mode** (`indestructible`): the pinata doesn't break permanently; instead it resets after a cooldown (`cooldown=`, in ticks, default 0, up to 72000), optionally advancing to the next content set each time (in order, or randomized with `randomize`)

For a worked example, [A town's own pinata](docs/town-pinata.md) moves one round town every hour, with fireworks that burst and a miniature inside.

## For server owners

### Village Quests standing

A village offers to put one up from 45 standing with you, high in what Village Quests calls Trusted.

### Pandorical

Pinata goes on the server only, beside [Fabric API](https://modrinth.com/mod/fabric-api), and **[Pandorical](https://github.com/fatlard1993/pandorical) is required there and on every player's client**: the pinata is a new block, and a client without Pandorical has no entry for it. The rainbow sheep is a vanilla sheep named `jeb_`, so it needs nothing.

### Development

Installing is in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
