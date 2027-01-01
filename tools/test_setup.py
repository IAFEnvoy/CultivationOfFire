import gzip,struct
from pathlib import Path
p=Path("src/testMod/resources/data/cofire_test/structure/crafts.nbt")
p.parent.mkdir(parents=True,exist_ok=True)
def name(s):return struct.pack(">H",len(s))+s.encode()
def i(n):return struct.pack(">i",n)
def group(key,t,count):return bytes([9])+name(key)+bytes([t])+i(count)
raw=b"\x0a\0\0"+group("size",3,3)+i(5)+i(3)+i(5)+group("palette",10,1)+b"\x08"+name("Name")+name("minecraft:air")+b"\0"+group("blocks",10,0)+group("entities",10,0)+b"\0"
p.write_bytes(gzip.compress(raw,mtime=0))
