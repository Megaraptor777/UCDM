"""Update 0.32.0: os JSONs da madeira de bananeira, das pepitas e do couro de Lurker.

- Madeira de bananeira: estados de bloco, modelos, loot tables e receitas copiados do conjunto do carvalho do
  Minecraft (lidos do jar de recursos que o NeoForge baixa em build/moddev/artifacts), com os nomes trocados; as tags
  vanilla de madeira (tábuas, escadas, lajes, cercas, portas, placas...) recebem os blocos novos.
- Pepitas: modelo, 1 lingote -> 9 pepitas, 9 pepitas -> 1 lingote e as ferramentas/armaduras de cada metal fundidas
  (fornalha e alto-forno) em uma pepita, como as de ferro e ouro.
- Couro de Lurker: modelo, couro do Minecraft (2) e o drop do Grim Lurker (50%, +10% por nível de Saque).
Rode com:  python Recursos/update_032/gerar_dados.py   (sempre o mesmo resultado)
"""
import glob, json, os, zipfile
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, "..", ".."))
RES = os.path.join(ROOT, "src", "main", "resources")
JAR = zipfile.ZipFile(sorted(glob.glob(os.path.join(ROOT, "build", "moddev", "artifacts", "*client-extra-aka-minecraft-resources.jar")))[-1])

def write(path, data):
    path = os.path.join(RES, path); os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f: f.write(json.dumps(data, indent=2, ensure_ascii=False) + "\n")
def vanilla(path): return json.loads(JAR.read(path))
def tag(path, values):
    """Adds values to a tag file of the mod's resources, keeping what is there."""
    full = os.path.join(RES, path); old = json.load(open(full, encoding="utf-8")) if os.path.exists(full) else {"replace": False, "values": []}
    for v in values:
        if v not in old["values"]: old["values"].append(v)
    write(path, old)

# --- Madeira de bananeira ---
NAMES = {"oak_planks": "banana_planks", "oak_stairs": "banana_stairs", "oak_slab": "banana_slab", "oak_fence": "banana_fence",
         "oak_fence_gate": "banana_fence_gate", "oak_door": "banana_door", "oak_trapdoor": "banana_trapdoor", "oak_button": "banana_button",
         "oak_pressure_plate": "banana_pressure_plate", "oak_sign": "banana_sign", "oak_wall_sign": "banana_wall_sign",
         "oak_hanging_sign": "banana_hanging_sign", "oak_wall_hanging_sign": "banana_wall_hanging_sign",
         "stripped_oak_log": "stripped_banana_stem", "oak_wood": "banana_wood", "stripped_oak_wood": "stripped_banana_wood"}
# Longest first, so stripped_oak_log is renamed before oak_log and oak_wood.
SWAPS = [("minecraft:block/stripped_oak_log", "ucdm:block/stripped_banana_stem"), ("minecraft:block/stripped_oak_wood", "ucdm:block/stripped_banana_wood"),
         ("minecraft:block/oak_log", "ucdm:block/banana_stem"), ("minecraft:block/oak_", "ucdm:block/banana_"),
         ("minecraft:item/oak_", "ucdm:item/banana_"),
         ("minecraft:stripped_oak_log", "ucdm:stripped_banana_stem"), ("minecraft:stripped_oak_wood", "ucdm:stripped_banana_wood"),
         ("minecraft:oak_logs", "ucdm:banana_logs"), ("minecraft:oak_log", "ucdm:banana_stem"), ("minecraft:oak_", "ucdm:banana_")]
def swap(data):
    text = json.dumps(data)
    for a, b in SWAPS: text = text.replace('"%s' % a, '"%s' % b)
    return json.loads(text)
CUTOUT = ("door", "trapdoor")

