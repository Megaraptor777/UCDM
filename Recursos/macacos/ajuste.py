"""
Mede os dois macacos nas imagens de referência. As vistas têm perspectiva (e uma leve inclinação da câmera), então as medidas não saem direto dos
pixels: aqui estão os cantos lidos na imagem, e um ajuste por mínimos quadrados acha as caixas e as câmeras que passam por eles.

python ajuste.py  ->  killer_kazuo_medidas.json e berinkong_medidas.json

Eixos: X para a direita dele, Y para cima, Z para a frente. Vistas: F de frente, S do lado direito dele, B de costas.
Um canto é (caixa, x, y, z, vista, px, py): x, y, z valem -1, 1 ou 0 (meio); px ou py podem ser None.
"""
import json, os, sys
import numpy as np
from scipy.optimize import least_squares
AQUI = os.path.dirname(os.path.abspath(__file__)); N = None

KAZUO = dict(
    cam=dict(F=(261, 590), S=(760, 590), B=(1240, 590)), meio=("cabeca", "sobr", "focinho", "torax", "quadril", "barriga", "barriga2", "pescoco"),
    # nome: X, Y, Z do centro, largura, altura, fundura, inclinação (graus, topo para a frente), inclinação livre?
    caixas=dict(cabeca=(0, 140, 160, 160, 177, 150, 0, 0), sobr=(0, 180, 242, 138, 32, 12, 0, 0), focinho=(0, 100, 246, 93, 92, 17, 0, 0), orelha=(95, 145, 145, 38, 100, 26, 0, 0),
                torax=(0, 75, 0, 222, 229, 183, 20, 1), quadril=(0, 35, -170, 180, 145, 160, 0, 0), barriga=(0, -45, -170, 170, 46, 160, 0, 0), barriga2=(0, -30, -60, 170, 45, 80, 20, 1),
                ombro=(130, 95, 60, 95, 122, 76, 0, 0), braco=(138, -28, 60, 90, 125, 96, 0, 0), ante=(146, -140, 60, 110, 97, 128, 0, 0), mao=(146, -215, 75, 110, 66, 98, 0, 0),
                coxa=(100, -15, -190, 85, 165, 103, 0, 0), canela=(98, -160, -190, 76, 122, 90, 0, 0), pe=(93, -230, -175, 75, 30, 118, 0, 0), polegar=(92, -210, 40, 20, 40, 17, 0, 0)),
    pontos=[("cabeca", 1, 1, 1, "F", 173, 345), ("cabeca", -1, -1, 1, "F", 350, 540), ("cabeca", 1, 1, 1, "S", 996, 362), ("cabeca", 1, 1, -1, "S", 845, 362), ("cabeca", 1, -1, 1, "S", N, 540), ("cabeca", -1, 1, -1, "S", 838, 379),
            ("cabeca", -1, 1, -1, "B", 1162, 356), ("cabeca", 1, 1, -1, "B", 1318, 356),
            ("sobr", 1, 0, 1, "F", 185, N), ("sobr", -1, -1, 1, "F", 338, 400), ("sobr", 1, 1, 1, "S", 1008, 383), ("sobr", 1, -1, 1, "S", N, 415), ("sobr", 1, 0, -1, "S", 994, N),
            ("focinho", 1, 0, 1, "F", 210, N), ("focinho", -1, -1, 1, "F", 312, 534), ("focinho", 1, 1, 1, "S", 1013, 443), ("focinho", 1, -1, 1, "S", 1013, 536), ("focinho", 1, 0, -1, "S", 994, N),
            ("orelha", 1, 1, 1, "F", 131, 394), ("orelha", 1, -1, 1, "F", N, 497), ("orelha", 1, 1, -1, "S", 890, 399), ("orelha", 1, -1, 1, "S", 917, 499), ("orelha", 1, 1, -1, "B", 1358, 400), ("orelha", -1, 0, 0, "F", 176, N),
            ("torax", 1, 1, -1, "S", 640, 440), ("torax", 1, 1, 1, "S", 811, 376), ("torax", 1, -1, -1, "S", 717, 655), ("torax", 1, -1, 1, "S", 873, 589), ("torax", 1, 1, -1, "B", 1358, 450), ("torax", -1, 1, -1, "B", 1122, 450),
            ("torax", 1, 1, 1, "B", 1350, 379), ("torax", -1, 1, 1, "F", 371, 378), ("torax", 0, -1, 1, "F", N, 643),
            ("quadril", 1, 1, -1, "S", 507, 480), ("quadril", 1, -1, -1, "S", 507, 628), ("quadril", 1, 1, -1, "B", 1336, 477), ("quadril", -1, -1, -1, "B", 1144, 636), ("quadril", 0, 0, 1, "S", 700, N),
            ("barriga", 1, -1, 1, "S", 668, 658), ("barriga", 1, 1, 0, "S", N, 600), ("barriga", 0, 0, -1, "S", 540, N), ("barriga", 0, -1, -1, "B", N, 674), ("barriga", 1, 0, 0, "S", N, N),
            ("barriga2", 1, -1, -1, "S", 668, 658), ("barriga2", 1, -1, 1, "S", 740, 633), ("barriga2", 1, 1, 0, "S", N, 590),
            ("ombro", 1, 1, 1, "F", 76, 434), ("ombro", 1, -1, 1, "F", 76, 557), ("ombro", 1, 1, 1, "S", 859, 434), ("ombro", 1, -1, -1, "S", 783, 556), ("ombro", 1, 1, -1, "B", 1421, 436), ("ombro", 1, -1, -1, "B", 1421, 554), ("ombro", -1, 0, 1, "F", 168, N),
            ("braco", 1, 1, 1, "F", 62, 557), ("braco", -1, -1, 1, "F", 158, 681), ("braco", 1, 1, 1, "S", 868, 556), ("braco", 1, -1, -1, "S", 772, 681), ("braco", 1, 1, -1, "B", 1434, 554), ("braco", 1, -1, -1, "B", 1434, 672),
            ("ante", 1, 1, 1, "F", 42, 683), ("ante", -1, 0, 1, "F", 159, N), ("ante", 1, 1, 1, "S", 886, 683), ("ante", 1, -1, -1, "S", 759, 780), ("ante", 1, 1, -1, "B", 1450, 672), ("ante", 1, -1, -1, "B", 1450, 765),
            ("mao", 1, -1, 1, "F", 42, 847), ("mao", -1, -1, 1, "F", 159, 847), ("mao", 1, -1, 1, "S", 886, 846), ("mao", 1, -1, -1, "S", 789, 846), ("mao", 1, -1, -1, "B", 1444, 826), ("mao", 0, 1, 0, "S", N, 765),
            ("coxa", 1, 1, -1, "S", 517, 523), ("coxa", 1, -1, 1, "S", 618, 688), ("coxa", 1, 1, -1, "B", 1383, 522), ("coxa", -1, -1, -1, "B", 1289, 690), ("coxa", -1, -1, 1, "F", 219, 664),
            ("canela", 1, 0, -1, "S", 525, N), ("canela", 1, -1, 1, "S", 613, 810), ("canela", 1, 1, 0, "S", N, 680), ("canela", -1, 0, -1, "B", 1292, N), ("canela", 1, 0, -1, "B", 1376, N), ("canela", 1, -1, -1, "B", N, 815), ("canela", -1, 0, 1, "F", 216, N),
            ("pe", 1, -1, -1, "S", 530, 840), ("pe", 1, 1, 1, "S", 649, 809), ("pe", 1, -1, -1, "B", 1374, 845), ("pe", -1, 1, -1, "B", 1294, 815), ("pe", -1, -1, 1, "F", 213, 812), ("pe", -1, 1, 1, "F", N, 783),
            ("polegar", -1, 1, 1, "F", 182, 773), ("polegar", -1, -1, 1, "F", 180, 826), ("polegar", 1, 0, 1, "F", 161, N), ("polegar", 0, 1, -1, "S", 786, 780), ("polegar", 0, 0, 1, "S", 803, N)],
    chao=("mao", "pe"), iguais=[("ante", "mao")])

