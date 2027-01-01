from pathlib import Path
from PIL import Image
import json

ROOT = Path("src/main/resources")
D = ROOT / "data/cofire"
A = ROOT / "assets/cofire"
PAL = ["241e2b", "494857", "818791", "c5d0ced", "745437", "ad7846", "d9a566", "32726b", "62ccb0", "c8f8d9"]
PAL[3] = "c5d0ce"

def save(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

def sprite(key, rows, dx, dy, tool=False):
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows.split()):
        for x, pixel in enumerate(row):
            if pixel != ".":
                image.putpixel((dx+x, dy+y), tuple(bytes.fromhex(PAL[int(pixel)]+"ff")))
    image.save(A / "textures/item" / (key + ".png"))
    save(A / f"items/{key}.json", {"model": {"type": "minecraft:model", "model": "cofire:item/" + key}})
    save(A / f"models/item/{key}.json", {"parent": "minecraft:item/" + ("handheld" if tool else "generated"),
                                     "textures": {"layer0": "cofire:item/" + key}})
    return image

images = [
    sprite("g_hook", """
.......00000
......0233210
.....023000210
.....020...020
......0....020
.........0020
........0280
.......0250
....000250
...076850
..079970
.0797070
.077070
..0000
""", 0, 1, True),
    sprite("g_scale", """
......00
.....0630
.....0650
....00100
...0256520
.00255655200
.070.050.070
.070.050.070
070..050..070
0880.050.0880
.00.0650..00
...066550
..04444440
...000000
""", 1, 1),
    sprite("needle", """
.....000
...0023200
..023232210
.02333222110
.02338987210
0233899972210
0233788772210
0223227772210
.02222222110
.0122222110
..01111100
...00000
""", 1, 2),
]
for key, blank, frame in [("hook","hook_blank","hook_frame"),("scale","scale_blank","scale_frame"),("needle","needle_blank","needle_frame")]:
    images.append(sprite(blank, """
..0000000
.044445550
.0454555650
.0454555650
.044445550
..0000000
...01410
...01310
..011110
...0000
""", 2, 3))
    if key == "scale":
        board = """
.00000....
.023210...
..022100..
...022210.
..0112210.
.0450110..
.0450.010.
..00...0..
"""
    elif key == "needle":
        board = """
...0000..
..023210.
.0232210.
.02210...
.022100..
..012210.
...0110..
....00...
"""
    else:
        board = """
.....0000
....023210
...023010
...020.0
....0....
..0450...
.045650..
..0440...
...00....
"""
    images.append(sprite(frame, board, 3, 4))

def recipe(key, ingredients, result):
    save(D / f"recipe/{key}.json", {"type": "minecraft:crafting_shapeless", "ingredients": ingredients,
                                  "result": {"id": "cofire:" + result}})
    save(D / f"advancement/recipes/{key}.json", {"criteria": {"found": {"trigger": "minecraft:inventory_changed",
          "conditions": {"items": [{"items": ingredients[-1]}]}}}, "rewards": {"recipes": ["cofire:" + key]}})

for tool, blank, frame, family, seconds, left, right, cost, rank, cooldown, use_cost, materials, rebuild in [
    ("g_hook","hook_blank","hook_frame","string",55,2,2,4,"lianqi",200,4,["cofire:ringing_iron","cofire:cord"],["cofire:cord"]),
    ("g_scale","scale_blank","scale_frame","hinge",60,2,1,4,"lianqi",200,4,["cofire:ringing_iron","cofire:cord","cofire:reed_paper"],["cofire:cord","cofire:reed_paper"]),
    ("needle","needle_blank","needle_frame","hinge",130,3,2,18,"zhuji",10,0,
     ["cofire:ringing_iron","cofire:ringing_iron","#cofire:charcoal","#cofire:charcoal","cofire:cord"],["#cofire:charcoal","cofire:cord"])
]:
    grades=["cofire:"+x for x in ("low","middle","high","perfect")]
    spirit=lambda qty: [{"type":"saturn:resource","resource":"cofire:hearth","amount":qty}] if qty else []
    save(D / f"cofire/coldwork_plan/{blank}.json", {"family":family,"seconds":seconds,"left":left,"right":right,
         "product":"cofire:"+tool,"scrap":"cofire:"+frame,"costs":spirit(cost),"grades":grades})
    save(D / f"cofire/craft_tool/{tool}.json", {"cooldown":cooldown,"costs":spirit(use_cost),
         "conditions":[{"type":"mxt:realm","realm":"cofire:"+rank,"comparison":">="}]})
    recipe(blank, materials, blank)
    recipe("rework_"+tool, ["cofire:"+frame]+rebuild, blank)

def translate(mapping, i):
    return {"item.cofire."+k: v[i] for k,v in mapping.items()}

names={
    "g_hook":("搭岸爪","Mooring Claw"), "hook_blank":("搭岸爪坯","Mooring Claw Blank"), "hook_frame":("断索爪架","Broken Claw Frame"),
    "g_scale":("随身衡","Travel Scale"), "scale_blank":("随身衡坯","Scale Blank"), "scale_frame":("卡滞衡架","Jammed Scale Frame"),
    "needle":("引流针","Current Needle"), "needle_blank":("引流针坯","Current Needle Blank"), "needle_frame":("裂损针座","Cracked Needle Mount")
}
save(Path("build/forge-integration.json"), {
    "zh_cn": translate(names,0), "en_us":translate(names,1),
    "pages": [
        "冷作 · 调弦与合枢\n\n制箭台中央定位。工时到后点西、东两端，潜行松一格。锻造台潜行试载，等待后松开潜行再点。张力或销位不合可返工两次。超过四格损坏留架。\n\n搭岸爪：鸣铁藤线各一，55秒、四灵，西二东二。\n随身衡：另加芦纸，60秒、四灵，西二东一。\n捞月兜：绞鳞索、定形木各一，80秒、八灵，西三东一。断索留木。筑基后主手使用，捞取四格内水面上自己抛出的最近一组物品。混入他人掉落物后须近身拾取。\n抱柱环：鸣铁、衬皮、阵钉、藤线各一，85秒、八灵，西二东三。筑基后主手贴柱点按，挡一次击退，不减伤。离柱或换手失效。",
        "搭岸与复称\n\n炼气持爪瞄准五格内登记空舟。船须先解泊，水路要畅通。每次四灵，调息十秒。\n\n持衡副手放可叠货，潜行右键记录首批，换货后松开潜行再用。每次复称四灵，只报告同组件两批轻重。",
        "引流针\n\n鸣铁和炉炭各二、藤线一成坯。制箭台定位，西三东二，锻造台复位后试发。130秒、十八灵。\n\n筑基持针点水边与水相接的面。流针指出当地水平流向。静水只报无明显流向，一次磨损一格。"
    ], "register": ["Coldwork.register(modEventBus);","CraftTools.register(modEventBus);"],"tests":["CraftToolTests.register(bus);"],
    "migrations":[["kubejs:rbc/g_hook","cofire:g_hook","登记空舟牵引"],
                  ["kubejs:rbc/g_scale","cofire:g_scale","两批同组件物品复称"],
                  ["kubejs:rbc/needle","cofire:needle","近岸水流读向"]]
})
contact=Image.new("RGB",(16*len(images),16),(118,118,118))
for i, image in enumerate(images):
    contact.paste(image,(i*16,0),image)
contact.resize((contact.width*4,64),Image.Resampling.NEAREST).save("build/forge-extra-icons.png")
