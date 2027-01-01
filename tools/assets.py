from pathlib import Path
from PIL import Image,ImageDraw
import json
root=Path("src/main/resources")
a=root/"assets/cofire"
d=root/"data/cofire"
def save(p,obj):
 p.parent.mkdir(parents=True,exist_ok=True)
 p.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+"\n","utf8")
names=dict(ringing_iron="鸣铁",billet="鸣铁双胎",smoke_sword="烟脊剑",double_pot="双腔药炉",single_pan="单腔煎器",scrap="废坯",ink_paper="朱墨符纸",sprig="青露药束",manual="炉心诀",knife="解缆刃",fire_vial="封火瓶",brush="束毫笔",optic_blank="水明镜坯",shadeglass="斜照镜",sonar="听空珠",glass_chip="水明碎片")
for lang in ["zh_cn","en_us"]:
 save(a/f"lang/{lang}.json",{"item.cofire."+n:v if lang=="zh_cn" else n.replace("_"," ").title() for n,v in names.items()})
preview=Image.new("RGB",(16*len(names),16),"#928e8a")
for i,n in enumerate(names):
 save(a/f"items/{n}.json",{"model":{"type":"minecraft:model","model":"cofire:item/"+n}})
 save(a/f"models/item/{n}.json",{"parent":"minecraft:item/"+("handheld" if i==2 or n=="brush" else "generated"),"textures":{"layer0":"cofire:item/"+n}})
 im=Image.new("RGBA",(16,16))
 draw=ImageDraw.Draw(im)
 ink,dark,mid,light,white,red,gold,fire=["#"+c for c in "251c2d 403954 586b80 92c3bd e4f4da 973f36 f3bc64 fd7948".split()]
 if i in (0,1,5):
  for y in ([0] if i!=1 else [-3,2]):
   draw.polygon([(1,8+y),(8,4+y),(13,4+y),(15,8+y),(8,12+y),(2,12+y)],ink)
   draw.polygon([(2,8+y),(9,5+y),(13,5+y),(7,9+y)],light if i==0 else red)
   draw.line((3,10+y,7,10+y),mid)
   draw.line((8,10+y,13,7+y),mid if i!=1 else fire)
   draw.line((5,7+y,9,5+y),white if i==0 else gold)
  if i==5:
   draw.polygon([(7,3),(10,3),(7,8),(9,8),(5,14),(6,9),(4,9)],(0,0,0,0))
 elif i==9:
  draw.line((2,14,10,6),ink,4)
  draw.line((2,14,6,10),red,2)
  draw.polygon([(4,8),(11,1),(14,1),(13,6),(8,11)],ink)
  draw.polygon([(6,8),(12,2),(13,2),(12,6),(8,10)],light)
  draw.line((8,9,12,5),white)
  draw.line((3,8,8,13),gold)
 elif i==8:
  draw.rectangle((2,2,13,14),ink)
  draw.rectangle((3,3,12,13),mid)
  draw.rectangle((4,3,4,13),light)
  draw.rectangle((8,4,11,9),white)
  draw.line((9,5,9,8),red)
  draw.line((3,13,12,13),gold)
 elif i==7:
  draw.line((2,14,12,2),ink,3)
  for x,y in [(3,8),(8,8),(6,4),(10,2)]:
   draw.rectangle((x,y,x+3,y+3),mid)
   draw.line((x,y,x+2,y),light)
  draw.line((3,10,6,13),red,2)
 elif n=="glass_chip":
  draw.polygon([(1,14),(4,6),(9,3),(7,11)],ink)
  draw.polygon([(3,12),(5,7),(8,5),(6,10)],light)
  draw.polygon([(8,14),(13,6),(14,12)],mid)
  draw.line((10,13,13,9),white)
 elif n in ("optic_blank","shadeglass","sonar"):
  if n=="shadeglass":
   draw.line((2,14,9,7),ink,4)
   draw.line((2,14,9,7),gold,2)
   draw.line((1,12,4,15),red)
  x,y,r=(9,6,6) if n=="shadeglass" else (7,7,7)
  for h,color in enumerate([ink,gold if n!="optic_blank" else dark,dark,mid]):
   draw.ellipse((x-r+h,y-r+h,x+r-h,y+r-h),color)
  if n=="sonar":
   draw.arc((4,3,10,11),25,325,light)
   draw.line((7,6,7,8),white)
   draw.line((11,5,11,8),gold)
   draw.line((6,14,9,14),red)
  elif n=="shadeglass":
   draw.line((7,6,9,4),white)
   draw.line((8,8,11,5),light)
   draw.point((12,8),white)
  else:
   for j,v in enumerate((3,2,1)):
    draw.line((4+j*3,10,4+j*3,10-2*v),light,2)
    draw.point((4+j*3,10-2*v),white)
 elif n=="brush":
  draw.line((4,11,14,1),ink,4)
  draw.line((4,11,14,1),gold,2)
  draw.line((6,8,7,9),red)
  draw.line((7,7,8,8),red)
  draw.polygon([(0,15),(2,10),(4,9),(6,11),(5,13)],ink)
  draw.line((2,13,4,11),white,2)
  draw.point((1,14),red)
 elif n=="fire_vial":
  draw.polygon([(5,1),(10,1),(10,5),(13,8),(13,12),(10,15),(5,15),(2,12),(2,8),(5,5)],ink)
  draw.polygon([(6,4),(9,4),(9,6),(12,9),(12,12),(10,14),(5,14),(3,12),(3,9),(6,6)],mid)
  draw.line((5,2,10,2),gold)
  draw.line((5,4,10,4),red)
  draw.line((4,9,6,7),white)
  draw.polygon([(6,12),(6,10),(7,11),(9,7),(10,11),(9,13),(7,13)],fire)
  draw.line((8,11,8,12),gold)
  draw.point((11,12),light)
 elif i==6:
  draw.rectangle((3,1,12,14),gold,ink)
  draw.rectangle((5,3,10,12),white)
  draw.line([(5,4),(5,10),(7,10),(7,4),(10,4),(10,10)],red)
 elif i==2:
  draw.line((1,14,13,2),ink,4)
  draw.line((1,14,5,10),red,2)
  draw.polygon([(4,9),(12,1),(15,0),(14,4),(7,11)],ink)
  draw.line((6,9,13,2),light,2)
  draw.line((7,8,13,2),white)
  draw.line((2,7,8,13),ink,3)
  draw.line((2,7,8,13),gold)
  draw.point((5,10),fire)
  draw.rectangle((0,13,2,15),gold)
 else:
  draw.rectangle((4,11,5,14),ink)
  draw.rectangle((10,11,11,14),ink)
  draw.rounded_rectangle((1,5,14,13),3,mid,ink)
  draw.rectangle((3,7,12,10),dark)
  draw.line((3,6,12,6),gold)
  draw.line((4,11,11,11),red)
  draw.line((4,9,6,9),fire)
  if i==3:
   draw.line((7,6,7,11),gold)
   draw.line((9,9,11,9),light)
   draw.polygon([(1,5),(5,2),(10,2),(14,5)],ink)
   draw.line((5,3,10,3),light)
   draw.rectangle((7,1,8,2),gold)
  else:draw.line((11,7,15,3),ink,2)
 path=a/f"textures/item/{n}.png"
 path.parent.mkdir(parents=True,exist_ok=True)
 im.save(path)
 preview.paste(im,(16*i,0),im)
