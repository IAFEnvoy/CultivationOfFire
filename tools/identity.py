from guide import a,d,save
import json
translations={}
def define(reg,key,cn,en,body):
 save(d/f"{reg}/{key}.json",body)
 translations[reg.replace("/",".")+".cofire."+key]=(cn,en)
def item(reg,key,materials):
 name=reg+"_"+key
 carrier="technique_book" if reg=="technique" else reg
 save(d/f"recipe/{name}.json",{"type":"minecraft:crafting_shapeless","ingredients":["minecraft:"+m for m in materials],"result":{"id":"mxt:"+carrier,"components":{"mxt:"+reg:"cofire:"+key}}})
 save(d/f"advancement/recipes/{name}.json",{"parent":"minecraft:recipes/root","criteria":{"found":{"trigger":"minecraft:inventory_changed","conditions":{"items":[{"items":"minecraft:"+materials[-1]}]}}},"rewards":{"recipes":["cofire:"+name]}})
elements=["metal","wood","earth","water","fire"]
for i,key in enumerate(elements):
 define("mxt/element",key,"金木土水火"[i],key.title(),{"color":["#F8D879","#85C773","#CE9660","#70BAF5","#FF7D56"][i],"overcomes":[{"elements":"cofire:"+elements[(i+1)%5],"multiplier":1.12}]})
roots=[
 ("iron_voice","鸣铁","Ringing Iron",{"metal":1},["iron_ingot"]),
 ("twig","春条","Spring Twig",{"wood":1},["oak_sapling"]),
 ("loam","厚壤","Loam",{"earth":1},["clay_ball"]),
 ("tide","归潮","Returning Tide",{"water":1},["kelp"]),
 ("blaze","明焰","Clear Flame",{"fire":1},["blaze_powder"]),
 ("drizzle","雨苗","Rain Shoot",{"water":3,"wood":2},["kelp","oak_sapling"]),
 ("furnace_sand","炉砂","Furnace Sand",{"fire":3,"metal":2},["blaze_powder","iron_ingot"]),
 ("plain","平川","Open Plain",{"earth":2,"water":2,"wood":1},["clay_ball","kelp","oak_sapling"])]
for key,cn,en,weights,materials in roots:
 n=len(weights)-1
 define("mxt/spirit_root",key,cn+"灵根",en+" Root",{"elements":[{"element":"cofire:"+k,"weight":w} for k,w in weights.items()],"cultivation_multiplier":[.96,1,1.04][n],"element_ability_modifier":[1.16,1.08,1.02][n],"conflicting_elements":["cofire:"+e for e in elements]})
 item("spirit_root",key,["amethyst_shard","emerald"]+materials)
for key,cn,en,group,attribute,amount,material in [
 ("light","轻骨","Light Bones","bone","fall_damage_multiplier",-.3,"feather"),
 ("rock","磐骨","Stone Bones","bone","knockback_resistance",.3,"obsidian"),
 ("breath","长息","Long Breath","meridian","oxygen_bonus",2,"nautilus_shell"),
 ("pulse","急脉","Rapid Pulse","meridian","movement_speed",.012,"sugar"),
 ("ear","听微","Fine Hearing","senses","sneaking_speed",.12,"echo_shard"),
 ("sight","辨色","Keen Sight","senses","block_interaction_range",.5,"spyglass")]:
 define("mxt/physique",key,cn,en,{"exclusive_tags":["cofire:"+group],"attribute_modifiers":[] if group!="bone" else [{"attribute":"minecraft:"+attribute,"operation":"add_multiplied_total" if key=="light" else "add_value","amount":amount,"id":"cofire:body/"+key}]})
 item("physique",key,["diamond","amethyst_shard",material])
for key,cn,en,skill,effect,duration,cost,material,color in [
 ("surf","听潮步","Tide Step","踏浪","dolphins_grace",100,8,"prismarine_shard","#4489AD"),
 ("wick","剔芯指","Wick Trimming","遮焰","fire_resistance",60,7,"magma_cream","#C25C34"),
 ("mud","试泥趾","Marsh Step","沉踵","resistance",60,7,"mud","#906947"),
 ("sight","烛照经","Candle Sight","照夜","night_vision",600,10,"glow_ink_sac","#56AA91")]:
 define("saturn/ability",key,skill,effect.replace("_"," ").title(),{"type":"saturn:active","icon":{"id":"minecraft:"+material},"cooldown":240,"costs":[{"type":"saturn:resource","resource":"cofire:hearth","amount":cost}],"entity_action":{"type":"saturn:apply_effect","effect":"minecraft:"+effect,"duration_ticks":duration}})
 define("mxt/technique",key,cn,en,{"primary_color":color,"secondary_color":"#EFE3C2","learn_time":40,"granted_abilities":["cofire:"+key],"exclusive_tags":["cofire:first_art"],"cultivation_modifier":1.05})
 item("technique",key,["book","amethyst_shard",material])
for i,locale in enumerate(["zh_cn","en_us"]):
 path=a/f"lang/{locale}.json"
 obj=json.loads(path.read_text("utf8"))
 obj.update({k:v[i] for k,v in translations.items()})
 save(path,obj)


save(d/"tags/mxt/physique/water_hearing.json",{"values":["cofire:ear"]})
save(d/"tags/mxt/physique/fire_sight.json",{"values":["cofire:sight"]})
