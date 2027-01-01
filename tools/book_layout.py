"""Generate the AUI book entry. Markdown export is opt-in."""
import json
import sys
from pathlib import Path

HERE=Path(__file__).resolve().parent
RECIPE=HERE.parent/"src/main/resources/data/cofire/recipe/field_notes.json"
SOURCE=HERE/"field_notes_zh.json"
VOLUMES=[
    ("begin","入门与修行","Cultivation",[1,33,34,35,18,19,20,23,24,25,61,62,63,64,65,66,67]),
    ("flames","异火与传承","Spirit Flames",[101,102,103,104,42,16,17,28,29]),
    ("herbs","灵植与医药","Herbalism",[21,15,92,93,132,133]),
    ("alchemy","丹炉与丹方","Alchemy",[6,60,107,108,105,106,32,11,110,12,38,39,40,109,*range(94,101)]),
    ("forge","炼器与淬火","Forging",[2,3,4,5,7,37,41,*range(52,58),8,9,10,22,31,89,127]),
    ("arms","兵宝与试器","Arms and Relics",[*range(111,127),128]),
    ("ink","符纸与笔法","Brushwork",[13,14,30,36,45,46,47,75,76,48,49,79,80]),
    ("seals","符箓与阵法","Seals and Arrays",[43,44,50,51,58,59,77,78,*range(81,89),26,27]),
    ("travel","行旅与日用","Travel and Tools",[129,130,131,134,135,136,*range(68,75),90,91])
]

def markdown(pages):
    import re
    english=json.loads((HERE/"field_notes_en.json").read_text(encoding="utf8"))
    assigned=[i for *_,ids in VOLUMES for i in ids]
    if sorted(assigned)!=list(range(1,len(pages)+1)):
        raise ValueError("Check VOLUMES for duplicate or missing entries")
    for locale in ("zh_cn","en_us"):
        zh=locale=="zh_cn"
        dest=HERE.parent/"src/main/resources/assets/cofire/handbook"/locale
        dest.mkdir(parents=True,exist_ok=True)
        index=["# "+("炉边手记" if zh else "Fireside Notes"),""]
        for name,cn,en,ids in VOLUMES:
            index.append(f"- [{cn if zh else en}]({name}.md)")
            out=[]
            for i in ids:
                raw=pages[i-1] if zh else english[str(i)]
                title,_,body=raw.partition("\n")
                title=re.sub(r"^[一二三四五六七八九十]+　","",title)
                out.extend(["## "+title,"",body.strip(),""])
            (dest/(name+".md")).write_text("\n".join(out),encoding="utf8")
        (dest/"index.md").write_text("\n".join(index)+"\n",encoding="utf8")

def render():
    pages=json.loads(SOURCE.read_text(encoding="utf8"))
    recipe=json.loads(RECIPE.read_text(encoding="utf8"))
    if "--export-markdown" in sys.argv:
        markdown(pages)
    recipe["result"]={"id":"cofire:field_notes"}
    RECIPE.write_text(json.dumps(recipe,ensure_ascii=False,indent=2)+"\n",encoding="utf8")

if __name__=="__main__":
    render()
