from wilds import a,d,save
import json
save(d/"mxt/aura_zone/garden.json",{"priority":-200,"aura":{"cofire:hearth":{"amount":160,"regen_per_tick":0.1}},"rules":{"spirit_plant_bonus":1.0}})
for key,cn,en,pillar,material,actions in [
 ("garden","润苗阵","Verdant Array","minecraft:moss_block","minecraft:wheat_seeds",[{"type":"mxt:aura","aura_zone":"cofire:garden"}]),
 ("firewatch","照炉阵","Hearth Watch","minecraft:bricks","minecraft:brick",[{"type":"mxt:buff","abilities":["cofire:wick"]}]),
 ("ward","镇石阵","Stone Ward","minecraft:polished_andesite","minecraft:iron_ingot",[{"type":"mxt:protection","block_break":False,"block_place":False,"block_interact":False,"entity_interact":False,"attack_entity":False,"item_use":False}])]:
 structure=[{"offset":[0,0,0],"state":"minecraft:chiseled_stone_bricks"}]+[{"offset":[x,0,z],"state":pillar} for x,z in [(2,0),(-2,0),(0,2),(0,-2)]]
 save(d/f"mxt/formation/{key}.json",dict(radius=5,structure=structure,actions=actions,lifetime_ticks=6000,activation_costs=[dict(type="saturn:resource",resource="cofire:hearth",amount=18)]))
 save(d/f"recipe/plate_{key}.json",dict(type="minecraft:crafting_shapeless",ingredients=["cofire:ringing_iron","minecraft:amethyst_shard",material],result={"id":"mxt:formation_plate","components":{"mxt:formation_plate":{"allowed":["cofire:"+key],"formation":"cofire:"+key}}}))
 for locale in ["zh_cn","en_us"]:
  path=a/f"lang/{locale}.json"
  obj=json.loads(path.read_text("utf8"))
  obj["mxt.formation.cofire."+key]=cn if locale=="zh_cn" else en
  save(path,obj)
for id,capacity,element,skill in [("double_pot",36,"fire","wick"),("smoke_sword",24,"metal","sight"),("knife",16,"metal","surf")]:
 save(d/f"mxt/artifact/{id}.json",{"items":"cofire:"+id,"spirit_capacity":{"cofire:hearth":capacity},"abilities":["cofire:"+skill],"hold_ticks":30,"require_owner":False,"element":"cofire:"+element})
