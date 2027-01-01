"""Summarize the isolated runNaturalSurvey log. Each sample spans 16 x 16 chunks."""
import argparse
import re
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("log", type=Path)
args = parser.parse_args()
raw = args.log.read_bytes()
text = raw.decode("utf16" if raw.startswith(b"\xff\xfe") else "utf8", errors="replace")
counts = re.findall(r"SURVEY_COUNTS end=(\d+) blocks=\{([^}]*)} chunks=\{([^}]*)}", text)
if not counts:
    raise SystemExit("No completed survey areas")
print("end,ginger_blocks,ginger_chunks,moss_blocks,moss_chunks,vein_types,vein_blocks")
for end, blocks, chunks in counts:
    def parse(row):
        return {k: int(v) for k, v in re.findall(r"([a-z0-9_/]+)=(\d+)", row)}
    b, c = parse(blocks), parse(chunks)
    veins = [n for k, n in b.items() if k.startswith("rbc_vein/")]
    values = [mapping.get("rbc/crop_" + herb, 0) for herb in ("ginger", "moss") for mapping in (b, c)]
    print(end, *values, len(veins), sum(veins), sep=",")
