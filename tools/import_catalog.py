"""Import item assets, crop/vein resources, and a complete KubeJS migration map."""
from pathlib import Path
import json, re, shutil, sys

root=Path(sys.argv[1])
scripts=root/'startup_scripts/rbc'
res=Path(__file__).resolve().parents[1]/'src/main/resources'
assets=res/'assets/cofire'
base_lang=json.loads((assets/'lang/zh_cn.json').read_text(encoding='utf8'))
base_lang={k:v for k,v in base_lang.items()
           if not k.startswith('item.cofire.rbc.') and not k.startswith('block.cofire.rbc.')}

merged={'peg','cord','sig_silk','cool_powder','trace_foil','g_pole','g_plumb','g_hook','g_buoy','g_scale','knife','needle','g_keel'}
renamed={'cloth':'moon_silk','bell':'bell_herb','herb_rift':'rift_grain','ore_bolt':'bolt_glass'}
# Only reimport items approved in the standalone migration map.
approved={line.split('\t')[1] for line in (res.parents[2]/'docs/注册映射.tsv').read_text(encoding='utf8').splitlines() if line.startswith('item\t')}
rows=[]
legacy={}
lang=dict(base_lang)

def emit(path,obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n',encoding='utf8')

def copy_texture(old_path,new_path):
    source=root/'assets/kubejs/textures'/f'{old_path}.png'
    target=assets/'textures'/f'{new_path}.png'
    target.parent.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(source,target)
    metadata=source.with_suffix('.png.mcmeta')
    if metadata.is_file():
        shutil.copyfile(metadata,target.with_suffix('.png.mcmeta'))

def add(kind,path,value,category,name,old_id=None):
    rows.append((kind,path,str(value),category,name))
    if old_id is not None: legacy[path]=old_id
    if value!='existing':
        lang[f'{kind}.cofire.{path.replace("/",".")}']=name

for p in sorted((scripts/'items').glob('*.js')):
    source=p.read_text(encoding='utf8')
    match=re.search(r'const samples = (\[.*?\n\])',source,re.S)
    if not match: raise ValueError(f'No item list in {p}')
    for old_id,name,texture,size in json.loads(match.group(1)):
        if not old_id.startswith('kubejs:rbc/') or not texture.startswith('kubejs:item/'):
            raise ValueError(f'Unexpected item row {old_id}')
        if old_id not in approved: continue
        old_path=old_id.removeprefix('kubejs:rbc/')
        path=renamed.get(old_path,old_path)
        legacy[path]=old_id
        if path in merged:
            add('item',path,'existing',p.stem,name,old_id)
            continue
        add('item',path,size,p.stem,name,old_id)
        held=p.stem=='weapons' or ('parentModel' in source and old_path in {'sword','g_kite'})
        emit(assets/f'items/{path}.json',{'model':{'type':'minecraft:model','model':f'cofire:item/{path}'}})
        emit(assets/f'models/item/{path}.json',{
            'parent':f'minecraft:item/{"handheld" if held else "generated"}',
            'textures':{'layer0':f'cofire:item/{path}'}})
        copy_texture(texture.removeprefix('kubejs:'),f'item/{path}')

plant_text=(scripts/'wild_plants.js').read_text(encoding='utf8')
plants=json.loads(re.search(r'const rbcPlantRows = (\[.*?\n\])',plant_text,re.S)[1])
if len(plants)!=84: raise ValueError(f'Expected 84 crop rows, saw {len(plants)}')
for key,name,*_,soil in plants:
    path='rbc/crop_'+key
    old='kubejs:'+path
    add('block',path,soil,'plants',name,old)
    state=json.loads((root/'assets/kubejs'/f'blockstates/{path}.json').read_text(encoding='utf8').replace('kubejs:','cofire:'))
    emit(assets/f'blockstates/{path}.json',state)
    for age in range(4):
        model_path=f'models/block/rbc/plants/{key}_{age}.json'
        model=json.loads((root/'assets/kubejs'/model_path).read_text(encoding='utf8').replace('kubejs:','cofire:'))
        emit(assets/model_path,model)
        tex=next(iter(model['textures'].values())).removeprefix('cofire:')
        copy_texture(tex,tex)
for soil in {row[-1] for row in plants}:
    source=root/'data/kubejs'/f'tags/block/rbc/plant_soil_{soil}.json'
    target=res/'data/cofire'/f'tags/block/rbc/plant_soil_{soil}.json'
    emit(target,json.loads(source.read_text(encoding='utf8')))

vein_text=(scripts/'ore_veins.js').read_text(encoding='utf8')
veins=json.loads(re.search(r'global.rbcOreVeins = (\{.*?\n\})',vein_text,re.S)[1])
if len(veins)!=24: raise ValueError(f'Expected 24 vein rows, saw {len(veins)}')
for old,row in veins.items():
    path=old.removeprefix('kubejs:')
    add('block',path,row['name'],'veins',row['name']+'矿脉',old)
    model='block/'+path
    emit(assets/f'blockstates/{path}.json',{'variants':{'':{'model':'cofire:'+model}}})
    emit(assets/f'models/{model}.json',{'parent':'minecraft:block/cube_all','textures':{'all':'cofire:'+model}})
    copy_texture(model,model)

if len(rows)!=680 or len({(r[0],r[1]) for r in rows})!=680:
    raise ValueError(f'Expected 680 unique entries, got {len(rows)}')

(assets/'lang/zh_cn.json').write_text(json.dumps(lang,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
mapping=['类型\t旧ID\t新ID\t分类\t名称']
for kind,path,value,category,name in rows:
    old=legacy[path]
    mapping.append(f'{kind}\t{old}\tcofire:{path}\t{category}\t{name}')
(res.parents[2]/'docs/注册映射.tsv').write_text('\n'.join(mapping)+'\n',encoding='utf8')
