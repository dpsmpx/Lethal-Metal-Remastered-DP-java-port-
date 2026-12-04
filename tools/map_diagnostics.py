#!/usr/bin/env python3
"""Read-only diagnostic map: column-major tile geometry and original objects."""
import argparse
import csv
import json
import struct
from collections import Counter
from pathlib import Path
from xml.sax.saxutils import escape

parser = argparse.ArgumentParser()
parser.add_argument("--output", type=Path, required=True)
parser.add_argument("--trace", type=Path)
args = parser.parse_args()
root = Path(__file__).resolve().parents[1] / ".upstream/res/Nokia3510i_ref/jar"
data = (root / "map1.map").read_bytes()
tiles = (root / "tid4.dat16").read_bytes()
w, h = data[:2]
flags = dict(zip(tiles[1:1+tiles[0]*2:2], tiles[2:1+tiles[0]*2:2]))
grid = [[flags.get(data[2+x*h+y], 0) for x in range(w)] for y in range(h)]
names = {0:"spawn",1:"health",4:"ammo",5:"shooter",6:"slasher",7:"finish",8:"checkpoint",9:"text",10:"terminal",11:"lift",15:"mine"}
lengths = {0:5,1:1,4:1,5:8,6:7,7:1,8:0,10:1,11:3,15:1}
offset = 2+w*h
count = data[offset]
offset += 1
objects=[]
for _ in range(count):
    typ, x, y = struct.unpack_from("<BHH", data, offset)
    offset += 5
    size = 1+data[offset] if typ==9 else lengths[typ]
    params = list(data[offset:offset+size])
    offset += size
    objects.append({"type":typ,"name":names[typ],"x":x,"y":y,"parameters":params})
assert offset==len(data) and (w,h,count)==(25,25,27)
assert {(o["x"],o["y"]) for o in objects if o["type"]==0}=={(30,340)}
assert {(o["x"],o["y"]) for o in objects if o["type"]==7}=={(335,32)}
terminals={o["parameters"][0]:o for o in objects if o["type"]==10}
lifts={o["parameters"][0]:o for o in objects if o["type"]==11}
assert set(terminals)==set(lifts)=={2,3,4,5}
trace=[]
if args.trace and args.trace.exists():
    with args.trace.open(newline="") as stream:
        for row in csv.DictReader(stream):
            x,y=int(row["x"]),int(row["y"])
            if row["stage"].startswith("spawn") and trace and trace[-1] is not None:
                trace.append(None)
            if 0<=x<w*16 and 0<=y<h*16:
                trace.append((x,y))
args.output.mkdir(parents=True,exist_ok=True)
report={"width_tiles":w,"height_tiles":h,"tile_size":16,"storage_order":"column-major",
        "collision_flags":{"up":1,"down":2,"left":4,"right":8,"ladder":16},
        "objects":objects,"tile_flags":grid,"terminal_lift_ids":sorted(terminals),
        "trace_points":sum(point is not None for point in trace)}
(args.output/"original-map.json").write_text(json.dumps(report,indent=2)+"\n")
svg=['<svg xmlns="http://www.w3.org/2000/svg" width="840" height="880" viewBox="0 0 420 440">',
     '<rect width="420" height="440" fill="#141820"/>',
     '<text x="10" y="13" fill="#eee" font-size="8">Original level: collision geometry + QA input trace</text>',
     '<g transform="translate(10 20)">']
for y,row in enumerate(grid):
    for x,flag in enumerate(row):
        px,py=x*16,y*16
        svg.append(f'<rect x="{px}" y="{py}" width="16" height="16" fill="{("#444c58" if flag==15 else "#1e252e")}" stroke="#303843" stroke-width=".25"/>')
        for bit,x1,y1,x2,y2 in [(1,0,0,16,0),(2,0,16,16,16),(4,0,0,0,16),(8,16,0,16,16)]:
            if flag&bit:
                svg.append(f'<path d="M{px+x1} {py+y1} L{px+x2} {py+y2}" stroke="#b0b8c0" stroke-width="1"/>')
        if flag&16:
            svg.append(f'<path d="M{px+5} {py}v16 M{px+11} {py}v16 M{px+5} {py+4}h6 M{px+5} {py+12}h6" stroke="#e0b36b" fill="none"/>')
colors={0:"#6ee7a0",7:"#ffd166",8:"#62d9e8",10:"#d2a9fa",11:"#d2a9fa",5:"#ff7777",6:"#ff7777",15:"#ff7777"}
for obj in objects:
    x,y=obj["x"],obj["y"]
    label=obj["name"]
    if obj["type"] in (10,11):label+=str(obj["parameters"][0])
    svg.append(f'<circle cx="{x}" cy="{y}" r="2.8" fill="{colors.get(obj["type"],"#aeb8c6")}"/>')
    svg.append(f'<text x="{x+3}" y="{y-3}" fill="#f3f4f6" font-size="5">{escape(label)}</text>')
if trace:
    segments=[[]]
    for point in trace:
        if point is None:
            segments.append([])
        else:
            segments[-1].append(point)
    for segment in segments:
        if len(segment)<2:
            continue
        points=" ".join(f"{x},{y}" for x,y in segment)
        svg.append(f'<polyline points="{points}" stroke="#4cf6b0" stroke-width="1.5" fill="none"/>')
svg.extend(['</g>','<text x="10" y="433" font-size="7" fill="#ddd">Edges = collision flags; gold = ladders; green line = actual observed trace.</text>','</svg>'])
(args.output/"original-map.svg").write_text("\n".join(svg)+"\n")
print(f"PASS: map diagnostics: {w}x{h}, {count} objects, four terminal/lift pairs, {len(trace)} trace samples")
