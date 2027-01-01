"""Generate the independent apothecary material and dose resources."""
from pathlib import Path
import json
from PIL import Image

root = Path(__file__).resolve().parents[1]
data = root / "src/main/resources/data/cofire"
assets = root / "src/main/resources/assets/cofire"
zh = {"effect.cofire.digesting_ration": "行粮调息"}
en = {"effect.cofire.digesting_ration": "Digesting Ration"}


def write(path, contents):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(contents, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def icon(path, shape, palette):
    image = Image.new("RGBA", (16, 16))
    colors = ("#282331", *palette)
    origin_x = (16 - max(map(len, shape))) // 2
    origin_y = (16 - len(shape)) // 2
    for y, row in enumerate(shape):
        for x, pixel in enumerate(row):
            if pixel != ".":
                image.putpixel((origin_x + x, origin_y + y), tuple(bytes.fromhex(colors[int(pixel)][1:] + "ff")))
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


leaf = (
    "......00...", ".....0320..", "....032120.", "...032120..", "00032120...",
    "0322120....", ".02120.....", "..020......", "..020......", ".020.......", ".00........",
)
reed = (
    "....00..00.", "...0310030.", "...0230320.", "...0130210.", "..0030210..", ".03230210..",
    "032120210..", ".00120210..", "..0210210..", "...00010...", "....00.....",
)
fold = (
    "...000000...", "..03223310..", ".0323332110.", "032332211210", "023321123310",
    "022211333210", ".0223333210.", "..01111110..",
)
crystal = (
    "....00.....", "...0330....", "..032210...", ".03222110..", "0322111210.",
    "02212322110", ".0112332110", "..01121100.", "...00000...",
)
vial = (
    "...0000...", "...0310...", "...0120...", "..012210..", ".03222210.", "0312221110",
    "0313222210", "0233322210", "0223222110", ".01111110.",
)
materials = {
    "tidal_sprout": ("潮芽", "Tidal Sprout", ["minecraft:kelp", "minecraft:wheat_seeds"], 2, leaf, ("#315b4d","#499476","#a9df78")),
    "dry_rush": ("枯蒲", "Dried Rush", ["minecraft:dried_kelp", "minecraft:dead_bush"], 2, reed, ("#79502d","#b88b48","#e8c57b")),
    "echo_reed": ("回声芦", "Echo Reed", ["minecraft:sugar_cane", "minecraft:copper_ingot"], 2, reed, ("#3f6552","#64a67a","#d4d58e")),
    "red_joint": ("赤节片", "Redjoint Slices", ["minecraft:beetroot", "minecraft:nether_wart"], 2, leaf, ("#763944","#b95149","#ed9462")),
    "stone_crust": ("石衣粉", "Stone Lichen Powder", ["minecraft:moss_block", "minecraft:flint"], 2, crystal, ("#485b48","#7b8a5a","#c2cb8f")),
    "shell_lotus": ("蚌床莲", "Shellbed Lotus", ["minecraft:lily_pad", "minecraft:nautilus_shell"], 2, leaf, ("#496484","#79a3a5","#f2d3dc")),
    "clear_dew": ("澄露", "Clarified Dew", ["minecraft:glass_bottle", "minecraft:ice"], 2, vial, ("#54758c","#82c2cd","#d8f7ee")),
    "cool_powder": ("清心粉", "Clearheart Powder", ["cofire:snow_cup", "minecraft:quartz"], 2, fold, ("#559398","#90ccc9","#e5f8df")),
    "binding_gum": ("合丸胶", "Pill Binding Gum", ["minecraft:slime_ball", "minecraft:wheat"], 2, vial, ("#697846","#9aa86a","#d8d084")),
    "mirror_kernel": ("剥壳镜豆", "Shelled Mirror Bean", ["cofire:mirror_bean"], 1, crystal, ("#656084","#98a3bd","#c9eaf0")),
    "mirror_powder": ("镜豆粉", "Mirror Bean Powder", ["cofire:mirror_bean", "minecraft:flint"], 1, fold, ("#5f5776","#8b729a","#d2aebd")),
}
for item, (name, english, inputs, amount, shape, palette) in materials.items():
    zh[f"item.cofire.{item}"] = name
    en[f"item.cofire.{item}"] = english
    write(data / f"recipe/{item}.json", {"type":"minecraft:crafting_shapeless","ingredients":inputs,
                                      "result":{"id":f"cofire:{item}","count":amount}})
    trigger = inputs[0]
    write(data / f"advancement/recipes/{item}.json", {
        "criteria":{"material":{"trigger":"minecraft:inventory_changed","conditions":{"items":[{"items":trigger}]}}},
        "rewards":{"recipes":[f"cofire:{item}"]},
    })
    write(assets / f"items/{item}.json", {"model":{"type":"minecraft:model","model":f"cofire:item/{item}"}})
    write(assets / f"models/item/{item}.json", {"parent":"minecraft:item/generated","textures":{"layer0":f"cofire:item/{item}"}})
    icon(assets / f"textures/item/{item}.png", shape, palette)
icon(assets / "textures/mob_effect/digesting_ration.png", fold, ("#865336","#d2985c","#f8d28b"))


def condition(kind, **fields):
    return {"type":kind, **fields}


def negate(test):
    return condition("saturn:not", condition=test)


def effect(name):
    return condition("saturn:mob_effect", effect=f"minecraft:{name}")


def remove(name):
    return {"type":"saturn:remove_effect","effect":f"minecraft:{name}"}


def realm(key):
    return condition("mxt:realm", realm=f"cofire:{key}", comparison=">=")


def described(test, zh_text, en_text, name):
    label=f"condition.cofire.pill.{name}"
    zh[label]=zh_text
    en[label]=en_text
    return {"condition":test,"description":{"translate":label}}


def course(stationary, interval, pulses, pulse):
    return {"type":"cofire:dose_course","stationary":stationary,"interval":interval,"pulses":pulses,"pulse":pulse}


def resource_cost(amount):
    return {"type":"saturn:resource","resource":"cofire:hearth","amount":amount}


recipes = {
    # id: name, English, colour, main, auxiliary, catalyst, nature, qì, heat, realm, action, gates, cooldown
    "swamp_bile": ("沼清散","Marsh-Clearing Powder","#86CB84","cofire:dry_rush",["cofire:echo_reed","cofire:snow_cup"],"cofire:cool_powder","purge",9,(340,480),"lianqi",
        remove("poison"),[
            described(effect("poison"),"已有中毒","Requires poison","poison"),
            described(negate(condition("saturn:submerged_in",fluid="minecraft:water")),"出水后服用","Surface before taking","surface")],0),
    "pollen_wash": ("涤花饮","Pollen-Clearing Draught","#58D1BA","cofire:mirror_kernel",["cofire:tidal_sprout","minecraft:spruce_leaves"],"cofire:clear_dew","sight",12,(330,460),"zhuji",
        remove("blindness"),[
            described(effect("blindness"),"已有失明","Requires blindness","blindness"),
            described(condition("saturn:brightness",comparison="<",compare_to=.8),"须避开强光","Requires shelter from bright light","dim")],0),
    "sweat_pill": ("回汗丹","Heatstroke-Relief Pill","#44BDA6","cofire:mirror_powder","cofire:tidal_sprout","cofire:cool_powder","sight",10,(350,490),"zhuji",
        remove("nausea"),[
            described(effect("nausea"),"已有反胃","Requires nausea","nausea"),
            described(negate(condition("saturn:exposed_to_sun")),"须先避开曝晒","Move out of direct sun","shade")],0),
    "fire_shed": ("脱火饮","Flame-Shedding Draught","#8ED38C","cofire:echo_reed",["cofire:red_joint","cofire:stone_crust"],"cofire:clear_dew","purge",9,(340,490),"lianqi",
        [{"type":"saturn:extinguish"},{"type":"mxt:attach_element","element":"cofire:fire","amount":-1},
         {"type":"mxt:attach_element","element":"cofire:water","amount":.5}],[
            described(condition("saturn:on_fire"),"已有燃烧","Requires burning","burning")],0),
    "march_food": ("行粮丸","Marching Ration Pill","#68AD66","cofire:stone_crust","cofire:dry_rush","cofire:binding_gum","restore",9,(340,480),"lianqi",
        {"type":"cofire:ration","food":4,"duration":600},[
            described(condition("saturn:food_level",comparison="<",compare_to=20),"饱食未满","Requires missing food","hungry"),
            described(negate(condition("saturn:mob_effect",effect="cofire:digesting_ration")),"上一剂已消化","Previous ration must be digested","digested")],0),
    "brook_qi": ("溪回饮","Brook-Breath Draught","#8ED38C","cofire:tidal_sprout","cofire:bell","cofire:clear_dew","restore",9,(340,480),"lianqi",
        course(True,40,1,{"type":"saturn:add_resource","resource":"cofire:hearth","amount":8}),[
            described(condition("cofire:can_dose_course",stationary=True),"脱战着地，无进行中的调息","Rested, grounded, without a dose in progress","standing"),
            described(condition("cofire:resource_room",resource="cofire:hearth"),"灵力未满","Requires room for recovered aura","aura_room")],24000),
    "formula_2_rest": ("润燥丹","Moistening Recovery Pill","#44BDA6","cofire:shell_lotus","cofire:snow_cup","cofire:clear_dew","purge",8,(340,480),"zhuji",
        course(False,80,3,{"type":"saturn:heal","amount":1}),[
            described(condition("cofire:can_dose_course",stationary=False),"有伤、未着火，无进行中的调息","Injured, not burning, without a dose in progress","healing")],24000),
}
names = {f"cofire:{k}":v[0] for k,v in materials.items()} | {"cofire:bell":"晨铃","cofire:snow_cup":"雪盏","minecraft:spruce_leaves":"云杉树叶"}
pages = [
    "药材 · 水岸\n\n海带配小麦种子制潮芽。干海带配枯萎灌木制枯蒲。甘蔗配铜锭制回声芦。睡莲配鹦鹉螺壳制蚌床莲。\n\n玻璃瓶配冰制澄露。日时 10000 至 13999，在海滩、海岸或海洋 Y≤72 处，用玻璃瓶点临水的沙或红沙取苦潮卤。熔炉烧一瓶得一份盐花。",
    "药材 · 制干与研粉\n\n赤节单放得一份赤节片，石衣单放得一份石衣粉。甜菜根配下界疣得两份赤节片，苔藓块配燧石得两份石衣粉。雪盏配石英磨清心粉，黏液球配小麦制合丸胶。\n\n镜豆单放去壳，加燧石磨粉。",
]
for key, (name, english, color, main, auxiliary, catalyst, nature, mana, heat, stage, action, gates, cooldown) in recipes.items():
    result = f"cofire:{key}"
    zh[f"mxt.pill.cofire.{key}"] = name
    en[f"mxt.pill.cofire.{key}"] = english
    aux = "或".join(names[item] for item in auxiliary) if isinstance(auxiliary,list) else names[auxiliary]
    ingredients = f"{names[main]} → {aux} → {names[catalyst]}"
    write(data / f"cofire/formula/{key}.json", {
        "main":main,"auxiliary":auxiliary,"catalyst":catalyst,"nature":f"cofire:{nature}","result":result,
        "hint":f"{ingredients} · 开炉{mana}灵","min_heat":heat[0],"max_heat":heat[1],"costs":[resource_cost(mana)],
        "grades":[f"cofire:{g}" for g in ("low","middle","high","perfect")],
        "heating":{"extract":{"low":60,"high":170},"auxiliary":{"low":120,"high":270},"catalyst":{"low":220,"high":340}},
    })
    write(data / f"mxt/pill/{key}.json", {
        "color":color,"conditions":[realm(stage)]+gates+[condition("mxt:pill_toxicity",comparison="<",compare_to=20)],
        "on_consume":action,"toxicity_gain":5,"toxicity_threshold":20,"toxicity_after_overdose":17,
        "on_overdose":{"type":"saturn:apply_effect","effect":"minecraft:weakness","duration_ticks":80},
    })
    if cooldown:
        write(data / f"mxt/pill_binding/{key}.json", {"pill":result,"items":{"type":"cofire:pill","pill":result},"cooldown":cooldown})
    descriptions = {
        "swamp_bile":"浮出水面且中毒时服，解除原版中毒。",
        "pollen_wash":"避强光，解除失明。",
        "sweat_pill":"先离曝晒，解除反胃。",
        "fire_shed":"着火时饮用，去燃烧，减火附着，留水附着。",
        "march_food":"恢复四点饱食，三十秒内不能疾跑。",
        "brook_qi":"脱战静立两秒回八灵，移动或受击中断。",
        "formula_2_rest":"有伤且未着火时用，每四秒回一点生命，共三次，火伤中断。",
    }
    pages.append(f"丹方 · {name}\n\n{ingredients}。\n开炉{mana}灵，{heat[0]}–{heat[1]}凝丹。{'金丹' if stage=='jindan' else '筑基' if stage=='zhuji' else '炼气'}起可服。\n\n{descriptions[key]}"+("\n每剂冷却一游戏日。" if cooldown else ""))
write(root / "build/alchemy-integration.json", {"zh_cn":zh,"en_us":en,"pages":pages,
    "register":["AlchemyMedicines.register(modEventBus);"],"tests":["AlchemyExpansionTests.register(bus);"]})

