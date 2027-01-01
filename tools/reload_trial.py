"""Run two dedicated starts in an isolated directory with a local test pack."""
import json

import subprocess
from pathlib import Path

root = Path(__file__).resolve().parents[1]
run = root / "build/proof-reload"
pack = run / "world/datapacks/trial"
entry = Path("data/cofire/cofire/balance_plan/buoy_blank.json")
plan = pack / entry
if not plan.exists():
    plan.parent.mkdir(parents=True, exist_ok=True)
    data = json.loads((root / "src/main/resources" / entry).read_text())
    data["seconds"] = 61
    plan.write_text(json.dumps(data))
    (pack / "pack.mcmeta").write_text('{"pack":{"description":"Reload trial","min_format":94,"max_format":120}}')
    (run / "server.properties").write_text("server-ip=127.0.0.1\nserver-port=0\nlevel-type=minecraft:flat\nview-distance=3\nsimulation-distance=3\n")
if not (run / "eula.txt").exists() and (root / "build/proof-restart/eula.txt").exists():
    (run / "eula.txt").write_bytes((root / "build/proof-restart/eula.txt").read_bytes())
expected = json.loads(plan.read_text())["seconds"]
for cycle in (1, 2):
    log = root / f"build/reload{cycle}.log"
    with log.open("wb") as out:
        subprocess.run([str(root / "gradlew.bat"), "runProofReload"], cwd=root,
                       stdout=out, stderr=subprocess.STDOUT, check=True, timeout=240)
    msg = f"RELOAD_PASS tag changed, seconds {expected} -> {expected}"
    if msg.encode() not in log.read_bytes() or json.loads(plan.read_text())["seconds"] != 123 - expected:
        raise RuntimeError(f"Check {log}")
    print(msg)
    expected = 123 - expected
