"""Write the field talisman definitions and the merge manifest for their shared text."""
import json
from pathlib import Path

root = Path(__file__).resolve().parents[1]
data = root / "src/main/resources/data/cofire"

entries = [
    ("sg_skip", "越溪符", "Brookstep Talisman", "78963258", "lianqi", "炼气", 6, 80,
     {"type": "cofire:skip", "range": 4},
     "着地、空载时朝面向方向最多跃四格。贴墙或碰到门即停。"),
    ("sg_air", "验息符", "Airseek Talisman", "2369874", "lianqi", "炼气", 6, 80,
     {"type": "cofire:pocket", "range": 6},
     "眼睛浸在水里时使用。报前方六格最近可见气穴方向，未找到显示叉。"),
    ("sg_call", "报烽符", "Beacon Smoke Talisman", "32145896", "lianqi", "炼气", 6, 80,
     {"type": "cofire:signal_smoke", "duration": 160, "range": 100},
     "站定选点并使用，原处升起八秒红烟。百格内可见，请留意敌人。"),
    ("mark", "留岸符", "Shoremark Talisman", "896321478", "lianqi", "炼气", 9, 112,
     {"type": "cofire:shore_mark", "duration": 18000, "range": 6},
     "对准邻水干岸的顶面用符。此后每秒提示归岸方向与距离，维持十五分钟。"),
    ("sg_echo", "问壁符", "Wall Echo Talisman", "36985214", "zhuji", "筑基", 8, 100,
     {"type": "cofire:wall_echo", "depth": 4, "range": 6},
     "对准近处整块墙面敲符，只报墙内四格是否有空腔。"),
    ("sg_pin", "钉影符", "Shadow Pin Talisman", "963214587", "zhuji", "筑基", 8, 100,
     {"type": "cofire:pin", "range": 8, "duration": 60, "reduction": 0.4},
     "对准八格内踏实地的敌人，使其减速四成三秒。对方离地便解除。"),
    ("lamp", "引灯符", "Guiding Lamp Talisman", "1254785", "lianqi", "炼气", 6, 88,
     {"type": "cofire:point_lamp", "duration": 200},
     "在寄物处用符。十秒内提示自己回到落点的方向与距离。"),
    ("seal", "封匣符", "Chest Seal Talisman", "25874125", "lianqi", "炼气", 10, 120,
     {"type": "cofire:chest_seal", "range": 6},
     "对准关合的原版单箱贴符。下一次真正开箱时显痕并通知施符者，箱子仍可照常开启。"),
]

def save(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

messages = {
    "skip.blocked": ("须着地并留出前路。", "Stand on the ground with room ahead."),
    "pocket.water": ("须在水下验息。", "Use while your eyes are underwater."),
    "pocket.none": ("× 前方 %s 格无可见气穴", "× No visible air pocket within %s blocks ahead"),
    "pocket.found": ("最近气穴在%s", "Nearest air pocket: %s"),
    "echo.invalid": ("对准可触及的完整墙面。", "Aim at the face of a solid wall within reach."),
    "echo.open": ("墙内 %s 格范围有空腔", "There is a cavity within %s blocks of the wall."),
    "echo.solid": ("墙内 %s 格范围无空腔", "There is no cavity within %s blocks of the wall."),
    "smoke.busy": ("已有烟柱，或附近烟标已满。", "A beacon is already active, or the signal limit has been reached."),
    "shore.invalid": ("须对准邻水干岸的无遮拦顶面。", "Aim at the open top of a dry bank beside water."),
    "shore.set": ("此岸已记，下次施符可另择新岸。", "Bank marked. Another talisman can mark a new bank."),
    "shore.point": ("留岸 · %s %s 格", "Bank · %s, %s blocks"),
    "ember.miss": ("瞄准十格内无遮挡的敌人。", "Aim at an unobstructed enemy within 10 blocks."),
    "pin.invalid": ("须瞄准踏稳实地、未被钉影的敌人。", "Aim at an enemy standing on solid ground without a pin."),
    "lamp.busy": ("已有一处引灯。", "You already have a guiding lamp."),
    "lamp.set": ("已记脚下，十秒内跟随灯引。", "Location marked for ten seconds."),
    "lamp.point": ("引灯 · %s %s 格", "Lamp · %s, %s blocks"),
    "seal.invalid": ("须对准未封记、未开启的原版单箱。", "Aim at an unsealed, closed vanilla single chest."),
    "seal.set": ("封记已贴，下次开箱时显痕。", "Seal applied. It will break when the chest is opened."),
    "seal.opened": ("你打开的箱子留有封匣印。", "The chest you opened carried a seal."),
    "seal.notice": ("你留的封匣印已被开启。", "Someone opened your sealed chest."),
    "direction.north": ("北", " north"), "direction.south": ("南", " south"),
    "direction.east": ("东", " east"), "direction.west": ("西", " west"),
    "direction.up": ("上", " above"), "direction.down": ("下", " below"),
    "direction.here": ("此处", " here"),
}
merge = {"zh_cn": {}, "en_us": {}, "pages": [], "register": ["FieldSigns.register(modEventBus);"],
         "tests": ["FieldSignsTests.register(bus);"], "migration": []}
for key, zh, en, path, realm, realm_zh, fee, ticks, talisman, use in entries:
    save(data / f"mxt/talisman/{key}.json", talisman)
    save(data / f"cofire/script_pattern/{key}.json", {
        "strokes": path,
        "inscription": f"cofire:{key}",
        "costs": [{"type": "saturn:resource", "resource": "cofire:hearth", "amount": fee}],
        "grades": [f"cofire:{grade}" for grade in ("low", "middle", "high", "perfect")],
        "dry_ticks": ticks,
        "conditions": [{"type": "mxt:realm", "realm": f"cofire:{realm}", "comparison": ">="}],
        "requirement": zh + "须" + realm_zh + "境落印",
    })
    merge["zh_cn"][f"mxt.talisman.cofire.{key}"] = zh
    merge["en_us"][f"mxt.talisman.cofire.{key}"] = en
    merge["pages"].append(f"{zh}\n\n芦纸与朱砂。北朝上写 {path}，在五试气，持纸点晾架。{realm_zh}落印耗{fee}灵。\n\n{use}")
    merge["migration"].append({"old": f"kubejs:rbc/{key}", "id": f"cofire:{key}", "route": path, "cost": fee})
for key, (zh, en) in messages.items():
    merge["zh_cn"]["talisman.cofire." + key] = zh
    merge["en_us"]["talisman.cofire." + key] = en
save(data / "mxt/talisman/ember.json", {"type": "cofire:ember_shot", "range": 10, "dry_damage": 3, "rain_damage": 1})
merge["migration"].append({"old": "kubejs:rbc/sg_spark", "id": "cofire:ember", "route": "852^", "cost": 6})
save(root / "build/talisman-integration.json", merge)