preview.resize((16*len(names)*5,80),Image.Resampling.NEAREST).save("docs/icons.png")
def recipe(name,ingredients,count=1):
 save(d/f"recipe/{name}.json",{"type":"minecraft:crafting_shapeless","ingredients":ingredients,"result":{"id":"cofire:"+name,"count":count}})
recipe("ringing_iron",["minecraft:iron_ingot"]*2+["minecraft:amethyst_shard"],2)
recipe("billet",["cofire:ringing_iron"]*2+["#cofire:charcoal"]*2+["minecraft:string"])
save(d/"tags/item/charcoal.json",{"values":["minecraft:coal","minecraft:charcoal"]})


recipe("brush",["minecraft:feather","minecraft:string","minecraft:bamboo"])
recipe("ink_paper",["minecraft:paper","minecraft:redstone","minecraft:ink_sac"])
for lang in ["zh_cn","en_us"]:
 path=a/f"lang/{lang}.json"
 obj=json.loads(path.read_text("utf8"))
 obj["mxt.pill.cofire.air_reed"]="含芦丸" if lang=="zh_cn" else "Reed Breath Pill"
 obj["mxt.pill.cofire.dew"]="甘露丹" if lang=="zh_cn" else "Dew Pill"
 obj["mxt.talisman.cofire.night"]="夜明符" if lang=="zh_cn" else "Night Sight"
 obj["mxt.talisman.cofire.preserve"]="保鲜符" if lang=="zh_cn" else "Preservation"
 save(path,obj)

