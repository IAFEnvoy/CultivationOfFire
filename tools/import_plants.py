"""Import wild populations and their MXT bindings without a JS runtime."""
import json,re,sys
from pathlib import Path
root=Path(sys.argv[1])
src=root/'data/kubejs'
dest=Path(__file__).resolve().parents[1]/'src/main/resources/data/cofire'
def read(path):
    return json.loads((src/path).read_text(encoding='utf8').replace('kubejs:', 'cofire:'))
def put(path,data):
    p=dest/path
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
script=(root/'startup_scripts/rbc/wild_plants.js').read_text(encoding='utf8')
rows=json.loads(re.search(r'const rbcPlantRows = (\[.*?\n\])',script,re.S)[1])
assert len(rows)==84
for key,name,season,region,window,gate,tier,age,soil in rows:
    for prefix in ['worldgen/placed_feature/rbc/plants','worldgen/configured_feature/rbc/plants','mxt/medicinal_property/rbc/essence']:
        path=f'{prefix}/{key}.json'
        put(path,read(path))
    site=read(f'rbcc/growth_site/rbc/{key}.json')
    path=f'mxt/spirit_herb/rbc/{key}.json'
    herb=read(path)
    herb['growth']['condition']={'type':'cofire:plant_site','region':region,'soil':soil,
        'substrate':site['soil'],'water':{'随地':0,'近水':1,'避水':-1}[site['moisture']]}
    fruit={'bell':'bell_herb','herb_rift':'rift_grain'}.get(key,key)
    herb['growth']['drops']=['cofire:'+fruit]
    put(path,herb)
    tag=f'tags/worldgen/biome/rbc/plant_{region}.json'
    put(tag,read(tag))
for f in (src/'neoforge/biome_modifier/rbc/plants').glob('*.json'):
    put(f.relative_to(src),read(f.relative_to(src)))
