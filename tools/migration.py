from pathlib import Path
import csv,json,re,sys
approved={row[1] for row in csv.reader(open("docs/注册映射.tsv",encoding="utf8"),delimiter="\t") if row[0]=="item"}
root=Path(sys.argv[1])/"data/kubejs"
with open("docs/迁移.csv","w",encoding="utf-8-sig",newline="") as out:
 w=csv.writer(out)
 w.writerow(["来源","旧定义ID","旧物品及引用","原组件及规则","新物品ID","新组件","获取方式","配方变化","存档策略","旧附属替代"])
 for group in ["mxt/pill","mxt/medicinal_property","mxt/talisman","mxt/spirit_herb","mxt/technique","mxt/formation","mxt/artifact","mxt_forging/forging_blueprint","mxt_forging/forging_method","mxt_forging/blueprint_binding","recipe/rbc/elixir","recipe/rbc/drawing"]:
  files=sorted((root/group).rglob("*.json"))
  print(group,len(files))
  for p in files:
   raw=p.read_text("utf-8-sig")
   obj=json.loads(raw)
   refs=sorted(set(re.findall(r'"((?:kubejs|mxt|minecraft):[a-z_0-9./-]+)"',raw)))
   key=p.relative_to(root/("recipe" if group.startswith("recipe/") else group)).with_suffix("").as_posix()
   name=key.split("/")[-1]
   if group=="mxt_forging/forging_blueprint" and "kubejs:"+key not in approved: continue
   if group=="mxt_forging/blueprint_binding" and key=="rbc/manual":
    obj["blueprints"]=[s for s in obj["blueprints"] if s in approved]
    refs=sorted(set(obj["blueprints"]+[obj["items"]]))
   target=["待核"]*4
   if group in ("mxt/artifact","mxt_forging/forging_blueprint","mxt_forging/blueprint_binding") and key in ("rbc/sword","rbc/knife","rbc/dual"):
    target=["cofire:"+dict(sword="smoke_sword",knife="knife",dual="double_pot")[name],"MXT 品质，法器定义另查绑定","鸣铁双胎试器","焊接走料或保留双腔"]
   if group=="mxt/pill" and key=="rbc/air_reed":
    target=["mxt:pill","MXT 丹药 cofire:air_reed","甘蔗、干海带和黏液球","六灵，380–460 凝丹，水下呼吸三秒"]
   if group=="mxt_forging/forging_blueprint" and key in ("rbc/g_sonar","rbc/g_shadeglass"):
    target=["cofire:"+name[2:],"镜坯 cofire:surface 加工记录，成品按物品区分","砂轮粗细磨，锻造台验光","玻璃板配纸或鸣铁与铜，独立环境使用原版材料"]
   if group in ("mxt/talisman","recipe/rbc/drawing") and key in [prefix+n for prefix in ("rbc/","rbc/drawing/") for n in ("fresh","sg_down","sg_spark")]:
    target=["mxt:talisman","MXT 符箓 cofire:"+dict(fresh="preserve",sg_down="feather",sg_spark="ember")[name],"朱墨符纸在制图台试气","按九格符路判定"]
   ward=group in ("mxt/talisman","recipe/rbc/drawing") and name in ("sg_shell","sg_ground")
   if ward: target=["mxt:talisman","MXT 符箓 cofire:"+name,"夹绢取墨，金丹落印" if name=="sg_ground" else "芦纸取墨，炼气落印","九格试气，单次护持"]
   w.writerow([group,"kubejs:"+key," ".join(refs),json.dumps(obj,ensure_ascii=False,separators=(",",":")),*target,"旧档保留原注册","独立路线" if ward else "未替代"])

rows=[['g_keel','压舷石','鸣铁衬皮阵钉各一，定脚八灵','衡舟偏载，筑基后持石登记停舟'],['g_buoy','分汊漂','芦纸朱砂藤线各一，定脚四灵','试偏载后交付，使用四灵'],['g_plumb','直井坠','一藤线一阵钉，制箭台配平，水锅试载','三十秒，测井十二格'],['peg', '阵钉', '铁粒配木棍', '工作台无序合成'], ['cord', '藤线', '线配海带', '一次两份'], ['g_pole', '探滩篙', '两藤线一阵钉，制箭台配平，水锅试载', '空载后偏载，倾覆留架重绑']]
with open("docs/迁移.csv","a",encoding="utf8",newline="") as out:
 w=csv.writer(out)
 for k,title,method,change in rows:
  w.writerow(['KubeJS物品','kubejs:rbc/'+k,'kubejs:rbc/'+k,title,'cofire:'+k,'cofire:pole_rig 记录在坯件' if k in ('g_pole','g_plumb','g_buoy','g_keel') else '普通物品',method,change,'保留原注册，不自动换物','独立路线'])
