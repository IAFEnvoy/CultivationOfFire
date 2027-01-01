from assets import a,d,save,recipe
import json
rows=[
 ("lianqi","炼气",10,0,"minecraft:amethyst_shard","紫水晶碎片"),
 ("zhuji","筑基",120,20,"cofire:ringing_iron","鸣铁"),
 ("jindan","金丹",240,35,"minecraft:gold_block","金块"),
 ("yuanying","元婴",480,45,"minecraft:ender_pearl","末影珍珠"),
 ("huashen","化神",840,55,"minecraft:blaze_rod","烈焰棒"),
 ("heti","合体",600,60,"minecraft:ghast_tear","恶魂之泪"),
 ("dongxu","洞虚",720,65,"minecraft:echo_shard","回响碎片"),
 ("hedao","合道",1800,80,"minecraft:dragon_breath","龙息"),
 ("dujie","渡劫",2400,90,"minecraft:nether_star","下界之星")]
save(d/"saturn/resource/hearth.json",dict(default_value=0,min=0,max=100))
save(d/"mxt/aura/hearth.json",dict(resource="cofire:hearth",first_realm="cofire:lianqi",regen=0.1,resource_to_cultivation={"multiplier":1,"max_per_tick":0.05},cultivation_to_resource={"multiplier":0,"max_per_tick":0}))
save(d/"mxt/cultivation/hearth.json",dict(priority=-100,tick_interval=20,absorb_amount=1))
save(d/"mxt/aura_zone/overworld.json",dict(priority=-100,dimensions=["minecraft:overworld"],aura={"cofire:hearth":{"amount":100}}))
recipe("manual",["minecraft:book","minecraft:charcoal"])
for i,(key,name,xp,qi,item,label) in enumerate(rows):
 costs=[dict(type="saturn:item",items=item,amount=1)]
 if qi: costs.append(dict(type="saturn:resource",resource="cofire:hearth",amount=qi))
 realm=dict(aura="cofire:hearth",minor_stages=9,breakthrough_exp=xp,max_experience=xp,costs=costs)
 realm["cultivate_condition"]={"type":"cofire:hearth_method"}
 if i+1<len(rows):realm["next_realm"]="cofire:"+rows[i+1][0]
 if key=="yuanying":realm["tribulation"]="cofire:ember_thunder"
 save(d/f"mxt/realm_stage/{key}.json",realm)
for locale in ["zh_cn","en_us"]:
 zh=locale=="zh_cn"
 path=a/f"lang/{locale}.json"
 obj=json.loads(path.read_text("utf8"))
 for token,cn,en in [
  ("mortal","凡人","Mortal"),("stage"," %s重"," %s"),("qi"," · 灵力 %s"," · Qi %s"),
  ("progress"," · 修为 %s/%s"," · Progress %s/%s"),("ready"," · 潜行突破"," · Sneak to advance"),
  ("unpaid"," · 待备引子或灵力"," · Need offering or qi"),("active","吐纳 · ","Cultivating · "),
  ("stop_first","先普通右击收功，再潜行用诀","Use normally to stop, then sneak-use the manual"),
  ("other_method","请先结束当前功法的修炼，再用炉心诀。","End your current cultivation method before using the Heart of the Furnace Manual."),
  ("reserved","（另预留餐费 %s 灵）"," (%s reserved for watch meals)"),
  ("short"," · 再恢复 %s 灵可付破境灵力"," · Recover %s more qi before advancing"),
  ("rest","收功 · ","Resting · ")]:
  obj["cofire.manual."+token]=cn if zh else en
 for key,name,xp,qi,item,label in rows:
  obj["mxt.realm_stage.cofire."+key]=name if zh else key.title()
  obj["guide.cofire."+key]=f"入{name}需{label}×1、{qi}灵" if zh else f"{key.title()} · 1 {item}, {qi} qi"
 obj["guide.cofire.dujie"]+="。潜行用诀点镇石阵心卸印，或值守时点营火邀同伴接班。独守三阵九雷，过关后再潜行用诀入境" if zh else ". Sneak-use the manual on your Stone Ward core, or on a lit campfire while on watch to invite a companion. Survive three waves alone, then sneak-use the manual again"
 for reg in ["mxt.aura","mxt.cultivation","saturn.resource"]:
  obj[reg+".cofire.hearth"]="炉心吐纳" if zh else "Hearth Breathing"
 save(path,obj)


def branch(condition,value):return {"condition":condition,"value":value}
def conditional(branches,fallback):return {"type":"saturn:conditional","branches":branches,"fallback":fallback}
def curve(base,delta,bonus,physique,scale):
 branches=[]
 for i,(key,*_) in enumerate(rows):
  realm={"type":"mxt:realm","realm":"cofire:"+key}
  levels=[branch(dict(realm,min_minor_stage=j),(base[i]+delta[i]*j)/scale) for j in range(8,0,-1)]
  if key=="lianqi":
   realm={"type":"saturn:and","conditions":[{"type":"mxt:has_realm","aura":"cofire:hearth"},realm]}
  branches.append(branch(realm,conditional(levels,base[i]/scale)))
 return {"type":"saturn:sum","summands":[conditional(branches,base[0]/scale),conditional([branch({"type":"mxt:has_physique","physique":"cofire:"+physique},bonus/scale)],0)]}
capacity=curve([56,84,120,164,216,276,348,428,520],[3,4,5,6,7,8,9,10,15],15,"breath",1)
regen=curve([2,4.25,5.5,6.75,8,9.25,10.5,11.75,13],[.25]+[.125]*7+[.25],1,"pulse",20)
save(d/"saturn/resource/hearth.json",dict(default_value=0,min="cofire_reserved_qi",max=capacity))
path=d/"mxt/aura/hearth.json"
aura=json.loads(path.read_text("utf8"))
for term in regen["summands"]:
 term["branches"].insert(0,branch({"type":"cofire:using_free_flight"},0))
aura["regen"]=regen
save(path,aura)

# Idle counts the strike tick. Add one for 44/34/24 tick spacing and 100 ticks between waves.
beats=[]
for wave in range(3):
 for strike in range(3):
  beats.extend([
   dict(type="saturn:action",action=dict(type="mxt:spawn_lightning",visual_only=True,thickness=1+wave*.5)),
   dict(type="saturn:action",action=dict(type="saturn:damage",damage_type="minecraft:lightning_bolt",amount=2+wave)),
   dict(type="saturn:idle",duration=101 if strike==2 and wave<2 else 45-wave*10)])
save(d/"mxt/tribulation/nine_thunders.json",dict(success_action=dict(type="cofire:nine_complete"),windup=100,darken_sky=True,
 storm_cloud=dict(cloud_color="#FF28233E",lightning_color="#FFDCF5FF",thickness=10.0,radius=72.0,y=180),timeline=beats))
