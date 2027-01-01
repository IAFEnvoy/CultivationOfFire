"""Generate original woven paper sprites, talismans and their recipes."""
import json
from pathlib import Path
from PIL import Image
root=Path("src/main/resources")
assets=root/"assets/cofire"
data=root/"data/cofire"
def save(path,obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+"\n")
names={"item.cofire.cloth":("素绢","Plain Silk"),"item.cofire.sig_silk":("夹绢符纸","Silk-lined Paper"),
       "item.cofire.ink_silk":("夹绢朱墨纸","Inked Silk Paper"),"mxt.talisman.cofire.sg_shell":("折甲符","Shell Ward"),
       "mxt.talisman.cofire.sg_ground":("泄雷符","Grounding Ward")}
for i,lang in enumerate(["zh_cn","en_us"]):
    p=assets/f"lang/{lang}.json"
    save(p,{**json.loads(p.read_text()),**{k:v[i] for k,v in names.items()}})
for key,inputs,count in [("cloth",["minecraft:string"]*3,1),("sig_silk",["cofire:reed_paper"]*3+["cofire:cloth"],3)]:
    save(data/f"recipe/{key}.json",dict(type="minecraft:crafting_shapeless",ingredients=inputs,result=dict(id="cofire:"+key,count=count)))
    save(data/f"advancement/recipes/{key}.json",dict(criteria={"found":dict(trigger="minecraft:inventory_changed",conditions=dict(items=[dict(items=inputs[-1])]))},rewards=dict(recipes=["cofire:"+key])))
for key in ["cloth","sig_silk","ink_silk"]:
    save(assets/f"items/{key}.json",dict(model=dict(type="minecraft:model",model="cofire:item/"+key)))
    save(assets/f"models/item/{key}.json",dict(parent="minecraft:item/generated",textures=dict(layer0="cofire:item/"+key)))
    im=Image.new("RGBA",(16,16))
    for y in range(1,15):
        for x in range(3,13):
            a=x+(1 if y<5 else -1 if y>10 else 0)
            edge=x in (3,12) or y in (1,14)
            c="392e46" if edge else "bc9259" if x in (4,11) else ["ffe6ad","fff3ca"][(x+y)%2]
            if key=="cloth" and not edge:c=["98b2c5","d8ede2","bfddd9"][(x+y)%3] if y!=9 else "5d7189"
            if key!="cloth" and not edge and y in (3,12):c="477873" if x%2 else "66aca0"
            if key=="ink_silk" and (x,y) in [(7,5),(8,6),(7,7),(8,7),(9,7),(6,8),(7,8),(8,8),(9,8),(7,9),(8,9)]:c="bf3927"
            im.putpixel((a,y),tuple(bytes.fromhex(c+"ff")))
    im.save(assets/f"textures/item/{key}.png")
for key,route,cost,rank,title,ticks in [("sg_shell","4123658",6,"lianqi","炼气",80),("sg_ground","12365478",10,"jindan","金丹",120)]:
    pattern=dict(strokes=route,inscription="cofire:"+key,costs=[dict(type="saturn:resource",resource="cofire:hearth",amount=cost)],
                 grades=["cofire:"+k for k in ["low","middle","high","perfect"]],dry_ticks=ticks,
                 conditions=[dict(type="mxt:realm",realm="cofire:"+rank,comparison=">=")],requirement=names["mxt.talisman.cofire."+key][0]+"须"+title+"境落印")
    if key=="sg_ground":pattern["substrate"]="cofire:ink_silk"
    save(data/f"cofire/script_pattern/{key}.json",pattern)
    save(data/f"mxt/talisman/{key}.json",dict(type="cofire:shell",duration=100,points=3) if key=="sg_shell" else dict(type="cofire:ground",duration=200,fraction=.5))
