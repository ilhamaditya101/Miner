#!/usr/bin/env python3
"""Menyiapkan bbmodel untuk ModelEngine: format Generic, dipusatkan di (0,0,0), bone hitbox.
Pemakaian: python3 convert_models.py <folder bbmodel asli> <folder output>"""
import json
import sys
import uuid
from pathlib import Path

# sumber -> (model id, geser x/y/z dalam pixel, skala)
MODELS = {
    "iron.bbmodel": ("silverite_ore", None, 2.5),
    "washing_station.bbmodel": ("silverite_washing_station", (-8, 0, -8), 1.0),
    "silverite_smeltery.bbmodel": ("silverite_smelter", (-8, 16, -8), 1.0),
}

def walk(nodes):
    for node in nodes:
        if isinstance(node, dict):
            yield node
            yield from walk(node.get("children", []))

def transform(model, shift, scale):
    def move(point):
        return [round((point[i] + shift[i]) * scale, 4) for i in range(3)]
    for element in model["elements"]:
        for key in ("from", "to", "origin", "position"):
            if key in element:
                element[key] = move(element[key])
    for node in list(model.get("groups", [])) + list(walk(model.get("outliner", []))):
        if "origin" in node:
            node["origin"] = move(node["origin"])

def add_hitbox(model):
    names = [g.get("name") for g in model.get("groups", [])] + [n.get("name") for n in walk(model["outliner"])]
    if "hitbox" in names:
        return
    points = [p for e in model["elements"] for p in (e["from"], e["to"])]
    top = max(p[1] for p in points)
    half = min(max(abs(p[0]) for p in points), max(abs(p[2]) for p in points))
    cube_id, group_id = str(uuid.uuid4()), str(uuid.uuid4())
    model["elements"].append({
        "name": "hitbox", "type": "cube", "uuid": cube_id, "box_uv": False,
        "from": [-half, 0, -half], "to": [half, top, half], "origin": [0, 0, 0],
        "faces": {f: {"uv": [0, 0, 0, 0], "texture": None} for f in ("north", "east", "south", "west", "up", "down")},
    })
    group = {"name": "hitbox", "uuid": group_id, "origin": [0, 0, 0], "export": True, "visibility": True}
    if model.get("groups"):
        model["groups"].append(dict(group))
        model["outliner"].append({"uuid": group_id, "isOpen": False, "children": [cube_id]})
    else:
        model["outliner"].append(dict(group, children=[cube_id]))

def main(source, target):
    target.mkdir(parents=True, exist_ok=True)
    for name, (model_id, shift, scale) in MODELS.items():
        model = json.loads((source / name).read_text(encoding="utf-8"))
        transform(model, shift or (0, 0, 0), scale)
        model["meta"]["model_format"] = "free"
        model["name"] = model_id
        model.pop("display", None)
        add_hitbox(model)
        (target / f"{model_id}.bbmodel").write_text(json.dumps(model, separators=(",", ":")), encoding="utf-8")
        points = [p for e in model["elements"] for p in (e["from"], e["to"])]
        low = [min(p[i] for p in points) for i in range(3)]
        high = [max(p[i] for p in points) for i in range(3)]
        print(model_id, "ukuran blok", [round((high[i] - low[i]) / 16, 2) for i in range(3)], "dasar y", low[1])

if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]))
