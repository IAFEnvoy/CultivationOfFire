import json, zipfile, hashlib, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
station_assets = ROOT / "src/main/resources/assets/cofire"
station_data = ROOT / "src/main/resources/data/cofire"
# Ingredient order cannot disambiguate shapeless recipes.
shapeless = {}
for recipe_file in (station_data / "recipe").rglob("*.json"):
    recipe = json.loads(recipe_file.read_text("utf8"))
    if recipe.get("type") == "minecraft:crafting_shapeless" and "neoforge:conditions" not in recipe:
        inputs = tuple(sorted(json.dumps(i, sort_keys=True) for i in recipe["ingredients"]))
        assert inputs not in shapeless, f"Duplicate shapeless inputs: {shapeless[inputs]} and {recipe_file}"
        shapeless[inputs] = recipe_file

# Ores in inventory use their full block mesh. Harvested materials have separate IDs.
for ore in ("cinnabar_ore", "ringing_ore", "ore_bolt"):
    item = json.loads((station_assets / f"items/{ore}.json").read_text("utf8"))
    assert item["model"]["model"] == f"cofire:block/{ore}", ore
for layer in ("flame_egg", "flame_heart"):
    sprite = station_assets / f"textures/item/{layer}.png"
    assert sprite.read_bytes()[16:24] == bytes.fromhex("00000010 00000080"), layer
    assert json.loads(sprite.with_suffix(".png.mcmeta").read_text("utf8"))["animation"]["frametime"] == 2
for station, variants in {"berry_still":24, "great_still":24, "lotus_furnace":4, "great_furnace":54, "wide_drying_rack":14}.items():
    for path in (station_data/f"recipe/{station}.json", station_data/f"loot_table/blocks/{station}.json",
                 station_assets/f"items/{station}.json", station_assets/f"models/item/{station}.json"):
        json.loads(path.read_text("utf8"))
    states = json.loads((station_assets/f"blockstates/{station}.json").read_text("utf8"))["variants"]
    assert len(states) == variants, station
    for model_id in {v["model"] for v in states.values()}:
        path = station_assets/"models"/(model_id.removeprefix("cofire:")+".json")
        model = json.loads(path.read_text("utf8"))
        for box in model["elements"]:
            # Furnace and still bases extend down over the heat source.
            lower = (0, -16, 0) if station.endswith(("_still", "_furnace")) else (0, 0, 0)
            assert all(lo <= x < y <= 16 for lo,x,y in zip(lower,box["from"],box["to"],strict=True)), path
            for face in box["faces"].values():
                assert all(0 <= x <= 16 for x in face.get("uv", [])), path
                tex = model["textures"][face["texture"].removeprefix("#")]
                assert (station_assets/"textures"/(tex.removeprefix("cofire:")+".png")).exists(), tex

required = [
    ROOT / "src/main/resources/data/cofire/cofire/flame/ember_lotus.json",
    ROOT / "src/main/resources/data/cofire/cofire/flame/star_sand.json",
    ROOT / "src/main/resources/data/cofire/advancement/cinnabar.json",
    ROOT / "src/main/resources/data/cofire/advancement/survey.json",
    ROOT / "src/main/resources/data/cofire/advancement/flame_ember.json",
    ROOT / "src/main/resources/data/cofire/advancement/flame_star_sand.json",
    ROOT / "src/main/resources/data/cofire/advancement/flame_frost_marrow.json",
]
for path in required:
    json.loads(path.read_text(encoding="utf-8"))

