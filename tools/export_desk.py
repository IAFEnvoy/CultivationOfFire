"""Export the paper and brush as independent parts of the Blockbench desk."""
from pathlib import Path
import json

root=Path(__file__).resolve().parents[1]
assets=root/"src/main/resources/assets/cofire"
desk=json.loads((root/"models/script_desk.bbmodel").read_text("utf8"))
textures={str(i):"cofire:block/"+Path(t["name"]).stem for i,t in enumerate(desk["textures"])}
textures["particle"]="cofire:block/desk_wood"
parts={"base":[],"paper":[],"pen":[]}
for cube in desk["elements"]:
    name=cube["name"].split("_")[0]
    group="paper" if name=="paper" else "pen" if name in ("brush","iron") else "base"
    box={k:[round(x+y,3) for x,y in zip(cube[k],[8,0,8])] for k in ("from","to")}
    box["faces"]={k:dict(texture="#"+str(v["texture"]),uv=v["uv"]) for k,v in cube["faces"].items()}
    parts[group].append(box)
states=[]
for part,boxes in parts.items():
    model="script_desk_"+part
    data=dict(parent="minecraft:block/block",textures=textures,elements=boxes)
    (assets/f"models/block/{model}.json").write_text(json.dumps(data,indent=2)+"\n","utf8")
    state={"apply":{"model":"cofire:block/"+model}}
    if part!="base":state["when"]={part:"true"}
    states.append(state)
(assets/"blockstates/script_desk.json").write_text(json.dumps(dict(multipart=states),indent=2)+"\n","utf8")
