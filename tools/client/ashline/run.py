"""Run from a desktop session with the development dependencies already cached."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import os
import argparse
import re

SURVIVAL = ("survival","charcoal","paper","firstbreath","geode","iron","foundation","shaft","ascent","bullion","mint","core","provisions","grotto","hunt","soul")
PREVIOUS = dict(zip(SURVIVAL[1:], SURVIVAL))

parser = argparse.ArgumentParser()
parser.add_argument("scenario", nargs="?", choices=[*SURVIVAL,"dose","guard","patch","sail","blade","lens","alloy","trial","fishing","fauna","divert","mudtrail","glazesmall","glazebig","chimesave","chime","stepdesk","bowdesk","hookdesk","jawdesk","tongsdesk","silkdesk","wetdesk","bridgedesk","handdesk","splitdesk","darkdesk","desk","stations","brine","winter","course","index","waterupdate","water","treasures","flamebrew","flameshore","flamepond","flamesave","flame","ashline", "bank", "forge", "pot", "pan", "inner", "veil", "watch", "watchsave", "pole", "plumb", "buoy", "keel", "ground", "shell", "reader", "library"], default="ashline")
parser.add_argument("--resume")
args = parser.parse_args()
scenario = args.scenario
locale = os.environ.get("COFIRE_TEST_LANGUAGE", "en_us" if scenario in ("treasures","waterupdate","index","course","winter","brine") else "zh_cn")
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
GRADLE = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
source = ROOT / "run/gametestserver/gametestworld"
subprocess.run([str(GRADLE), "runGameTestServer", "--offline"], cwd=ROOT, check=True)
parent = ROOT / "build/client-smoke"
parent.mkdir(parents=True, exist_ok=True)
work = Path(tempfile.mkdtemp(prefix=scenario+"-", dir=parent))
print(work, flush=True)
game = work / "run"
world = game / "saves/AshLine"
world.mkdir(parents=True)
if scenario == "fishing":
    pack = world / "datapacks/salmon_trial"
    loot = pack / "data/minecraft/loot_table/gameplay"
    loot.mkdir(parents=True)
    (pack / "pack.mcmeta").write_text('{"pack":{"description":"Fishing trial","min_format":94,"max_format":120}}')
    (loot / "fishing.json").write_text('{"type":"minecraft:fishing","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:salmon"}]}]}')
if scenario in PREVIOUS:
    prior = PREVIOUS[scenario]
    if not re.fullmatch(prior+r"-[a-z0-9_]+",args.resume or ""):
        parser.error("--resume must name an isolated survival run")
    previous = parent / args.resume
    if f"CLIENT_SMOKE_PASS scenario={prior}" not in (previous/"client.log").read_text("utf8",errors="replace"):
        parser.error("survival stage incomplete")
    shutil.copytree(previous/"run/saves/AshLine",world,dirs_exist_ok=True,ignore=shutil.ignore_patterns("session.lock"))
else:
    shutil.copy2(source / "level.dat", world)
    shutil.copytree(source / "data", world / "data")
if scenario == "survival":
    # Only the fresh smoke world is changed. No chunks or players are imported.
    import nbtlib as nbt
    level = nbt.load(world / "level.dat")
    data = level["Data"]
    data.update(GameType=nbt.Int(0), allowCommands=nbt.Byte(0), initialized=nbt.Byte(0), Time=nbt.Long(0))
    data.pop("spawn", None)
    level.save()
    settings = nbt.load(world / "data/minecraft/world_gen_settings.dat")
    settings["data"].update(seed=nbt.Long(1), generate_structures=nbt.Byte(1), bonus_chest=nbt.Byte(0))
    settings["data"]["dimensions"]["minecraft:overworld"]["generator"] = nbt.parse_nbt(
        '{type:"minecraft:noise",settings:"minecraft:overworld",biome_source:{type:"minecraft:multi_noise",preset:"minecraft:overworld"}}')
    settings.save()
    clocks = nbt.load(world / "data/minecraft/world_clocks.dat")
    for clock in clocks["data"].values():
        clock["total_ticks"] = nbt.Long(0)
    clocks.save()
if scenario in SURVIVAL:
    import nbtlib as nbt
    rules = nbt.load(world / "data/minecraft/game_rules.dat")
    rules["data"]["minecraft:spawn_mobs"] = nbt.Byte(1)
    rules["data"]["minecraft:advance_weather"] = nbt.Byte(1)
    rules.save()
(game / "options.txt").write_text("lang:"+locale+"\ntutorialStep:none\nrenderDistance:5\nsimulationDistance:5\nonboardAccessibility:false\nguiScale:2\n", encoding="utf8")
src = work / "src/dev/codex/clienttest"
src.mkdir(parents=True)
shutil.copy2((HERE / "dose" if scenario=="dose" else HERE) / "ClientSmokeProbe.java", src)
init = work / "client-smoke.init.gradle"
def launch(mode, logfile):
    init.write_text((HERE / "probe.init.gradle.in").read_text().replace("@SCENARIO@", mode).replace("@WORK@", work.relative_to(ROOT).as_posix()))
    log = work / logfile
    with log.open("wb") as out:
        subprocess.run([str(GRADLE), "-I", str(init), "runClient", "--offline", "--no-configuration-cache"],
                       cwd=ROOT, stdout=out, stderr=subprocess.STDOUT, check=True)
    result = log.read_bytes()
    if f"CLIENT_SMOKE_PASS scenario={mode}".encode() not in result or b"CLIENT_SMOKE_FAIL" in result:
        raise SystemExit(f"Client probe failed. See {log}")

launch(scenario, "client.log")
if scenario=="chimesave":
    launch("chimeresume", "resume.log")
    def blank_record(filename):
        match = re.search(rb"CHIME_RECORD ([0-9a-f-]+) ([0-9]+) ([0-9]+)", (work / filename).read_bytes())
        if not match:
            raise SystemExit("Missing chime record in "+filename)
        return match[1], int(match[2]), int(match[3])
    before, after = blank_record("client.log"), blank_record("resume.log")
    if before[:2]!=after[:2] or not before[2]<after[2]<after[1]:
        raise SystemExit(f"Chime repair did not survive restart: {before} -> {after}")
if scenario=="flamesave":
    launch("flameresume", "resume.log")
    def flame_player(log):
        return re.search(rb"FLAME_PLAYER ([0-9a-f-]+)", (work / log).read_bytes())[1]
    if flame_player("client.log") != flame_player("resume.log"):
        raise SystemExit("Different player after restart")
if scenario=="watchsave":
    launch("watchresume", "resume.log")
    def checkpoint(logfile, marker):
        raw = (work / logfile).read_bytes()
        match = re.search(marker + rb" ([0-9a-f-]+) Ledger\[ticks=(\d+), (.*?)\]", raw)
        if not match:
            raise SystemExit(f"Missing ledger checkpoint in {logfile}")
        return match[1], int(match[2]), match[3]
    before = checkpoint("client.log", b"WATCH_SAVE")
    after = checkpoint("resume.log", b"WATCH_RESUME")
    if before[0]!=after[0] or before[2]!=after[2] or not 0 < before[1]-after[1] < 200:
        raise SystemExit(f"Restored a different player or inconsistent shift: {before}, {after}")
frames = {
    "blade": ("flags","preview","storm","result"),
    "lens": ("grind","polish","align","eye","mark","compare"),
    "alloy": ("solder","repair","heat","fold","alloy","temper"),
    "trial": ("storm","early","echo","repeat"),
    "index": ("all","vision","spring","resume","brook","shore","pond"),
    "flamebrew": ("study","gift","heat","pill"),
    "flamesave": ("study","gift","rest","recalled","limit","over"),
    "flame": ("study","gift"),
    "treasures": ("first","second"),
    "reader": ("cover","contents","chapter"),
    "library": ("cover","chapter","survival","last","remedies","quench","stream","marsh"),
    "ground": ("route","wet","ready","armed"),
    "shell": ("route","wet","ready","armed"),
    "keel": ("register","moored"),
    "buoy": ("lash","empty","marker","off"),
    "plumb": ("lash","empty","pole","depth"),
    "pole": ("lash","empty","pole","depth"),
    "watchsave": ("reserved","second","restored","withdrawn","eaten","closed"),
    "watch": ("reserved","skipped","second","closed"),
    "veil": ("hidden","alert"),
    "soul": ("ready","soul","storm","after"),
    "hunt": ("hunt","pearl"),
    "grotto": ("woods","entrance"),
    "provisions": ("steak","surface"),
    "core": ("ready","core"),
    "mint": ("ingots","block"),
    "bullion": ("gold","raw"),
    "ascent": ("stairs","pickaxe"),
    "shaft": ("vein","smelt"),
    "foundation": ("ready","foundation"),
    "iron": ("ore","ingots","ringing"),
    "geode": ("crystal","lianqi"),
    "firstbreath": ("pasture","hide","book","breath"),
    "paper": ("pack","sea","cane","sheets"),
    "charcoal": ("wood","pick","stone","coal"),
    "survival": ("spawn","timber","table","recipes"),
    "dose": tuple(f"{phase}-{i}" for i in range(3) for phase in ("hold","stop","dose")),
    "guard": ("loaded","rain","delivered","wet"),
    "patch": ("sealed","saved","quay","wreck"),
    "sail": ("survey","downwind","returned","mended"),
    "mudtrail": ("bare","tracks","clear"),
    "wetdesk": ("sheet","backflow","repair","proof","wet","result"),
    "chimesave": ("polish","mistune","repair","restored","echo","finished"),
    "chime": ("channel","interrupted","rescue","healed","banner","pagoda","ward"),
    "stepdesk": ("beat","jump","spring","heel","boots","brace","timing","wetfeet"),
    "bowdesk": ("silk","silver","ear","string","tension","seal","aim","pin"),
    "hookdesk": ("heat","press","cool","edge","blade","pull"),
    "jawdesk": ("settle","frost","reverse","tool","loaded","held","moved","set_down"),
    "tongsdesk": ("loaded","held","moved","set_down"),
    "silkdesk": ("sheet","proof","wet","result"),
    "bridgedesk": ("sheet","proof","wet","result"),
    "handdesk": ("sheet","proof","wet","result"),
    "splitdesk": ("sheet","bridge","wet","narrow","outlet","fork"),
    "darkdesk": ("sheet","trace"),
    "desk": ("sheet","trace"),
    "stations": ("raised","closed"),
    "fishing": ("wax","rest","bladder","salmon"),
    "fauna": ("brush","spent","rescue","locked"),
    "divert": ("line","confirmed","salt","spent"),
    "brine": ("shore","filled"),
    "winter": ("chill","thaw","ward","expired"),
    "course": ("report","done"),
    "inner": ("focus","report"),
    "forge": ("west","plastic","bent","first","hold","preview","cooled","west_load","balance","sword"),
    "bank": ("route","wet","aboard","landed"),
    "ashline": ("route","wet","ready","wall"),
}
frames["flameshore"]=frames["flamepond"]=frames["flamebrew"]+("trace",)
frames["glazesmall"]=frames["glazebig"]=("bare","line","cold","hot","flow","washed")
frames["waterupdate"] = ("preview","updated","cooled","sword")
frames["water"] = frames["forge"]
names = frames.get(scenario, ("bent","cooled","west_load","balance","sword","set","extra","dose"))
preview = Image.new("RGB", (960, 300*((len(names)+1)//2)))
for i, name in enumerate(names):
    with Image.open(game / f"screenshots/{name}.png") as frame:
        frame.load()
        preview.paste(frame.resize((480, 300)), (i % 2 * 480, i // 2 * 300))
preview.save(work / "preview.png")
if scenario in ("glazebig", "glazesmall"):
    # Sample the front wall at fixed aim, above the fire and away from the chat.
    bounds = (456, 190, 504, 283) if scenario == "glazebig" else (468, 307, 492, 331)
    def wall(name):
        with Image.open(game / f"screenshots/{name}.png") as frame:
            return frame.convert("RGB").resize((960,600)).crop(bounds)
    bare = wall("bare")
    for name, matches in (
        ("line", lambda r,g,b: min(r,g,b)>100 and max(r,g,b)-min(r,g,b)<45),
        ("cold", lambda r,g,b: b>80 and b>r+45 and g>r+25),
        ("hot", lambda r,g,b: r>90 and r>g+55 and r>b+55),
    ):
        current = wall(name)
        pixels = [(x,y) for y in range(current.height) for x in range(current.width)
                  if matches(*current.getpixel((x,y))) and not matches(*bare.getpixel((x,y)))]
        rows = len({y for x,y in pixels})
        print("Glaze", name, len(pixels), "pixels across", rows, "rows")
        if len(pixels)<24 or rows<8:
            raise AssertionError(f"Glaze line not visible: {name}")
if scenario == "jawdesk":
    # Same aim for both frames. Exclude chat, notifications and smoke from the west bench.
    white = []
    for x in (0, 480):
        area = preview.crop((x+198, 108, x+282, 150))
        white.append(sum(min(rgb[:3]) > 170 for rgb in getattr(area, "get_flattened_data", area.getdata)()))
    print("Glaze before and after settling", white)
    if white[1] < white[0]+15:
        raise AssertionError(f"White layer not visible above the cauldron: {white}")
if scenario == "mudtrail":
    counts = []
    for name in ("bare", "tracks", "clear"):
        with Image.open(game / f"screenshots/{name}.png") as frame:
            # Central strip of mud, excluding sky, chat, held items and the hotbar.
            area = frame.convert("RGB").resize((1280, 800)).crop((530, 200, 750, 630))
            counts.append(sum(g > 85 and g-r > 25 and b-r > 20 for r,g,b in getattr(area, 'get_flattened_data', area.getdata)()))
    if counts[1] < max(counts[0], counts[2]) + 30 or counts[2] > counts[0] + 10:
        raise AssertionError(f"Mudtrail particles missing or lingering: {counts}")
    print("Mudtrail cyan pixels", counts)
if scenario == "splitdesk":
    # Positions in the 480x300 frames. Exclude the gold tip and static red ink.
    for shot, x, y, flow in [
        ("bridge", 243, 136, True), ("wet", 233, 150, False),
        ("narrow", 269, 150, False), ("outlet", 279, 150, True),
        ("fork", 222, 125, True), ("fork", 220, 174, True)
    ]:
        i = names.index(shot)
        u, v = x + (i % 2)*480, y + (i // 2)*300
        area = preview.crop((u-11, v-10, u+11, v+10))
        pixels = getattr(area, "get_flattened_data", area.getdata)()
        count = sum((g-r > 24 and b-r > 12 and g > 80) if flow else
                    (r > 192 and r-g > 95 and g-b > 14) for r,g,b in pixels)
        print(shot, x, y, count)
        if count < 4:
            raise AssertionError(f"Missing trial light in {shot} near {x}, {y}")
if scenario == "darkdesk":
    # Compare against the blank sheet so dark desk trim and the crosshair cannot pass.
    blank = preview.crop((0, 0, 480, 300))
    inked = preview.crop((480, 0, 960, 300))
    for x, y in [(212, 161), (214, 139), (224, 139), (250, 161), (269, 169)]:
        changed = sum(min(blank.getpixel((u, v))) > 125 and max(inked.getpixel((u, v))) < 95
                      for u in range(x - 5, x + 6) for v in range(y - 3, y + 4))
        if changed < 8:
            raise AssertionError(f"Missing dark stroke near {x}, {y}: {changed} pixels")
print("Verified", scenario, "Review", work / "preview.png")