for name, expected in (("flame_star_sand.json", {"end_stone", "sea_lantern"}), ("flame_frost_marrow.json", {"packed_ice", "soul_lantern"})):
    advancement = json.loads((ROOT / "src/main/resources/data/cofire/advancement" / name).read_text(encoding="utf-8"))
    assert advancement.get("parent") == "cofire:guide/flame", f"{name}: parent mismatch"
    display = advancement.get("display", {})
    assert display.get("title", {}).get("translate") and display.get("description", {}).get("translate"), f"{name}: missing guidance text"
    assert display.get("hidden") is False, f"{name}: route must be visible"
    assert display.get("frame") == "task", f"{name}: route frame mismatch"
    assert display.get("show_toast") is True and display.get("announce_to_chat") is False, f"{name}: display flags mismatch"
    assert display.get("icon", {}).get("id") in ("minecraft:sea_lantern", "minecraft:soul_lantern"), f"{name}: icon mismatch"
    assert sorted(advancement["requirements"]) == sorted([k] for k in expected), f"{name}: route requirements mismatch"
    criteria = advancement.get("criteria", {})
    assert len(criteria) == 2, f"{name}: expected two material criteria"
    assert set(criteria) == expected, f"{name}: criteria keys mismatch"
    for key, criterion in criteria.items():
        assert criterion.get("trigger") == "minecraft:inventory_changed", f"{name}: {key} trigger mismatch"
        item = criterion.get("conditions", {}).get("items", [{}])[0].get("items")
        assert isinstance(item, str), f"{name}: {key} item must be a string"
        assert item == f"minecraft:{key}", f"{name}: {key} item mismatch"

route_dir = ROOT / "src/main/resources/data/cofire/advancement/guide"
route_expectations = {
    "natural_wood.json": "cofire:guide/start",
    "natural_pickaxe.json": "cofire:guide/natural_wood",
    "natural_furnace.json": "cofire:guide/natural_pickaxe",
    "natural_manual.json": "cofire:guide/natural_furnace",
    "meditate.json": "cofire:guide/natural_manual",
    "natural_iron.json": "cofire:guide/natural_furnace",
    "natural_iron_pickaxe.json": "cofire:guide/natural_iron",
    "natural_nether.json": "cofire:guide/natural_iron_pickaxe",
}
for filename, parent in route_expectations.items():
    path = route_dir / filename
    assert path.exists(), f"missing natural route advancement: {filename}"
    advancement = json.loads(path.read_text(encoding="utf-8"))
    assert advancement.get("parent") == parent, f"{filename}: parent mismatch"
    display = advancement.get("display", {})
    assert display.get("title", {}).get("translate") and display.get("description", {}).get("translate"), f"{filename}: missing guidance text"
    assert display.get("announce_to_chat") is False, f"{filename}: noisy route"
flame_dir = ROOT / "src/main/resources/data/cofire/cofire/flame"
flames = list(flame_dir.glob("*.json"))
assert len(flames) == 100, f"expected 100 flames, got {len(flames)}"
expected_flame_files = {"rain.json", "cicada.json", "tide.json", "marrow.json", "ember_lotus.json", "star_sand.json", "frost_marrow.json"}
assert expected_flame_files.issubset({path.name for path in flames}), "missing core flame file"
flame_names = []
colors, sites, builds = set(), set(), set()
required = [*required, *flames, flame_dir.parents[1] / "advancement/guide/hundred_flames.json"]
for path in flames:
    data = json.loads(path.read_text(encoding="utf-8"))
    for field in ("name", "foundation", "neighbor", "moisture", "vents", "temperature", "rate", "boost", "steady", "rescue"):
        assert field in data, f"{path.name}: missing {field}"
    assert isinstance(data["name"], str) and data["name"].strip(), f"{path.name}: empty name"
    flame_names.append(data["name"])
    colors.add(data["color"])
    sites.add((data["foundation"], data["neighbor"]))
    gift = data["gift"]
    tier = gift["tier"]
    assert 1 <= tier <= 5 and gift["required"] == [0, 3, 10, 24, 45][tier - 1]
    study = gift["study"]
    assert study["realm"] == "cofire:" + ["lianqi","zhuji","jindan","yuanying","huashen"][tier-1]
    assert study["practice"] == [0,2,4,8,12][tier-1]
    assert study["craft"] in {"FORGING","ALCHEMY","INSCRIPTION"}
    assert study["affinity"] in {"cofire:wick","cofire:mud","cofire:sight","cofire:surf"}
    powers = gift["powers"]
    assert 1 <= len(powers) <= 2 and len({p["kind"] for p in powers}) == len(powers)
    assert all(6*(tier-1) < p["strength"] <= 6*tier for p in powers)
    builds.add(tuple(sorted((p["kind"], p["strength"]) for p in powers)))
    for field in ("foundation", "neighbor"):
        assert isinstance(data[field], str) and ":" in data[field], f"{path.name}: invalid {field} id"
    assert len(data["vents"]) == 3 and set(data["vents"]) <= {"E", "W"}, f"{path.name}: invalid vents"
    for field in ("moisture", "steady", "rescue"):
        assert isinstance(data[field], bool), f"{path.name}: {field} must be boolean"
    if "reveal" in data:
        assert isinstance(data["reveal"], bool), f"{path.name}: reveal must be boolean"
    assert 1 <= data["temperature"] <= 2000 and 1 <= data["rate"] <= 40
    assert 0 <= data["boost"] <= 100
    costs = data.get("bond_costs", [])
    assert isinstance(costs, list), f"{path.name}: bond_costs must be a list"
    for cost in costs:
        assert cost.get("type") == "saturn:resource", f"{path.name}: unsupported bond cost"
        assert isinstance(cost.get("resource"), str) and cost["resource"], f"{path.name}: missing bond resource"
        assert isinstance(cost.get("amount"), int) and cost["amount"] > 0, f"{path.name}: invalid bond amount"
