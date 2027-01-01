from identity import a,d,save
from assets import recipe
from PIL import Image,ImageDraw
import json,random
rng=random.Random(324)
def block(name,cn,en,plant):
 save(a/f"blockstates/{name}.json",{"variants":{"":{"model":"cofire:block/"+name}}})
 save(a/f"items/{name}.json",{"model":{"type":"minecraft:model","model":"cofire:item/"+name if plant else "cofire:block/"+name}})
 if plant:
  save(a/f"models/item/{name}.json",{"parent":"minecraft:item/generated","textures":{"layer0":"cofire:block/"+name}})
  save(a/f"models/block/{name}.json",{"parent":"minecraft:block/cross","render_type":"minecraft:cutout","textures":{"cross":"cofire:block/"+name}})
 else: save(a/f"models/block/{name}.json",{"parent":"minecraft:block/cube_all","textures":{"all":"cofire:block/"+name}})
 save(d/f"loot_table/blocks/{name}.json",{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"cofire:"+name}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
 for locale in ["zh_cn","en_us"]:
  path=a/f"lang/{locale}.json"
  obj=json.loads(path.read_text("utf8"))
  obj["block.cofire."+name]=cn if locale=="zh_cn" else en
  if plant:obj["mxt.spirit_herb.cofire."+name]=cn if locale=="zh_cn" else en
  save(path,obj)
 save(d/f"neoforge/biome_modifier/{name}.json",{"type":"neoforge:add_features","biomes":"#minecraft:is_overworld","features":"cofire:"+name,"step":"vegetal_decoration" if plant else "underground_ores"})
def feature(name,kind,config,placement):
 save(d/f"worldgen/configured_feature/{name}.json",dict(type="minecraft:"+kind,config=config))
 save(d/f"worldgen/placed_feature/{name}.json",dict(feature="cofire:"+name,placement=placement+[{"type":"minecraft:biome"}]))
block("ringing_ore","鸣铁矿","Ringing Ore",False)
im=Image.new("RGB",(16,16),"#656171")
pen=ImageDraw.Draw(im)
for i in range(65):
 x,y=rng.randrange(16),rng.randrange(16)
 pen.rectangle((x,y,x+rng.randrange(1,4),y+1),rng.choice(["#595869","#797481","#888491","#6E6C7C"]))
for x,y in [(2,4),(7,1),(6,9),(11,6),(12,12),(1,13)]:
 pen.rectangle((x-1,y,x+2,y+2),"#3C3646")
 pen.line((x,y,x+2,y),"#B4E8CD")
 pen.line((x,y+1,x+1,y+1),"#6AABAC")
im.save(a/"textures/block/ringing_ore.png")
for tag in ["mineable/pickaxe","needs_iron_tool"]:save(d.parent/f"minecraft/tags/block/{tag}.json",{"values":["cofire:ringing_ore"]})
feature("ringing_ore","ore",{"size":5,"discard_chance_on_air_exposure":0.15,"targets":[{"target":{"predicate_type":"minecraft:tag_match","tag":"minecraft:stone_ore_replaceables"},"state":{"Name":"cofire:ringing_ore"}}]},[{"type":"minecraft:count","count":5},{"type":"minecraft:in_square"},{"type":"minecraft:height_range","height":{"type":"minecraft:uniform","min_inclusive":{"absolute":-8},"max_inclusive":{"absolute":84}}}])
for kind,ticks in [("smelting",200),("blasting",100)]:
 save(d/f"recipe/{kind}_iron.json",{"type":"minecraft:"+kind,"ingredient":"cofire:ringing_ore","result":{"id":"cofire:ringing_iron"},"experience":.7,"cookingtime":ticks})
for j,(key,cn,en,color,nature,formula,seed) in enumerate([
 ("bell","晨铃","Dawn Bell","#FAB25F","restore","dew","dandelion"),
 ("snow_cup","雪盏","Snow Cup","#B1DFFA","purge","clear","snowball"),
 ("mirror_bean","镜豆","Mirror Bean","#D3AFE7","sight","vision","carrot")]):
 block(key,cn,en,True)
 im=Image.new("RGBA",(16,16))
 pen=ImageDraw.Draw(im)
 pen.line([(8,15),(8,10),(6+j,6),(7+j,3)],"#295345",2)
 for x,y,direction in [(7,13,-1),(8,11,1),(7,9,-1)]:
  pen.polygon([(x,y),(x+5*direction,y-2),(x+6*direction,y-5),(x+2*direction,y-4)],"#35765F")
  pen.line((x+direction,y-1,x+5*direction,y-4),"#8DAE60")
 for x,y in [[(6,2),(10,5)],[(7,3)],[(5,4),(10,2),(11,7)]][j]:
  pen.ellipse((x-2,y-2,x+2,y+2),color,"#473453")
  pen.line((x-1,y-1,x,y-1),"#FFFFDD")
 im.save(a/f"textures/block/{key}.png")
 recipe(key,["minecraft:"+seed,"minecraft:wheat_seeds","minecraft:amethyst_shard"],2)
 save(d/f"mxt/spirit_herb/{key}.json",{"blocks":["cofire:"+key],"growth":{"mature_age":1,"max_age":3,"growth_rate":.005,"wild_age":1,"drops":["cofire:"+key]},"main_effects":{"cofire:"+nature:1},"quality_by_age":[{"min_age":i+1,"quality":"cofire:"+v} for i,v in enumerate(["low","middle","high"])]})
 feature(key,"simple_block",{"to_place":{"type":"minecraft:simple_state_provider","state":{"Name":"cofire:"+key}}},[{"type":"minecraft:rarity_filter","chance":10},{"type":"minecraft:in_square"},{"type":"minecraft:heightmap","heightmap":"MOTION_BLOCKING_NO_LEAVES"},{"type":"minecraft:block_predicate_filter","predicate":{"type":"minecraft:all_of","predicates":[{"type":"minecraft:matching_blocks","blocks":["minecraft:air"]},{"type":"minecraft:matching_block_tag","tag":"minecraft:supports_vegetation","offset":[0,-1,0]}]}}])
 path=d/f"cofire/formula/{formula}.json"
 obj=json.loads(path.read_text("utf8"))
 obj["main"]=[v for v in ([obj["main"]] if isinstance(obj["main"],str) else obj["main"]) if v!="cofire:"+key]+["cofire:"+key]
 save(path,obj)



