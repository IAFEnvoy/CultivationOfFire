from realms import a,d,save,rows
save(d/"recipe/field_notes.json",{"type":"minecraft:crafting_shapeless","ingredients":["minecraft:paper","minecraft:charcoal"],"result":{"id":"cofire:field_notes"}})
tracks=[
 ("start","minecraft:crafting_table",None,"炉边手记","纸与木炭合成手记。书与木炭合成炉心诀。",["field_notes","manual","practice","optic_shadeglass","optic_sonar","reglass","brush","ink_paper","sprig","bell","snow_cup","mirror_bean","rain_lamp","ringing_iron"]),
 ("meditate","cofire:manual","start","一息入门","备紫水晶碎片，修为十后先收功，再潜行用诀。",[]),
 ("iron","cofire:ringing_iron","start","石中有声","两鸣铁、两煤、一线合成双胎。",["billet","forge_bench","plate_garden","plate_firewatch","plate_ward"]),
 ("forge","cofire:billet","iron","一炉两路","先焊可成刀剑。保留双胎可分腔。",[]),
 ("brew","cofire:double_pot","forge","冷热不侵","药炉点营火，副手放入蒲公英。",[]),
 ("script","cofire:ink_paper","start","一笔留口","俯看制图台，北朝上。按九格落笔。",[]),
 ("flame","cofire:rain_lamp","start","听雨入盏","黑石承盏，熔岩为邻，雨夜投炭。",[])]
for id,item,parent,title,hint,recipes in tracks:
 obj={"criteria":{"held":{"trigger":"minecraft:inventory_changed","conditions":{"items":[{"items":item}]}}},"display":{"icon":{"id":item},"title":{"translate":f"advancement.cofire.route.{id}.title"},"description":{"translate":f"advancement.cofire.route.{id}.description"},"announce_to_chat":False}}
 if parent:obj["parent"]="cofire:guide/"+parent
 else:obj["display"]["background"]="minecraft:gui/advancements/backgrounds/stone"
 if recipes:obj["rewards"]={"recipes":["cofire:"+r for r in recipes]}
 save(d/f"advancement/guide/{id}.json",obj)

# Grant milestones on MXT's committed breakthrough event, never on ingredient pickup.
clues=[
 "紫晶洞采成熟晶簇，留一片碎片与两铁合鸣铁。",
 "鸣铁筑基。以铁镐采金，九锭合块备结丹。",
 "金丹初成。猎末影人或找牧师换珍珠。",
 "元婴初成。进下界要塞，备烈焰棒。",
 "化神之后，收集恶魂之泪。",
 "合体之后，去远古城市寻找回响碎片。",
 "洞虚之后，持玻璃瓶收集末影龙吐息。",
 "合道之后，击败凋灵取得下界之星。",
 "独守三阵九雷，过关后再潜行用诀入境。"]
parent="meditate"
for (key,title,xp,qi,item,label),hint in zip(rows,clues,strict=True):
 node="realm_"+key
 save(d/f"advancement/guide/{node}.json",{
  "parent":"cofire:guide/"+parent,
  "criteria":{"breakthrough":{"trigger":"mxt:breakthrough","conditions":{"definition":"cofire:"+key}}},
  "display":{"icon":{"id":item},"title":{"translate":f"advancement.cofire.route.{node}.title"},"description":{"translate":f"advancement.cofire.route.{node}.description"},"announce_to_chat":False}})
 parent=node