assert len(colors) == len(sites) == len(builds) == 100
assert len(flame_names) == len(set(flame_names)), "duplicate flame names"

adv_dir = route_dir.parent
for path in adv_dir.rglob("*.json"):
    required.append(path)
    parent = json.loads(path.read_text(encoding="utf-8")).get("parent", "")
    if parent.startswith("cofire:"):
        assert (adv_dir / (parent.split(":")[1] + ".json")).is_file(), (path, parent)
challenge = json.loads((route_dir / "seven_flames.json").read_text(encoding="utf-8"))
assert sorted(challenge["requirements"]) == sorted([Path(f).stem] for f in expected_flame_files)
for key, criterion in challenge["criteria"].items():
    assert criterion == {"trigger":"cofire:capture_flame", "conditions":{"definition":"cofire:"+key}}

lang = json.loads((ROOT / "src/main/resources/assets/cofire/lang/zh_cn.json").read_text(encoding="utf-8"))
en_lang = json.loads((ROOT / "src/main/resources/assets/cofire/lang/en_us.json").read_text(encoding="utf-8"))
notes_file = ROOT / "src/main/resources/data/cofire/recipe/field_notes.json"
notes = json.loads(notes_file.read_text(encoding="utf-8"))["result"]
assert notes == {"id":"cofire:field_notes"}
english = json.loads((ROOT / "tools/field_notes_en.json").read_text(encoding="utf-8"))
chinese = json.loads((ROOT / "tools/field_notes_zh.json").read_text(encoding="utf-8"))
assert all(table.get("cofire.notes.menu.0") for table in (lang,en_lang))
assert set(english) == {str(n) for n in range(1,len(chinese)+1)}, "missing or extra English book pages"
for number, page_text in english.items():
    title, separator, body = page_text.partition("\n\n")
    assert title.strip() and separator and body.strip(), f"empty book section {number}"
    assert not re.search(r"[\u4e00-\u9fff]",page_text), f"Chinese in English notes {number}"
# Written books in existing saves still reference the old title and body keys.
for number, zh in enumerate(chinese,1):
    for table, expected in ((lang, zh), (en_lang, english[str(number)])):
        key = f"cofire.notes.{number}."
        assert table[key+"title"] + table[key+"body"] == expected, key
