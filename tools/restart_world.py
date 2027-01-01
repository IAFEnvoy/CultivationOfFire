"""Launch isolated GameTest phases in one new world, preserving previous runs."""
from pathlib import Path
import json
import subprocess
import uuid


def run_phases(name, *markers):
    root = Path(__file__).resolve().parents[1]
    world = f"{name}-{uuid.uuid4().hex[:10]}"
    run = root / "build" / world / "build" / f"{name}-restart"
    run.mkdir(parents=True)
    (run / "eula.txt").write_bytes((root / "build/proof-restart/eula.txt").read_bytes())
    terrain = json.dumps({
        "biome": "minecraft:forest",
        "layers": [{"height": 1, "block": "minecraft:bedrock"},
                   {"height": 2, "block": "minecraft:dirt"},
                   {"height": 1, "block": "minecraft:grass_block"}],
    }, separators=(",", ":"))
    natural = name == "land"
    settings = "level-seed=374119\n" if natural else "" if name == "water" else f"generator-settings={terrain}\n"
    (run / "server.properties").write_text(f"""server-ip=127.0.0.1
server-port=0
pause-when-empty-seconds=0
level-name={world}
level-type=minecraft:{"normal" if natural else "flat"}
{settings}online-mode=false
spawn-protection=0
view-distance=3
simulation-distance=3
generate-structures={str(natural).lower()}
""", encoding="ascii")
    for phase, marker in enumerate(markers, 1):
        log = run / f"{world}-{phase}.log"
        print(log, flush=True)
        with log.open("wb") as out:
            subprocess.run([str(root / "gradlew.bat"), f"run{name.title()}Restart",
                            f"-PtestSuiteDir={world}", "--offline", "--no-daemon"],
                           cwd=root, stdout=out, stderr=subprocess.STDOUT, timeout=240, check=True)
        text = log.read_text("utf8", errors="replace")
        if marker not in text or "Encountered an unexpected exception" in text:
            raise SystemExit(f"Expected {marker} in {log}")
        print(next(line for line in text.splitlines() if marker in line), flush=True)