recipe("sprig",["minecraft:wheat","minecraft:short_grass"])


for i,grade in enumerate(["low","middle","high","perfect"]):
 obj={"value_multiplier":{"modifier":[0.6,1,1.2,1.4][i]}}
 save(d/f"mxt/quality/{grade}.json",obj)
for lang in ["zh_cn","en_us"]:
 path=a/f"lang/{lang}.json"
 obj=json.loads(path.read_text("utf8"))
 for key,name in zip(["low","middle","high","perfect"],["下品","中品","上品","极品"]):
  obj["mxt.quality.cofire."+key]=name if lang=="zh_cn" else key.title()
 save(path,obj)
recipe("forge_bench",["minecraft:smithing_table","minecraft:anvil","cofire:ringing_iron"])
save(d/"loot_table/blocks/forge_bench.json",{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"cofire:forge_bench"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
save(a/"blockstates/forge_bench.json",{"variants":{"":{"model":"cofire:block/forge_bench"}}})
save(a/"items/forge_bench.json",{"model":{"type":"minecraft:model","model":"cofire:block/forge_bench"}})
save(a/"models/block/forge_bench.json",{"parent":"minecraft:block/cube_bottom_top","textures":{n:"cofire:block/bench_"+n for n in ("top","bottom","side")}})
(a/"textures/block").mkdir(parents=True,exist_ok=True)
for n in ["top","side","bottom"]:
 im=Image.new("RGB",(16,16),ink)
 pen=ImageDraw.Draw(im)
 if n=="top":
  for k,c in enumerate([fire,gold,light,mid,red,mid,light,gold,white]):
   x=1+5*(k%3);y=1+5*(k//3)
   pen.rectangle((x,y,x+3,y+3),dark)
   pen.line((x,y,x+3,y),mid)
   pen.line((x+1,y+2,x+2,y+2),c)
   if k in [0,4,8]:pen.point((x+1,y+1),c)
 else:
  for y in [1,4,7,10,13]:
   pen.rectangle((1,y,14,y+1),dark if y%2 else mid)
  if n=="side":
   for x in [2,12]:
    pen.rectangle((x,3,x+1,14),ink)
    pen.point((x,4),gold)
    pen.point((x,12),gold)
   pen.rectangle((5,6,10,10),ink)
   pen.line((6,9,9,9),red)
   pen.line((7,8,8,8),fire)
 im.save(a/f"textures/block/bench_{n}.png")
for locale in ["zh_cn","en_us"]:
 path=a/f"lang/{locale}.json"
 obj=json.loads(path.read_text("utf8"))
 obj["block.cofire.forge_bench"]="九格砧座" if locale=="zh_cn" else "Forge Bench"
 save(path,obj)
recipe("rain_lamp",["minecraft:brick"]*3+["minecraft:copper_ingot","minecraft:amethyst_shard"])
save(d/"loot_table/blocks/rain_lamp.json",{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"cofire:rain_lamp"}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
save(a/"blockstates/rain_lamp.json",{"variants":{f"phase={i}":{"model":"cofire:block/rain_lamp_"+("lit" if i in (1,3) or i>4 else "cold")} for i in range(11)}})
save(a/"items/rain_lamp.json",{"model":{"type":"minecraft:model","model":"cofire:block/rain_lamp_cold"}})
for mode in ["cold","lit"]:
 im=Image.new("RGB",(16,16),ink)
 pen=ImageDraw.Draw(im)
 for y in range(1,16,3):
  pen.rectangle((0,y,15,y+1),mid if y%2 else dark)
  pen.line((0,y,15,y),light if mode=="lit" else red)
 for x in range(1,16,5):pen.point((x,7),gold)
 im.save(a/f"textures/block/rain_lamp_{mode}.png")
 def box(x,y,z,X,Y,Z,texture):
  return {"from":[x,y,z],"to":[X,Y,Z],"faces":{face:{"texture":"#"+texture} for face in ["up","down","east","west","north","south"]}}
 parts=[box(2,0,2,14,3,14,"body"),box(4,3,4,12,7,12,"body"),box(1,7,1,15,10,15,"body"),box(0,10,0,16,11,16,"body")]
 if mode=="lit":parts.extend([box(5,11,5,11,14,11,"glow"),box(7,14,6,10,16,9,"glow")])
 save(a/f"models/block/rain_lamp_{mode}.json",{"parent":"minecraft:block/block","textures":{"body":"cofire:block/rain_lamp_"+mode,"particle":"#body","glow":"cofire:block/rain_lamp_lit"},"elements":parts})
for locale in ["zh_cn","en_us"]:
 path=a/f"lang/{locale}.json"
 obj=json.loads(path.read_text("utf8"))
 obj["block.cofire.rain_lamp"]="引火陶盏" if locale=="zh_cn" else "Rainfire Lamp"
 save(path,obj)
for locale in ["zh_cn","en_us"]:
 path=a/f"lang/{locale}.json"
 obj=json.loads(path.read_text("utf8"))
 obj["mxt.talisman.cofire.ember"]="飞炭符" if locale=="zh_cn" else "Ember"
 obj["mxt.talisman.cofire.feather"]="缓羽符" if locale=="zh_cn" else "Featherfall"
 save(path,obj)
for locale in ["zh_cn","en_us"]:
 path=a/f"lang/{locale}.json"
 obj=json.loads(path.read_text("utf8"))
 for key,zh,en in [("pill.clear","清炎丸","Cooling Pill"),("pill.vision","明目散","Sight Powder"),("medicinal_property.purge","解毒","Cleanse"),("medicinal_property.restore","补益","Restore"),("medicinal_property.sight","明目","Vision")]:
  reg,id=key.split(".")
  obj["mxt."+reg+".cofire."+id]=zh if locale=="zh_cn" else en
 save(path,obj)

for key,name,ingredients,blank,target,charge in [
 ("shadeglass","斜照镜坯",["minecraft:glass_pane","minecraft:paper"],[3,2,1],[1,1,1],4),
 ("sonar","听空珠坯",["minecraft:glass_pane","cofire:ringing_iron","minecraft:copper_ingot"],[3,4,3],[1,2,1],8)]:
 save(d/f"recipe/optic_{key}.json",dict(type="minecraft:crafting_shapeless",ingredients=ingredients,result={"id":"cofire:optic_blank","components":{"cofire:plan":"cofire:"+key,"minecraft:item_name":{"text":name}}}))
 save(d/f"cofire/optic_plan/{key}.json",dict(blank=blank,target=target,product="cofire:"+key,waste="cofire:glass_chip",costs=[dict(type="saturn:resource",resource="cofire:hearth",amount=charge)]))
save(d/"recipe/reglass.json",dict(type="minecraft:smelting",ingredient="cofire:glass_chip",result={"id":"minecraft:glass_pane"},experience=0,cookingtime=200))

for locale in ["zh_cn","en_us"]:
 path=a/f"lang/{locale}.json"
 strings=json.loads(path.read_text("utf8"))
 for key,cn,en in [
  ("clear_mind","明息散","Clarity Powder"),("warm_breath","暖脉丸","Warming Pill"),
  ("swift_step","轻身散","Lightfoot Powder"),("stone_skin","固岩丸","Stone Skin Pill"),
  ("clear_lung","清肺饮","Clear Lung Tonic"),("night_ear","夜耳散","Night Vigil Powder"),
  ("ember_guard","焰护丸","Ember Ward Pill"),("swift_blood","疾行饮","Fleetfoot Tonic"),
  ("deep_breath","深息丸","Deep Breath Pill")]:
  strings["mxt.pill.cofire."+key]=cn if locale=="zh_cn" else en
 save(path,strings)