BERI = dict(
    cam=dict(F=(266, 590), S=(757, 590), B=(1241, 590)), meio=("cranio", "crista", "sobr", "rosto", "focinho", "torax", "abdome", "garupa", "nuca"),
    caixas=dict(cranio=(0, 260, 130, 136, 95, 130, 0, 0), crista=(0, 325, 80, 116, 82, 104, -36, 1), sobr=(0, 295, 200, 126, 34, 14, 0, 0), rosto=(0, 200, 130, 146, 88, 150, 0, 0), focinho=(0, 200, 215, 92, 82, 14, 0, 0), orelha=(86, 262, 130, 18, 66, 27, 0, 0),
                torax=(0, 150, 20, 245, 184, 207, 36, 1), abdome=(0, 0, -60, 205, 190, 179, 42, 1), garupa=(0, 20, -160, 208, 98, 60, 41, 1),
                ombro=(165, 140, 60, 100, 150, 100, -6, 1), braco=(160, 0, 75, 95, 130, 92, -6, 1), ante=(160, -145, 110, 108, 190, 117, -19, 1), mao=(158, -300, 150, 96, 120, 86, -2, 1),
                coxa=(105, -110, -150, 92, 150, 110, -24, 1), canela=(100, -240, -130, 84, 145, 88, 15, 1), pe=(100, -340, -120, 84, 34, 130, 0, 0), halux=(55, -335, -95, 18, 32, 28, 0, 0), polegar=(100, -300, 105, 18, 72, 25, 0, 0)),
    pontos=[("cranio", 1, 1, 1, "F", 191, 248), ("cranio", -1, 1, 1, "F", 341, 248), ("cranio", 1, 1, 1, "S", 949, 260), ("cranio", 1, 1, -1, "B", 1311, 261), ("cranio", -1, 1, -1, "B", 1170, 261), ("cranio", 0, -1, 0, "S", N, 350), ("cranio", 0, 0, -1, "S", 838, N),
            ("crista", 1, 1, 1, "S", 876, 192), ("crista", 1, 1, -1, "S", 795, 253), ("crista", 1, -1, 1, "S", 925, 265), ("crista", 1, 1, 1, "F", 204, 191), ("crista", -1, 1, 1, "F", 329, 191), ("crista", 1, 1, -1, "B", 1303, 260), ("crista", -1, 1, 1, "B", 1181, 199),
            ("sobr", 1, 1, 1, "F", 198, 262), ("sobr", -1, -1, 1, "F", 336, 299), ("sobr", 1, 1, 1, "S", 965, 278), ("sobr", 1, -1, 1, "S", 965, 312), ("sobr", 0, 0, -1, "S", 946, N),
            ("rosto", 1, -1, 1, "F", 186, 427), ("rosto", -1, -1, 1, "F", 350, 427), ("rosto", 1, 1, 1, "S", 970, 344), ("rosto", 1, -1, 1, "S", 970, 432), ("rosto", 0, 0, -1, "S", 838, N),
            ("focinho", 1, 1, 1, "F", 215, 337), ("focinho", -1, -1, 1, "F", 319, 424), ("focinho", 1, 1, 1, "S", 986, 346), ("focinho", 0, 0, -1, "S", 968, N),
            ("orelha", 1, 1, 1, "F", 171, 292), ("orelha", 1, -1, 1, "F", 171, 361), ("orelha", 1, 1, 1, "S", 900, 293), ("orelha", 1, -1, -1, "S", 873, 362), ("orelha", 1, 1, -1, "B", 1330, 299), ("orelha", -1, 0, 0, "F", 194, N),
            ("torax", 1, 1, -1, "S", 754, 311), ("torax", 1, -1, -1, "S", 645, 459), ("torax", 1, 1, 1, "S", 917, 433), ("torax", 1, 1, 1, "F", 133, 430), ("torax", -1, 1, 1, "F", 399, 430), ("torax", 1, 1, -1, "F", 147, 328), ("torax", 1, 1, -1, "B", 1365, 321), ("torax", -1, -1, -1, "B", 1106, 467), ("torax", 1, -1, -1, "B", 1375, 467), ("torax", 0, -1, 1, "F", N, 587),
            ("abdome", 1, 1, -1, "S", 662, 468), ("abdome", 1, -1, 1, "S", 701, 693), ("abdome", 1, 1, 1, "S", 790, 595), ("abdome", 1, -1, 1, "F", 183, 683), ("abdome", -1, -1, 1, "F", 349, 683), ("abdome", 1, 1, -1, "B", 1341, 479), ("abdome", -1, 1, -1, "B", 1141, 479), ("abdome", 1, 0, 0, "F", 176, N),
            ("garupa", 1, 1, -1, "S", 592, 527), ("garupa", 1, -1, -1, "S", 527, 601), ("garupa", 1, -1, 1, "S", 572, 641), ("garupa", 1, 1, -1, "B", 1347, 543), ("garupa", 1, -1, -1, "B", 1350, 637), ("garupa", -1, -1, -1, "B", 1132, 637),
            ("ombro", 1, 1, 1, "S", 861, 367), ("ombro", 1, -1, 1, "S", 882, 527), ("ombro", 1, 1, 1, "F", 39, 381), ("ombro", 1, -1, 1, "F", 40, 533), ("ombro", 1, 1, -1, "B", 1469, 391), ("ombro", 1, -1, -1, "B", 1466, 538), ("ombro", -1, 1, 1, "F", 140, N), ("ombro", 1, 0, -1, "S", 757, N),
            ("braco", 1, 1, 1, "S", 873, 528), ("braco", 1, -1, 1, "S", 885, 622), ("braco", 1, -1, -1, "S", 787, 660), ("braco", 1, 1, -1, "S", 773, 545), ("braco", 1, 0, 1, "F", 53, N), ("braco", 1, -1, -1, "B", 1454, 640), ("braco", -1, 0, 1, "F", 152, N),
            ("ante", 1, 1, 1, "S", 895, 636), ("ante", 1, 1, -1, "S", 781, 677), ("ante", 1, -1, -1, "S", 843, 856), ("ante", 1, -1, 1, "S", 956, 818), ("ante", 1, 1, 1, "F", 44, 640), ("ante", 1, -1, 1, "F", 40, 827), ("ante", -1, 1, 1, "F", 158, N), ("ante", 1, 1, -1, "B", 1463, 643), ("ante", 1, -1, -1, "B", 1456, 799),
            ("mao", 1, -1, 1, "S", 953, 943), ("mao", 1, -1, -1, "S", 865, 947), ("mao", 1, 1, 1, "S", 945, 822), ("mao", 1, -1, 1, "F", 53, 950), ("mao", -1, -1, 1, "F", 154, 950), ("mao", 1, -1, -1, "B", 1444, 891),
            ("coxa", 1, 1, -1, "S", 525, 652), ("coxa", 1, -1, -1, "S", 586, 790), ("coxa", 1, 1, 1, "S", 624, 604), ("coxa", 1, -1, 1, "S", 688, 762), ("coxa", 1, 1, -1, "B", 1394, 665), ("coxa", 1, 1, 1, "B", 1384, 612), ("coxa", -1, 1, -1, "B", 1290, 665), ("coxa", -1, -1, -1, "B", 1293, 808), ("coxa", -1, -1, 1, "F", 224, 754),
            ("canela", 1, -1, -1, "S", 564, 870), ("canela", 1, -1, 1, "S", 649, 895), ("canela", 1, 1, 1, "S", 690, 750), ("canela", 1, -1, -1, "B", 1392, 897), ("canela", -1, 0, -1, "B", 1299, N), ("canela", 1, 0, -1, "B", 1388, N), ("canela", -1, 0, 1, "F", 221, N),
            ("pe", 1, -1, -1, "S", 577, 926), ("pe", 1, 1, -1, "S", 577, 893), ("pe", 1, -1, 1, "S", 709, 929), ("pe", 1, -1, -1, "B", 1391, 952), ("pe", -1, 1, -1, "B", 1300, 917), ("pe", -1, -1, 1, "F", 211, 887), ("pe", -1, 1, 1, "F", 211, 851),
            ("halux", -1, 1, 1, "F", 236, 843), ("halux", -1, -1, 1, "F", 236, 879), ("halux", 1, 0, 1, "F", 218, N), ("halux", -1, 1, -1, "B", 1277, 896), ("halux", -1, -1, -1, "B", 1277, 935), ("halux", 1, 0, -1, "B", 1295, N)],
    chao=("mao", "pe"), iguais=[])