for path in route_dir.parent.rglob("*.json"):
    display = json.loads(path.read_text(encoding="utf-8")).get("display")
    if not display:
        continue
    for field in ("title", "description"):
        part = display[field]
        assert isinstance(part, dict) and part.get("translate"), f"{path}: untranslated {field}"
        key = part["translate"]
        assert lang.get(key) and en_lang.get(key), f"{path}: missing bilingual {key}"
        assert not any("\u4e00" <= c <= "\u9fff" for c in en_lang[key]), f"{path}: Chinese in English {key}"
assert len([key for key in lang if key.startswith("flame.cofire.")]) == 100
for path in flames:
    key = "flame.cofire." + path.stem
    flame_name = json.loads(path.read_text(encoding="utf-8"))["name"]
    assert lang.get(key) == flame_name, f"missing Chinese flame name: {key}"
    assert en_lang.get(key), f"missing English flame name: {key}"
    definition = json.loads(path.read_text(encoding="utf-8"))
    for material in (definition["foundation"], definition["neighbor"], definition["gift"]["offering"]):
        hint = "cofire.source." + material.replace(":", ".").replace("/", ".")
        assert lang.get(hint) and en_lang.get(hint), (path, hint)
for key in ("item.cofire.cinnabar", "mxt.talisman.cofire.survey", "item.cofire.glass_sedge"):
    assert key in lang, key

for key in ("foundation", "golden_core", "nascent_soul"):
    for registry in ("cofire/formula", "mxt/pill"):
        required.append(ROOT / "src/main/resources/data/cofire" / registry / (key + ".json"))
    assert "mxt.pill.cofire." + key in lang

reader_lang = ROOT / "src/main/resources/assets/handbook/lang"
reader_zh, reader_en = [json.loads((reader_lang / (locale+".json")).read_text(encoding="utf-8"))
                        for locale in ("zh_cn","en_us")]
assert reader_zh.keys() == reader_en.keys()
translations = en_lang | reader_en
for source in (ROOT / "src/main/java").rglob("*.java"):
    text = source.read_text(encoding="utf-8")
    for key in re.findall(r"Component\.translatable\(\s*\"([^\"]+)\"", text):
        if key.endswith("."):
            assert any(k.startswith(key) for k in translations), key
            continue
        assert key in translations, f"missing translation key referenced by {source.relative_to(ROOT)}: {key}"

if len(sys.argv) > 1:
    jar = Path(sys.argv[1])
else:
    version = re.search(r"(?m)^mod_version=(.+)$", (ROOT / "gradle.properties").read_text()).group(1).strip()
    jar = ROOT / f"build/libs/cofire-{version}.jar"
assert jar.exists(), jar
def audit_routes(archive):
    seen = {}
    for name in sorted(archive.namelist()):
        if not name.startswith("data/cofire/cofire/script_pattern/") or not name.endswith(".json"):
            continue
        text = json.loads(archive.read(name))["strokes"]
        if ":" not in text:
            assert (3, text) not in seen, name
            seen[3, text] = name
            continue
        size, pairs = text.split(":")
        n = int(size)
        runs = pairs.split(" / ")
        assert n in (6, 9) and len(runs) <= 5 and sum(len(run.split()) for run in runs) <= 12, name
        for run in runs:
            assert re.fullmatch(r"[1-9]{2}( [1-9]{2}){1,11}", run), name
            cells = [(int(a)-1, int(b)-1) for a,b in run.split()]
            assert all(max(pt) < n for pt in cells), name
            assert all(max(abs(x-u), abs(y-v)) == 1 for (x,y),(u,v) in zip(cells,cells[1:])), name
        path = tuple(None if pair == "/" else (int(pair[0])-1, int(pair[1])-1) for pair in pairs.split())
        for _ in range(4):
            for variant in (path, tuple(None if p is None else (n-1-p[0],p[1]) for p in path)):
                for (grid, old), other in seen.items():
                    if grid == n:
                        length = min(len(old),len(variant))
                        assert old[:length] != variant[:length], (name, other, "shared route or prefix")
            path = tuple(None if p is None else (n-1-p[1],p[0]) for p in path)
        seen[n, path] = name


