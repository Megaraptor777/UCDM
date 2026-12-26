"""
Afasta as faces que `conflitos.py` acha no mesmo plano num .bbmodel já montado: a da peça menor anda FOLGA unidades para fora (ou para dentro, se já
estava por baixo). A textura não muda. Rodar depois do construir_modelo.py e antes do exportar_modelo.py do modelo:
python Recursos/chupacabra/descolar.py <arquivo.bbmodel> ...
"""
import json, os, sys
import numpy as np
import conflitos as C
FOLGA = .09


def pares(cs):
    """Os mesmos conflitos, com o índice das caixas e das faces."""
    nomes = [f"{i}|" for i in range(len(cs))]
    return C.conflitos([(n, c[1], *c[2:]) for n, c in zip(nomes, cs)])
def descolar(arquivo):
    d = json.load(open(arquivo, encoding="utf-8")); el = {e["uuid"]: e for e in d["elements"]}; ordem = []; mexidas = {}
    def anda(no):
        if isinstance(no, str):
            e = el.get(no)
            if e and e.get("type", "cube") == "cube" and e.get("visibility", True): ordem.append(e)
        else: [anda(f) for f in no.get("children", [])]
    for no in d["outliner"]: anda(no)
    for volta in range(12):
        json.dump(d, open(arquivo + ".tmp", "w", encoding="utf-8")); cs = C.cubos(arquivo + ".tmp"); assert len(cs) == len(ordem)
        achados = pares(cs)
        if not achados: break
        feitos = set()
        for _, a, b, eixo, _ in achados:
            i, j = (int(x.split("|")[0]) for x in (a, b)); vi, vj = (np.prod(cs[x][4]) for x in (i, j))
            if vj < vi * .999 or abs(vj - vi) <= vi * .001 and ordem[j]["name"] < ordem[i]["name"]: i, j = j, i
            if volta > 5: i, j = j, i          # a menor está presa entre duas: anda a outra
            menor, maior = cs[i], cs[j]; melhor = None
            for ki in range(3):          # as duas faces coladas: mesma direção, quase o mesmo plano
                for si in (-1, 1):
                    n = si * menor[3][:, ki]; o = menor[2] + n * menor[4][ki] / 2
                    for kj in range(3):
                        for sj in (-1, 1):
                            m = sj * maior[3][:, kj]
                            if n @ m < .9995: continue
                            q = maior[2] + m * maior[4][kj] / 2; dist = float((o - q) @ m)
                            if abs(dist) < .4 and (melhor is None or abs(dist) < abs(melhor[2])): melhor = (ki, si, dist)
            if melhor is None: continue
            ki, si, dist = melhor; alvo = FOLGA if dist > -.02 else -FOLGA; passo = si * (alvo - dist) if abs(dist) < FOLGA else np.sign(dist) * si * .04          # quase paralelas: afasta até não se cruzarem
            if (i, ki, si) in feitos: continue
            feitos.add((i, ki, si)); p = ordem[i]["to" if si > 0 else "from"]; p[ki] = round(p[ki] + passo, 4); mexidas[ordem[i]["name"]] = max(mexidas.get(ordem[i]["name"], 0), abs(round(passo, 3)))
    os.remove(arquivo + ".tmp")
    if mexidas: open(arquivo, "w", encoding="utf-8").write(json.dumps(d, ensure_ascii=False, separators=(",", ":")))
    print(arquivo.replace("\\", "/").split("/")[-1], "voltas", volta, "restam", len(achados), "mexidas", mexidas)
if __name__ == "__main__":
    for a in sys.argv[1:]: descolar(a)