def banana_wood():
    models = set()
    for old, new in NAMES.items():
        state = vanilla("assets/minecraft/blockstates/%s.json" % old)
        for text in json.dumps(state).split('"model": "minecraft:block/')[1:]: models.add(text.split('"')[0])
        write("assets/ucdm/blockstates/%s.json" % new, swap(state))
        if old in ("oak_wall_sign", "oak_wall_hanging_sign"): continue
        item = vanilla("assets/minecraft/models/item/%s.json" % old)
        parent = item.get("parent", "")
        if parent.startswith("minecraft:block/oak_") or parent.startswith("minecraft:block/stripped_oak"): models.add(parent.split("/")[1])
        write("assets/ucdm/models/item/%s.json" % new, swap(item))
        write("data/ucdm/loot_table/blocks/%s.json" % new, swap(vanilla("data/minecraft/loot_table/blocks/%s.json" % old)))
    for model in sorted(models):
        data = swap(vanilla("assets/minecraft/models/block/%s.json" % model))
        if any(k in model for k in CUTOUT): data["render_type"] = "minecraft:cutout"
        new = model.replace("stripped_oak_log", "stripped_banana_stem").replace("stripped_oak_wood", "stripped_banana_wood").replace("oak_", "banana_")
        write("assets/ucdm/models/block/%s.json" % new, data)
    for recipe in ("oak_planks", "oak_wood", "stripped_oak_wood", "oak_stairs", "oak_slab", "oak_fence", "oak_fence_gate", "oak_door",
                   "oak_trapdoor", "oak_button", "oak_pressure_plate", "oak_sign", "oak_hanging_sign"):
        write("data/ucdm/recipe/%s.json" % NAMES[recipe], swap(vanilla("data/minecraft/recipe/%s.json" % recipe)))
    logs = ["ucdm:banana_stem", "ucdm:stripped_banana_stem", "ucdm:banana_wood", "ucdm:stripped_banana_wood"]
    for kind in ("block", "item"):
        write("data/ucdm/tags/%s/banana_logs.json" % kind, {"values": logs})
        tag("data/minecraft/tags/%s/logs.json" % kind, ["#ucdm:banana_logs"])
        tag("data/minecraft/tags/%s/logs_that_burn.json" % kind, ["#ucdm:banana_logs"])
        for name, block in (("planks", "banana_planks"), ("wooden_stairs", "banana_stairs"), ("wooden_slabs", "banana_slab"),
                            ("wooden_fences", "banana_fence"), ("fence_gates", "banana_fence_gate"), ("wooden_doors", "banana_door"),
                            ("wooden_trapdoors", "banana_trapdoor"), ("wooden_buttons", "banana_button"),
                            ("wooden_pressure_plates", "banana_pressure_plate")):
            tag("data/minecraft/tags/%s/%s.json" % (kind, name), ["ucdm:" + block])
    tag("data/minecraft/tags/block/standing_signs.json", ["ucdm:banana_sign"])
    tag("data/minecraft/tags/block/wall_signs.json", ["ucdm:banana_wall_sign"])
    tag("data/minecraft/tags/block/ceiling_hanging_signs.json", ["ucdm:banana_hanging_sign"])
    tag("data/minecraft/tags/block/wall_hanging_signs.json", ["ucdm:banana_wall_hanging_sign"])
    tag("data/minecraft/tags/item/signs.json", ["ucdm:banana_sign"])
    tag("data/minecraft/tags/item/hanging_signs.json", ["ucdm:banana_hanging_sign"])

# --- Pepitas ---
METALS = ["adamantite", "platinum", "cobalt", "titanium", "tungsten", "californium", "ultracarbon"]
GEAR = ["sword", "shovel", "pickaxe", "axe", "hoe", "helmet", "chestplate", "leggings", "boots"]
def generated(name): return {"parent": "minecraft:item/generated", "textures": {"layer0": "ucdm:item/" + name}}
def nuggets():
    for metal in METALS:
        nugget, ingot = "ucdm:%s_nugget" % metal, "ucdm:%s_ingot" % metal
        write("assets/ucdm/models/item/%s_nugget.json" % metal, generated(metal + "_nugget"))
        write("data/ucdm/recipe/%s_nugget.json" % metal, {"type": "minecraft:crafting_shapeless", "category": "misc",
              "ingredients": [{"item": ingot}], "result": {"id": nugget, "count": 9}})
        write("data/ucdm/recipe/%s_ingot_from_nuggets.json" % metal, {"type": "minecraft:crafting_shaped", "category": "misc",
              "group": metal + "_ingot", "pattern": ["###", "###", "###"], "key": {"#": {"item": nugget}}, "result": {"id": ingot, "count": 1}})
        for kind, time in (("smelting", 200), ("blasting", 100)):
            write("data/ucdm/recipe/%s_nugget_from_%s.json" % (metal, kind), {"type": "minecraft:" + kind, "category": "misc",
                  "ingredient": [{"item": "ucdm:%s_%s" % (metal, piece)} for piece in GEAR], "result": {"id": nugget}, "experience": 0.1, "cookingtime": time})

# --- Couro de Lurker ---
def lurker_hide():
    write("assets/ucdm/models/item/lurker_hide.json", generated("lurker_hide"))
    write("data/ucdm/recipe/leather_from_lurker_hide.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
          "ingredients": [{"item": "ucdm:lurker_hide"}], "result": {"id": "minecraft:leather", "count": 2}})
    path = "data/ucdm/loot_table/entities/grim_lurker.json"
    table = json.load(open(os.path.join(RES, path), encoding="utf-8"))
    table["pools"] = [p for p in table["pools"] if not any(e.get("name") == "ucdm:lurker_hide" for e in p["entries"])]
    table["pools"].append({"rolls": 1, "conditions": [{"condition": "minecraft:killed_by_player"},
                           {"condition": "minecraft:random_chance_with_enchanted_bonus", "enchantment": "minecraft:looting",
                            "unenchanted_chance": 0.5, "enchanted_chance": {"type": "minecraft:linear", "base": 0.6, "per_level_above_first": 0.1}}],
                           "entries": [{"type": "minecraft:item", "name": "ucdm:lurker_hide"}]})
    write(path, table)

if __name__ == "__main__":
    banana_wood(); nuggets(); lurker_hide()
    print("ok")