with zipfile.ZipFile(jar) as archive:
    audit_routes(archive)
    names = archive.namelist()
    assert "cofire/catalog.tsv" not in names
    zh = json.loads(archive.read("assets/cofire/lang/zh_cn.json"))
    en = json.loads(archive.read("assets/cofire/lang/en_us.json"))
    assert json.loads(archive.read("data/cofire/recipe/field_notes.json"))["result"] == notes
    item_keys = [path.removeprefix("assets/cofire/items/")[:-5].replace("/", ".")
                 for path in names if path.startswith("assets/cofire/items/") and path.endswith(".json")]
    for source, packaged in ((lang, zh), (en_lang, en)):
        labels = {}
        for key in item_keys:
            label = packaged.get("item.cofire." + key, packaged.get("block.cofire." + key))
            assert label and label.strip(), f"missing item name: {key}"
            assert label not in labels, f"ambiguous item name {label}: {labels[label]}, {key}"
            labels[label] = key
        for key, value in source.items():
            if key.startswith("cofire.notes."):
                assert packaged.get(key) == value, f"outdated notes in jar: {key}"
    assert 'displayName="Cultivation of Fire"' in archive.read("META-INF/neoforge.mods.toml").decode()
    assert all(v.startswith("Cultivation of Fire · ") for k,v in en.items() if k.startswith("itemGroup.cofire."))
    assert all(isinstance(v, str) and v.strip() for v in en.values()), "English language contains an empty translation"
    assert en["item.cofire.find_sky_iron"] == "Tribulation Eye Darksteel"
    assert en["item.cofire.g_staff"] == "Sparing Staff"
    for image in names:
        if image.startswith("assets/cofire/textures/") and image.endswith(".png"):
            header = archive.read(image)
            assert header.startswith(b"\x89PNG\r\n\x1a\n"), image
            width = int.from_bytes(header[16:20], "big")
            height = int.from_bytes(header[20:24], "big")
            metadata_path = image + ".mcmeta"
            if width != height:
                assert metadata_path in names, f"non-square texture needs animation metadata: {image}"
            if metadata_path in names:
                section = json.loads(archive.read(metadata_path)).get("animation")
                assert isinstance(section, dict), f"missing animation section: {metadata_path}"
                assert isinstance(section.get("frametime", 1), int) and section.get("frametime", 1) > 0, metadata_path
                frame_width = section.get("width", min(width, height))
                frame_height = section.get("height", frame_width)
                assert isinstance(frame_width, int) and isinstance(frame_height, int), metadata_path
                assert frame_width > 0 and frame_height > 0, metadata_path
                assert width % frame_width == 0 and height % frame_height == 0, metadata_path
                frame_count = width // frame_width * (height // frame_height)
                frames = section.get("frames")
                if isinstance(frames, list):
                    for frame in frames:
                        index = frame if isinstance(frame, int) else frame.get("index") if isinstance(frame, dict) else None
                        assert isinstance(index, int) and 0 <= index < frame_count, f"invalid animation frame in {metadata_path}"
    for path in (flame_dir.parent / "formula").glob("*.json"):
        definition = json.loads(path.read_text(encoding="utf-8"))
        key = "formula_hint.cofire." + path.stem
        assert zh.get(key) == definition["hint"] and en.get(key), key
        if "conflict" in definition:
            remedy = "formula_remedy.cofire." + path.stem
            assert zh.get(remedy) == definition["conflict"]["hint"] and en.get(remedy), remedy
        assert "mxt.pill." + definition["result"].replace(":", ".") in en, path
    for key in en:
        if key.startswith("effect.cofire."):
            icon = "assets/cofire/textures/mob_effect/" + key.removeprefix("effect.cofire.") + ".png"
            assert icon in names, f"Missing effect icon: {icon}"
    assert zh == lang and en == en_lang, "Jar contains outdated translations"
    for key in zh:
        assert zh[key].count("%s") == en[key].count("%s"), key
    assert set(zh) == set(en), "English language keys diverge from Chinese language keys"
    for name in names:
        if name.startswith("data/cofire/cofire/script_pattern/") and name.endswith(".json"):
            requirement = json.loads(archive.read(name)).get("requirement")
            if requirement is not None:
                assert requirement.startswith("cofire.paper.") and requirement in en, name
    for source in (ROOT / "src/main/java").rglob("*.java"):
        code = source.read_text(encoding="utf-8")
        assert not re.search(r'Component\.literal\([^\n]*[\u4e00-\u9fff]', code), source
    assert not any(re.search(r"[\u4e00-\u9fff]", str(en[key])) for key in zh), "English language contains CJK text"
    assert not any("CultivationOfFire" in str(value) or "Cofire ·" in str(value) for value in en.values()), "English brand text is abbreviated"
    for metadata in names:
        if metadata.endswith(".png.mcmeta"):
            image = metadata.removesuffix(".mcmeta")
            assert image in names, f"animation metadata has no image {image}"
            json.loads(archive.read(metadata))
    for model in names:
        if not model.startswith("assets/cofire/models/") or not model.endswith(".json"):
            continue
        definition = json.loads(archive.read(model))
        for texture in definition.get("textures", {}).values():
            if isinstance(texture, str) and texture.startswith("cofire:"):
                image = "assets/cofire/textures/" + texture.split(":", 1)[1] + ".png"
                assert image in names, f"{model} references missing {image}"
                assert archive.read(image).startswith(b"\x89PNG\r\n\x1a\n"), image
    forbidden = [n for n in names if any(x in n for x in ("cofiretest", "cofire_test", "ClientSmokeProbe"))]
    assert not forbidden, forbidden
    for path in required:
        rel = path.relative_to(ROOT / "src/main/resources").as_posix()
        assert rel in names and archive.read(rel) == path.read_bytes(), rel

