"""
Leva só animações de animacoes.py ao made_in_sauron.bbmodel, sem abrir o Blockbench: cada uma nomeada entra (ou é trocada) no mesmo
formato em que o Blockbench a gravaria, e o resto do arquivo fica como está.

Rode com:  python Recursos/made_in_sauron/animar.py dazed [outra ...]     e depois exportar_modelo.py
"""
import json, os, sys, uuid
from animacoes import montar

AQUI = os.path.dirname(os.path.abspath(__file__)); ARQ = os.path.join(AQUI, "made_in_sauron.bbmodel")
def uid(*p): return str(uuid.uuid5(uuid.NAMESPACE_URL, "ucdm/made_in_sauron/" + "/".join(map(str, p))))

texto = open(ARQ, encoding="utf-8").read(); d = json.loads(texto); novas = montar(); molde = d["animations"][0]
osso = {a["name"]: k for an in d["animations"] for k, a in an["animators"].items()}
for nome in sys.argv[1:]:
    a = novas[nome]; velha = next((i for i, x in enumerate(d["animations"]) if x["name"] == nome), None)
    an = {k: v for k, v in molde.items() if k != "animators"} | dict(uuid=uid(nome), name=nome, loop=a["modo"], length=a["duracao"], selected=False)
    an["animators"] = {osso[o]: dict(name=o, type="bone", rotation_global=False, quaternion_interpolation=False, keyframes=[
        dict(channel=c, data_points=[dict(x=str(k[1]), y=str(k[2]), z=str(k[3]))], uuid=uid(nome, o, c, k[0]), time=k[0], color=-1, interpolation="linear") for c, ks in cs.items() for k in ks]) for o, cs in a["ossos"].items()}
    if velha is None: d["animations"].append(an)
    else: d["animations"][velha] = an
    print(nome, a["duracao"], "s,", len(an["animators"]), "ossos")
with open(ARQ, "w", encoding="utf-8", newline="\n") as f: f.write(json.dumps(d, separators=(",", ":")) if "\n" not in texto.strip() else json.dumps(d, indent="\t" if "\n\t" in texto else 2))
