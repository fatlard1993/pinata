# A town's own pinata

An example of what `/pinata spawn` can do with something to run it: one pinata that turns up somewhere new in town every hour, full of ice cream, pies, drinks, fireworks and other nonsense. It needs no mod of its own. A script sends the commands over rcon, and a timer runs the script.

## The parts

**Hang one full of treats.** `contents=` takes any item by its id, another mod's too:

```
/pinata spawn 100 64 200 hits=8 spread=1.5 contents=minecraft:cake 1, minecraft:cookie 3, minecraft:experience_bottle 5, lets-cook-justfatlard:berry_ice_cream 1
```

**Add what an id alone cannot say.** `contents=` gives plain items, so a rocket from it has no burst. The game's own `/data` adds an entry with a whole item in `Stack`: a firework's colours, a potion's effect, a name. `Item` and `Count` still have to be there.

```
/data modify block 100 64 200 ContentSets[0].Entries append value {Item:"minecraft:firework_rocket",Count:3,Stack:{id:"minecraft:firework_rocket",count:1,components:{"minecraft:fireworks":{flight_duration:1,explosions:[{shape:"star",colors:[I;16769333,16747038],has_twinkle:true}]}}}}
```

**Find open ground.** `/spreadplayers` moves a marker to a random column, and `positioned over motion_blocking_no_leaves` tells whether anything is over it.

**Take the old one away.** `/setblock` it to air. Its sheep goes within a second.

## The script

Save it in the server's folder as `town-pinata.py`, and set the middle of town and the treats at the top. `under {Y + 5}` in `find_spot` keeps it off anything more than a few blocks above the middle; raise it for a town on a hill. It reads the port and password from `server.properties`, where `enable-rcon` has to be `true`.