catalog_path = ROOT / "src/testMod/resources/cofire_test/expected-entries.tsv"
catalog_rows = [line.split("\t") for line in catalog_path.read_text(encoding="utf-8").splitlines()]
assert len(catalog_rows) == 680, len(catalog_rows)
assert len({row[1] for row in catalog_rows}) == 680
assert sum(row[0] == "item" for row in catalog_rows) == 572
assert sum(row[0] == "block" and row[3] == "plants" for row in catalog_rows) == 84
assert sum(row[0] == "block" and row[3] == "veins" for row in catalog_rows) == 24
mapping = (ROOT / "docs/注册映射.tsv").read_text(encoding="utf-8").splitlines()
assert len(mapping) == 681
for line,row in zip(mapping[1:],catalog_rows,strict=True):
    kind,old,new,category,name=line.split("\t")
    assert (kind,new,category,name)==(row[0],"cofire:"+row[1],row[3],row[4]),line
    if kind=="item":
        assert "/" not in row[1] and old.startswith("kubejs:rbc/"),line
for folder in ("items","models/item","textures/item"):
    assert not any(n.startswith(f"assets/cofire/{folder}/rbc/") for n in names), folder
language = json.loads((ROOT / "src/main/resources/assets/cofire/lang/zh_cn.json").read_text(encoding="utf-8"))
for kind, path, value, group, name in catalog_rows:
    if value=="existing":
        assert "item.cofire."+path in language
        continue
    assert language.get(f"{kind}.cofire.{path.replace('/', '.')}") == name, path
    if kind == "item":
        paths = [f"assets/cofire/items/{path}.json", f"assets/cofire/models/item/{path}.json", f"assets/cofire/textures/item/{path}.png"]
    elif group == "plants":
        plant = path.removeprefix("rbc/crop_")
        assert f"data/cofire/loot_table/blocks/{path}.json" in names, plant
        paths = [f"assets/cofire/blockstates/{path}.json"] + [
            f"assets/cofire/models/block/rbc/plants/{plant}_{age}.json" for age in range(4)
        ] + [f"assets/cofire/textures/block/rbc/plants/{plant}_{age}.png" for age in range(4)]
    else:
        for folder in ("neoforge/biome_modifier","worldgen/configured_feature","worldgen/placed_feature"):
            assert f"data/cofire/{folder}/{path}.json" in names, path
        paths = [f"assets/cofire/blockstates/{path}.json", f"assets/cofire/models/block/{path}.json", f"assets/cofire/textures/block/{path}.png"]
    for asset in paths:
        assert asset in names, asset

