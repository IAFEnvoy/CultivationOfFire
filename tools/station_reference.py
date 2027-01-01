"""Refresh the reference tables at the end of the player guide."""
import json
from pathlib import Path

root = Path(__file__).resolve().parents[1]
resources = root / "src/main/resources"
data = resources / "data/cofire/cofire"
lang = json.loads((resources / "assets/cofire/lang/zh_cn.json").read_text("utf8"))
guide = root / "docs/工作站使用指南.md"

def entries(kind):
    for path in sorted((data/kind).glob("*.json")):
        yield json.loads(path.read_text("utf8"))

def name(kind, key):
    suffix = key.replace(":", ".")
    return lang.get(kind+"."+suffix, lang.get("block."+suffix, key))

def cost(recipe):
    return sum(c["amount"] for c in recipe.get("costs",[]) if c["type"]=="saturn:resource")

heading = "## 丹方与符路速查"
lines = [heading, "", "下表列出常用投料顺序。大炉每味翻倍，开炉灵力不变。冷提方在放置式丹炉中开盖提取。", "",
         "| 丹药 | 常用顺序 | 灵力 | 凝丹温度 |", "|---|---|---:|---|"]
for recipe in sorted(entries("formula"), key=cost):
    title = name("mxt.pill",recipe["result"])
    route = recipe["hint"].removeprefix(title+" · ").split(" · ")[0].replace("水锅冷浸","冷提").removesuffix(" → 凝丹")
    if "凝丹" in route:
        route=route.rsplit(" → ",1)[0]
    lines.append(f"| {title} | {route} | {cost(recipe)} | {recipe.get('min_heat',1)}–{recipe.get('max_heat',2000)} |")
lines += ["", "### 符路速查", "", "数字是落笔格。^ 表示在末格再点外沿，竖线表示回到分支起点，! 表示束毫笔加粗收笔。W 表示用笔从首格连到中央，v 表示再点当前格的外沿。带 6: 或 9: 的路径按对应档位读，每组数字先列后行。斜线 / 表示潜行点案面西北角抬笔，再从下一格起笔。", "",
          "按操作顺序准备材料。潜行时所有尺寸的画案都按九个大区判断位置。", "",
          "1. 压边在开笔前完成。主手持未落笔的载墨纸，副手只拿一件压边材料，分别点砂轮两半磨好双面。回到配有晾架的案台，潜行点左中或右中区，消耗该材料。",
          "2. 最后一笔成路时副手放引物，消耗一件。灵植须成熟。",
          "3. 有试样要求时换到副手，潜行点中央试气。",
          "4. 持纸点晾架落印，结算灵力和表中另列的落印材料。晾干时间按每秒 20 刻换算。", "",
          "| 符箓 | 路径 | 灵力 | 晾干（秒） | 境界与材料 |", "|---|---|---:|---:|---|"]
for pattern in sorted(entries("script_pattern"), key=cost):
    route = pattern["strokes"].replace("|","&#124;")
    needs = [name("mxt.realm_stage",c["realm"]) for c in pattern.get("conditions",[]) if "realm" in c]
    if pattern.get("pigment","any")!="any":
        needs.append("墨 "+name("item","cofire:"+pattern["pigment"]))
    for field,label in [("substrate","纸"),("binder","引物"),("sample","试样"),("edging","压边")]:
        if field in pattern:
            obj=pattern[field]
            needs.append(label+" "+("橡木压力板" if obj=="minecraft:oak_pressure_plate" else name("item",obj)))
    if "layered_substrate" in pattern:
        needs.append("可选隔层 "+name("item",pattern["layered_substrate"]))
    for payment in pattern.get("costs", []):
        if payment["type"] == "saturn:item":
            needs.append(f"落印消耗 {name('item',payment['items'])} ×{payment['amount']}")
    lines.append(f"| {name('mxt.talisman',pattern['inscription'])} | {route} | {cost(pattern)} | {pattern.get('dry_ticks',80)/20:g} | {'、'.join(needs) or '—'} |")
before, marker, after = guide.read_text("utf8").partition(heading)
if not marker or "### 符路速查" not in after:
    raise ValueError("Missing station reference tables")
rows = after.split("### 符路速查", 1)[1].splitlines(keepends=True)
last = next(i for i,row in enumerate(rows) if row.startswith("| 符箓"))
while last+1 < len(rows) and rows[last+1].startswith("|"):
    last += 1
guide.write_text(before+"\n".join(lines)+"\n"+"".join(rows[last+1:]),"utf8")
