"""
Regrava só as animações do scathrax.bbmodel a partir de animacoes.py, sem o Blockbench aberto: ossos, caixas e textura ficam como
estão. Os identificadores saem do nome de cada quadro, então rodar de novo sem mudar nada dá o mesmo arquivo.

Rode com:  python Recursos/scathrax/gravar_animacoes.py      (e depois exportar_modelo.py)
"""
import json, os, uuid
from animacoes import montar

ARQ = os.path.join(os.path.dirname(os.path.abspath(__file__)), "scathrax.bbmodel")
def ident(*nome): return str(uuid.uuid5(uuid.NAMESPACE_URL, "scathrax/" + "/".join(map(str, nome))))
def numero(x): return str(int(x)) if float(x).is_integer() else str(x)


def animacao(nome, a, grupos):
    ossos = {}
    for osso, canais in a["ossos"].items():
        quadros = [dict(channel=c, data_points=[dict(x=numero(k[1]), y=numero(k[2]), z=numero(k[3]))], uuid=ident(nome, osso, c, k[0]), time=k[0], color=-1, interpolation="linear")
                   for c, ks in canais.items() for k in ks]
        ossos[grupos[osso]] = dict(name=osso, type="bone", rotation_global=False, quaternion_interpolation=False, keyframes=quadros)
    return dict(uuid=ident(nome), name=nome, loop=a["modo"], override=False, length=a["duracao"], snapping=20, selected=False, group_name="", scope=0, anim_time_update="", blend_weight="",
                start_delay="", loop_delay="", animators=ossos)


if __name__ == "__main__":
    with open(ARQ, encoding="utf-8") as f: projeto = json.load(f)
    grupos = {g["name"]: g["uuid"] for g in projeto["groups"]}
    projeto["animations"] = [animacao(n, a, grupos) for n, a in montar().items()]
    with open(ARQ, "w", encoding="utf-8", newline="\n") as f: json.dump(projeto, f, ensure_ascii=False, separators=(",", ":"))
    print(len(projeto["animations"]), "animações gravadas")