# Check the shipped defaults against the Java fallbacks, including the packaged resources.
travel_java = (ROOT/"src/main/java/com/iafenvoy/cofire/world/TravelFinds.java").read_text("utf8")
patterns = dict(re.findall(r'case\s+([A-Z_]+)\s*->\s*"([1-9]{1,24})";', travel_java))
plans = re.findall(r'^\s*([A-Z_]+)\(Blocks\..*?"(find_[a-z_]+)".*?"(travel_[a-z_]+)",\s*(\d+),\s*(\d+),\s*(\d+)\)',travel_java,re.M)
assert len(plans) == len(patterns) == 18
with zipfile.ZipFile(jar) as release:
    recipe_dir = "data/cofire/recipe/"
    recipes = {"cofire:" + path[len(recipe_dir):-5] for path in release.namelist()
               if path.startswith(recipe_dir) and path.endswith(".json")}
    rewards = {key for path in release.namelist()
               if path.startswith("data/cofire/advancement/") and path.endswith(".json")
               for key in json.loads(release.read(path)).get("rewards", {}).get("recipes", [])
               if key.startswith("cofire:")}
    assert recipes == rewards, ("missing unlocks", recipes - rewards, "unknown recipes", rewards - recipes)
    zh, en = [json.loads(release.read(f"assets/cofire/lang/{lang}.json")) for lang in ("zh_cn", "en_us")]
    assert zh.keys() == en.keys(), ("translation keys", zh.keys() ^ en.keys())
    for key in zh:
        slots = r"%(?:[0-9]+[$])?s"
        assert sorted(re.findall(slots, zh[key])) == sorted(re.findall(slots, en[key])), ("format", key)

    for name,find,item,gather,seconds,cost in plans:
        path = "data/cofire/cofire/travel_pattern/"+item+".json"
        spec = json.loads(release.read(path))
        assert 1 <= spec["trial_cell"] <= 9 and 1 <= spec["trial_seconds"] <= 60
        assert spec | dict(cells=patterns[name],seconds=int(seconds),qi=int(cost),gather_seconds=int(gather)) == spec, item
        assert spec == json.loads((ROOT/"src/main/resources"/path).read_text("utf8"))
        for table in (lang,en_lang):
            assert table["cofire.find.test."+find] and table["cofire.find.form."+find] and table["item.cofire."+item]
    catalogs = []
    for locale in ("zh_cn","en_us"):
        reader_file = "assets/handbook/lang/"+locale+".json"
        assert json.loads(release.read(reader_file)) == (reader_zh if locale=="zh_cn" else reader_en)
        folder = "assets/cofire/handbook/"+locale+"/"
        index = release.read(folder+"index.md").decode()
        chapters = re.findall(r"^[-] \[.+?\]\(([a-z0-9_-]+\.md)\)",index,re.M)
        assert len(chapters)==len(set(chapters))==9
        counts = {}
        for chapter in ["index.md"]+chapters:
            raw = release.read(folder+chapter)
            assert raw == (ROOT/"src/main/resources"/folder/chapter).read_bytes()
            if chapter!="index.md":
                counts[chapter]=len(re.findall(r"^## .+",raw.decode(),re.M))
                assert counts[chapter]>0
        catalogs.append(counts)
    assert catalogs[0]==catalogs[1], catalogs

print(f"resource-audit: ok, jar_sha256={hashlib.sha256(jar.read_bytes()).hexdigest()}")








