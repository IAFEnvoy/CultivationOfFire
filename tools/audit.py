from pathlib import Path
from collections import Counter
import csv,json,re
base=Path("D:/PrismLauncher/instances/踏逆仙尘")
d=base/"work/mxt-content-design"
k=base/"minecraft/kubejs"
out=[]
for p in sorted(d.rglob("*")):
 if p.suffix not in (".md",".csv",".json",".inc",".txt") or "runtime" in p.relative_to(d).parts:continue
 s=p.read_text("utf-8-sig",errors="replace")
 if p.suffix==".csv":
  rows=list(csv.DictReader(s.splitlines()))
  summary=str(len(rows))+" 行 "+",".join(rows[0] if rows else [])
  if "新案" in p.name:print(p.name,Counter(x['工艺族'] for x in rows))
 elif p.suffix==".md":summary=" / ".join(re.findall("^## (.*)",s,re.M))
 else:summary=str(len(s))+" 字符"
 out.append(f"- {p.relative_to(d).as_posix()}　{summary}")
Path("docs/设计索引.md").write_text("# 设计资料索引\n\n"+"\n".join(out),encoding="utf8")
for folder in ("startup_scripts","server_scripts","data","assets"):
 files=list((k/folder).rglob("*.*"))
 print(folder,len(files))
 for p in files:
  if p.suffix in (".js",".json"):p.read_bytes()
for root in [Path("E:/Java")/m/"src/main/java" for m in "MiXianTu Saturn AlchemyWorkstations ForgingWorkstations TalismanWorkstations RBCCore System NPCOverhaul Causality".split()]+[Path("E:/Website/docs/docs-zh")]:
 files=list(root.rglob("*.java" if root.name=="java" else "*.md*"))
 print(root,len(files),sum(bool(re.search("Pill|Artifact|Talisman|炼器|画符|炼丹",f.read_text("utf8",errors="replace"))) for f in files))
data=k/"data/kubejs"
print(Counter('/'.join(p.relative_to(data).parts[:2]) for p in data.rglob("*.json")).most_common(40))