def giro(a): a = np.radians(a); return np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])      # +a leva o topo para +Z (a frente)
def projeta(P, cam, v):
    """P em X, Y, Z. cam: D, inclinação, e (cx, cy) da vista."""
    D, inc, (cx, cy) = cam["D"], np.radians(cam["inc"]), cam[v]; X, Y, Z = P
    r, w = dict(F=(-X, Z), S=(Z, X), B=(X, -Z))[v]; u = Y * np.cos(inc) - w * np.sin(inc); w = Y * np.sin(inc) + w * np.cos(inc); s = D / (D - w); return cx + r * s, cy - u * s
def canto(q, x, y, z): return np.array(q[:3]) + giro(q[6]) @ (np.array([x, y, z]) * np.array(q[3:6]) / 2)


def ajusta(M):
    nomes = list(M["caixas"]); x0 = [2600 / 1000, 2.0]; V = list("FSB")
    for v in V: x0 += list(M["cam"][v])
    for n in nomes: x0 += list(M["caixas"][n][:7])
    x0 = np.array(x0, float); b0 = np.array([M["caixas"][n][:7] for n in nomes], float); livre = np.array([M["caixas"][n][7] for n in nomes])
    def abre(x):
        cam = dict(D=x[0] * 1000, inc=x[1]); [cam.__setitem__(v, (x[2 + 2 * i], x[3 + 2 * i])) for i, v in enumerate(V)]; q = x[8:].reshape(-1, 7).copy()
        for i, n in enumerate(nomes):
            if n in M["meio"]: q[i, 0] = 0
            if not livre[i]: q[i, 6] = b0[i, 6]
        return cam, dict(zip(nomes, q))
    def erros(x, det=False):
        cam, C = abre(x); r = []
        for (n, a, b, c, v, px, py) in M["pontos"]:
            p = projeta(canto(C[n], a, b, c), cam, v); e = [0 if px is None else p[0] - px, 0 if py is None else p[1] - py]; r += e
            if det and max(map(abs, e)) > 5: print("   ", n, (a, b, c), v, np.round(e, 1))
        if det: return
        q = x[8:].reshape(-1, 7); r += list(.02 * (q - b0).ravel()); r += [.3 * (cam["F"][1] - cam[v][1]) for v in "SB"]; pes = [canto(C[n], 0, -1, 0)[1] for n in M["chao"]]; r.append(2 * (pes[0] - pes[1]))
        for a, b in M["iguais"]: r += [2 * (C[a][0] - C[b][0]), 2 * (C[a][3] - C[b][3])]
        return np.array(r)
    s = least_squares(erros, x0, loss="soft_l1", f_scale=4, x_scale=np.maximum(np.abs(x0) * .05, 1) * np.array([.1, .1] + [1] * (len(x0) - 2)), max_nfev=400); cam, C = abre(s.x); print("câmera", {k: np.round(v, 2).tolist() for k, v in cam.items()}); erros(s.x, True)
    for n, q in C.items(): print(f"  {n:9}", np.round(q, 1).tolist())
    # quanto a imagem se afasta do ajuste em cada peça e vista: a pintura lê os pixels já com esse desvio
    des = {}
    for (n, a, b, c, v, px, py) in M["pontos"]: p = projeta(canto(C[n], a, b, c), cam, v); d = des.setdefault(n, {}).setdefault(v, ([], [])); d[0].extend([] if px is None else [px - p[0]]); d[1].extend([] if py is None else [py - p[1]])
    des = {n: {v: [round(float(np.median(k)), 2) if k else 0.0 for k in d] for v, d in x.items()} for n, x in des.items()}
    return dict(desvio=des, cam={k: np.round(v, 3).tolist() for k, v in cam.items()}, caixas={n: np.round(q, 3).tolist() for n, q in C.items()})


if __name__ == "__main__":
    for nome, M in (("killer_kazuo", KAZUO), ("berinkong", BERI)):
        print("==", nome)
        with open(os.path.join(AQUI, nome + "_medidas.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(ajusta(M), f, indent=1)