The treats here come from [Let's Cook](https://github.com/fatlard1993/lets-cook), and the miniature from [Minicraft](https://github.com/fatlard1993/minicraft). Without Let's Cook, take its items out: a pinata with an item the server does not know is not placed. Without Minicraft, the miniature is left out by itself.

It moves the pinata only while somebody is in town, and keeps where it stands in `town-pinata.json`. `python3 town-pinata.py --clear` takes it away.

```python
#!/usr/bin/env python3
"""Moves the town's pinata somewhere new, freshly filled. Run hourly by town-pinata.timer.

  town-pinata.py          move it, if anybody is in town
  town-pinata.py --clear  take it away
"""
import json, os, random, re, socket, struct, sys

# The middle of town, on its ground, and how far from there it may turn up.
X, Y, Z, RADIUS = 100, 64, 200, 48
HITS, SPREAD = 8, 1.5
SERVER = os.path.dirname(os.path.abspath(__file__))
STATE = os.path.join(SERVER, "town-pinata.json")
IN = "execute in minecraft:overworld "
NEAR = f"x={X},y={Y},z={Z},distance=..{RADIUS + 32}"

COOK = "lets-cook-justfatlard:"
# How many different ones of each, how many of each one, and what from.
TREATS = [
    ((2, 3), (1, 1), [COOK + i for i in ("ice_cream", "berry_ice_cream", "melon_ice_cream", "glow_ice_cream", "cookie_ice_cream")]),
    ((2, 3), (1, 1), ["minecraft:pumpkin_pie", "minecraft:cake"] + [COOK + i for i in ("whole_pumpkin_pie", "whole_sweet_berry_pie", "whole_glow_berry_pie", "chocolate_cake")]),
    ((2, 3), (1, 1), [COOK + i for i in ("beer", "mead", "apple_wine", "berry_wine", "glow_berry_wine", "melon_wine", "chorus_wine", "beetroot_vodka", "cactus_juice")]),
    ((1, 2), (1, 1), [COOK + "cheese_bucket", COOK + "smoked_cheese_bucket"]),
    ((2, 3), (1, 3), ["minecraft:cookie"] + [COOK + i for i in ("rock_candy", "caramel_apple", "pretzel")]),
    ((1, 2), (1, 3), ["minecraft:" + i for i in ("snowball", "egg", "slime_ball", "note_block", "carved_pumpkin", "painting")]),
    ((1, 1), (3, 6), ["minecraft:experience_bottle"]),
]
COLORS = [0xDE2B2B, 0xFF8A1E, 0xFFE135, 0x43C443, 0x3F8CFF, 0xA34DE0, 0xFF7AC8, 0xFFFFFF]
MINIATURE = '{pools:[{rolls:1,entries:[{type:"minecraft:item",name:"minicraft-justfatlard:miniature",modifier:{type:"minicraft-justfatlard:found_miniature"}}]}]}'

settings = dict(line.strip().split("=", 1) for line in open(os.path.join(SERVER, "server.properties")) if "=" in line)
sock = socket.create_connection(("127.0.0.1", int(settings["rcon.port"])), timeout=20)


def send(kind, text):
    body = struct.pack("<ii", 1, kind) + text.encode() + b"\0\0"
    sock.sendall(struct.pack("<i", len(body)) + body)
    size, = struct.unpack("<i", take(4))
    reply = take(size)
    if struct.unpack("<i", reply[:4])[0] == -1:
        sys.exit("wrong rcon password")
    return reply[8:-2].decode(errors="replace").strip()


def take(size):
    data = b""
    while len(data) < size:
        more = sock.recv(size - len(data))
        if not more:
            sys.exit("the server hung up")
        data += more
    return data


def cmd(line):
    return send(2, line)


def yes(line):
    return "passed" in cmd(IN + line).lower()


def clear():
    """Takes away the one put up last, if nobody has broken it."""
    try:
        x, y, z = json.load(open(STATE))
    except FileNotFoundError:
        return False
    standing = yes(f"if block {x} {y} {z} pinata:pinata")
    if standing:
        cmd(IN + f"run setblock {x} {y} {z} air")
        cmd(IN + f"run particle minecraft:poof {x}.0 {y + 0.5} {z}.0 0.4 0.3 0.4 0.03 15")
    os.remove(STATE)
    return standing


def find_spot():
    """Natural ground open to the sky, with room to swing and nobody on top of it."""
    cmd(IN + f"run summon minecraft:marker {X} {Y} {Z} {{Tags:[\"town_pinata\"]}}")
    me = "@e[type=minecraft:marker,tag=town_pinata,limit=1]"
    try:
        for _ in range(80):
            cmd(IN + f"run spreadplayers {X} {Z} 0 {RADIUS} under {Y + 5} false {me}")
            at = f"execute as {me} at @s "
            if "passed" not in cmd(at + "positioned over motion_blocking_no_leaves if entity @s[distance=..0.7]").lower():
                continue
            pos = re.findall(r"(-?[\d.]+)d", cmd(f"data get entity {me} Pos"))
            if len(pos) != 3:
                continue
            x, y, z = (int(float(p) // 1) for p in pos)
            ground = any(yes(f"if block {x} {y - 1} {z} {b}") for b in ("#minecraft:dirt", "minecraft:grass_block", "minecraft:snow_block"))
            clear_round = ground and all(any(yes(f"if block {x + dx} {y + dy} {z + dz} {b}") for b in ("#minecraft:air", "minecraft:snow", "minecraft:short_grass"))
                                         for dx, dy, dz in ((0, 0, 0), (0, 1, 0), (1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1)))
            if clear_round and not yes(f"positioned {x} {y} {z} if entity @a[distance=..6]"):
                return x, y, z
    finally:
        cmd("kill @e[type=minecraft:marker,tag=town_pinata]")
    return None


def fill(x, y, z):
    contents = []
    for kinds, each, items in TREATS:
        for item in random.sample(items, min(len(items), random.randint(*kinds))):
            contents.append(f"{item} {random.randint(*each)}")
    said = cmd(IN + f"run pinata spawn {x} {y} {z} hits={HITS} spread={SPREAD} contents={', '.join(contents)}")
    if "Spawned" not in said:
        sys.exit("not placed: " + said)
    entries = f"block {x} {y} {z} ContentSets[0].Entries append value "
    for _ in range(random.randint(3, 5)):
        burst = "{shape:\"%s\",colors:[I;%s],fade_colors:[I;%d],has_trail:%s,has_twinkle:%s}" % (
            random.choice(["small_ball", "large_ball", "star", "burst"]), ",".join(map(str, random.sample(COLORS, 3))),
            random.choice(COLORS), random.choice(["true", "false"]), random.choice(["true", "false"]))
        cmd(IN + "run data modify " + entries + '{Item:"minecraft:firework_rocket",Count:1,Stack:{id:"minecraft:firework_rocket",count:1,'
            'components:{"minecraft:fireworks":{flight_duration:%d,explosions:[%s]}}}}' % (random.randint(1, 2), burst))
    # A miniature nobody built: rolled high overhead, copied in, and the rolled one taken away.
    made = "@e[type=minecraft:item,tag=town_pinata_mini,limit=1]"
    cmd(IN + f"run loot spawn {x} 300 {z} loot {MINIATURE}")
    cmd(IN + f"positioned {x} 300 {z} run tag @e[type=minecraft:item,distance=..12] add town_pinata_mini")
    if "minicraft" in cmd(f"data get entity {made} Item.id"):
        cmd(IN + "run data modify " + entries + '{Item:"minicraft-justfatlard:miniature",Count:1}')
        cmd(IN + f"run data modify block {x} {y} {z} ContentSets[0].Entries[-1].Stack set from entity {made} Item")
    cmd("kill @e[type=minecraft:item,tag=town_pinata_mini]")


def move():
    if not yes(f"if entity @a[{NEAR},gamemode=!spectator]"):
        return "nobody in town"
    spot = find_spot()
    if not spot:
        return "found nowhere to put it"
    moved = clear()
    fill(*spot)
    json.dump(spot, open(STATE, "w"))
    x, y, z = spot
    news = "The pinata has slipped off to another part of town!" if moved else "A pinata has turned up somewhere in town!"
    cmd(IN + f"run tellraw @a[{NEAR}] " + json.dumps({"text": news, "color": "light_purple"}))
    cmd(IN + f"run playsound minecraft:block.note_block.chime block @a[{NEAR}] {x} {y} {z} 3 1")
    return f"pinata at {x} {y} {z}"


send(3, settings["rcon.password"])
# Operators are told of every command otherwise, and so where it went.
told = "true" in cmd("gamerule send_command_feedback")
if told:
    cmd("gamerule send_command_feedback false")
try:
    print(("taken away" if clear() else "none was standing") if "--clear" in sys.argv else move())
finally:
    if told:
        cmd("gamerule send_command_feedback true")
```

## Every hour

With systemd, two files in `~/.config/systemd/user/`. `town-pinata.service`:

```ini
[Unit]
Description=Move the town's pinata somewhere new

[Service]
Type=oneshot
ExecStart=/usr/bin/python3 %h/minecraft-server/town-pinata.py
```

and `town-pinata.timer`:

```ini
[Unit]
Description=The town's pinata moves every hour

[Timer]
OnCalendar=hourly

[Install]
WantedBy=timers.target
```

Then `systemctl --user enable --now town-pinata.timer`. With cron, one line does it: `0 * * * * python3 ~/minecraft-server/town-pinata.py`.
