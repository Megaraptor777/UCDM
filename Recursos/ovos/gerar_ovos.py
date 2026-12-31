"""
Os ovos geradores de quem já passou pela Operação Retcon e ainda tinha o ovo antigo: cada um é o próprio bicho, na forma de um ovo, com as cores
do modelo novo. python Recursos/ovos/gerar_ovos.py
Cada desenho tem 15 linhas de 12: o ponto é a casca (quatro tons, a luz vem de cima à esquerda, a borda escura) e as letras são cores do bicho.
"""
import os
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__))
LARGURA = (4, 6, 8, 8, 10, 10, 12, 12, 12, 12, 12, 10, 10, 8, 4)
COMUM = dict(k="14121a", w="f4f1e6", W="cfc9b8", n="0c0b10")
OVOS = dict(
    # focinho comprido, a banana da vela aberta em leque no alto e as pontas pretas
    bananosaurus=("f7dc4a e9c02c c99a1c 7a5a10", dict(b="3a2c14", B="fff0a0", o="a8761a", p="c8641a", g="fbe98c"), """
....bbbb....
...bBobBb...
..BoBooBoB..
..BoBooBoB..
.oBoBooBoBo.
.oooooooooo.
............
..pk....kp..
..gg....gg..
............
.gwgwgwgwgg.
.pwpwpwpwpp.
.gggggggggg.
...oooooo...
............"""),
    # couro cor de vinho, as orelhas abertas, os olhos vermelhos, as duas presas e as asas fechadas na frente
    flighter=("7e484d 64383c 48272a 1e0e10", dict(O="8d565c", o="3a1d20", e="ff2e26", q="8a1210", s="96585e", B="a8646a", b="6b3a3f", d="3a1c1f", c="120b0d", r="a01c22"), """
.oo.....oo..
.Ooo...ooO..
.Oo......oO.
............
.ee......ee.
.qek....keq.
...ssssss...
..sskssksss.
..rwrrrrwr..
B..w....w..B
bB...cc...Bb
dbB.dccd.Bbd
.dbBdbbdBbd.
..ddbddbdd..
............"""),
    # preto-violeta, o peito largo e as presas do Berinkong
    berinkong=("7a4aa0 5d3484 432362 21102f", dict(f="b28ac8", F="8e62ac", r="ffd23c", s="2f1846"), """
............
...ssssss...
..s.s..s.s..
..ffffffff..
.fssssssssf.
.fsrkffkrsf.
.FFFFffFFFF.
..FFFnnFFF..
.FFffffffFF.
.FwnnnnnnwF.
.FwwnnnnwwF.
..FnnnnnnF..
...FFFFFF...
....FFFF....
............"""),
    # azul do mar, as listras do lombo e a boca de plesiossauro
    bogaras=("4a9cb4 2f7c98 1f5a74 0f2f40", dict(l="16455c", b="a9d4d6", B="7cb4bc", y="ffe24a", t="6fc0d0"), """
.....ll.....
...t.ll.t...
....llll....
..l..ll..l..
.ll......ll.
..yk....ky..
..yn....ny..
l..........l
ll.t.ll.t.ll
.wBwBwBwBww.
.nwnwnwnwnn.
.bwbwbwbwbb.
..bbbbbbbb..
...BBBBBB...
............"""),
    # vermelho seco, os espinhos pretos e as presas longas
    chupacabra=("9c3434 7c2426 5a1719 2c0a0c", dict(s="17090b", b="c9a284", B="a87c62", y="ff5a2a", m="401013"), """
....s..s....
...s.ss.s...
...s.ss.s...
..s..ss..s..
.s........s.
............
..yy....yy..
..mny..ynm..
...mm..mm...
.BBbbbbbbBB.
.BwmmmmmmwB.
.BwwmmmmwwB.
..wbmmmmbw..
...bbbbbb...
............"""),
    # casca de tronco, o musgo no alto, as rachaduras e o núcleo de luz verde
    gaia=("8c6238 6e4a28 4e3219 26170a", dict(m="4fa83a", M="2f7a28", g="8dff7a", G="37d957", v="e0ffd8", r="3a2410", f="f08ac8"), """
....mmMm....
...mMmmMm...
..mmmMmMmm..
..Mr.mm.MfM.
.r.rM..r..M.
.r.r.GG.r.r.
...rGggG..r.
.r..gvvg.r..
.rr.gvvg.r.r
..r.GggG....
.r...GG..rr.
.rr.r..r.r..
..r.rG.r.r..
...r.Mr.....
............"""),
    # preto, com a gema vermelha na testa e a boca de cavalo carniceiro
    kakareko=("35323c 24222a 18161d 08070a", dict(r="ff3a3a", R="c4101c", h="ff9a8a", d="0f0d13", c="4a4654"), """
....c..c....
...cc..cc...
..c.rrrr.c..
..crhrrRrc..
.d.rrrRRr.d.
.d..rRRr..d.
............
.dRR....RRd.
.ddRr..rRdd.
............
..wwwwwwww..
.dnwnwnwnnd.
.dwnwnwnwwd.
...wwwwww...
............"""),
    # o macaco vermelho-escuro de cara cinza e sobrancelha fechada
    killer_kazuo=("8a2020 6a1214 4a0a0d 220406", dict(f="8c8488", F="6a6268", r="ffdc3c", s="35070a", v="d03030"), """
............
....v..v....
...vv..vv...
..s.vvvv.s..
.ffssffssff.
.fssssssssf.
.fsrkffkrsf.
..FFffffFF..
.FFFnffnFFF.
.FwFFFFFFwF.
.FwnwnnwnwF.
.FnnnnnnnnF.
...wFnnFw...
....FFFF....
............"""),
    # pedra e musgo, com a flor na cabeça e a rocha rachada de verde
    lushfiend=("4c4f55 383b41 272a2f 111316", dict(p="ff6ad8", P="c234a2", y="ffd84a", m="5a9c34", M="3a7024", g="7dff52", d="1c1e22"), """
.....PP.....
...P.pp.P...
...Ppyypp...
..PppyypPP..
.m.P.pp.P.m.
.mm.PmmP.mm.
..gg.mm.gg..
.dkgd..dgkd.
m..d.mm.d..m
.m.........M
..wdwdwdwd..
.mdwdwdwdwM.
.Mm.dddd.mM.
...M.mm.M...
............"""),
    # vermelho de rei, os chifres e a vela de ouro
    made_in_sauron=("d23a2c b0241e 841614 3e0808", dict(y="f0b83c", Y="b27a1c", o="6c4a12", g="49e04a", m="4c0a0c"), """
....yyyy....
...yYyyYy...
..yYyYYyYy..
..YyYyyYyY..
.o.YyYYyY.o.
.oy.Y..Y.yo.
..yy....yy..
..gkm..mkg..
...mm..mm...
............
.wwwwwwwwww.
.mwmwmwmwmm.
.wmwmwmwmww.
...mmmmmm...
............"""),
    # roxo, o chifre cinza de besouro e a fresta dos olhos
    megahorn=("6e45a4 543088 3b2064 1b0d31", dict(h="d4d2dc", H="a09cac", G="6c6878", e="ff4adf", d="2a1548", v="8c62c4"), """
.....hH.....
.....hH.....
....vhHv....
...v.hH.v...
...vhhHHv...
.dd.hhHH.dd.
..dddhHddd..
.deeddddeed.
..dddGGddd..
.v..GhHG..v.
.vvGhHHHGvv.
.d.GGnnGG.d.
...dHnnHd...
...d.GG.d...
............"""),
    # verde, as listras acesas, as duas cristas e os dentes
    megaloraptor=("3c862d 2e7022 1f4a1a 0e2710", dict(L="35ff35", l="1fd02a", x="15281c", z="2c5130", p="74845f", q="59684c", y="a8ff14", m="7a2a30"), """
....xx.x....
...zx..xz...
...zx..xz...
..xx.LL.xx..
.L...LL...L.
.LL.xxxx.LL.
..xyk..kyx..
L.xlx..xlx.L
.L........L.
.pnppppppnp.
.wmwmwmwmww.
.mwmwmwmwmm.
..pppppppp..
...qqqqqq...
............"""),
    # verde de couro, os chifres negros abertos, os olhos vermelhos, a fileira de dentes e o abdômen preto embaixo
    grim_lurker=("4a8f56 356e42 24502f 0f2a17", dict(h="16151b", H="34323d", e="ff3226", d="8c120c", v="6fbf3a", q="74824a", Q="59663a", m="6e2430", a="1c1b22", A="35333f"), """
.....HH.....
...h....h...
..Hh....hH..
.Hh......hH.
.hh.k..k.hh.
..eek..kee..
..dek..ked..
............
...kq..qk...
.wqwqwqwqwq.
.wmwmwmwmww.
.mwmwmwmwmm.
..QqqvvqqQ..
..aAaaaAaa..
............"""),
    # roxo de couro, os dois chifrinhos da testa, os olhos azuis, os dentes, as narinas só na ponta e o abdômen preto embaixo
    jumpy_lurker=("7d4590 61306f 44204f 22102a", dict(H="a866ba", h="542a62", e="3fb0ff", d="154a8c", n="1c0c22", q="8d52a0", Q="6d397c", m="7a2030", w="f4ead6", a="17171b", A="2e2e35"), """
............
...HH..HH...
...hH..Hh...
....h..h....
............
.dee....eed.
.dde....edd.
....qqqq....
...qnqqnq...
...QqqqqQ...
..wmwmwmwm..
..mwmwmwmw..
...QQQQQQ...
..aAaaaAaa..
............"""),
    # a vela aberta em leque, laranja entre as nervuras escuras, os olhos magenta, as presas de marfim dos lados e a barriga rosa
    boongalong=("ee3164 d22356 a01640 5c0a26", dict(x="7d0f30", O="d2464e", o="f0805c", e="ff3cc0", q="4a0820", s="7d0f30", T="f2e8cc", t="cbb88e", p="e07f9b", P="f3a9bc"), """
....xOOx....
...OxooxO...
..xOxooxOx..
..OoxooxoO..
.xOoxooxoOx.
.OxoxooxoxO.
............
..qe....eq..
..qw....wq..
....s..s....
tT........Tt
.Tt......tT.
.pTpPppPpTp.
..pPppppPp..
....pppp...."""),
    # a bola de gelo voadora, com a cara de traquinas
    mogger=("a6ecff 6fd0f4 3ea4d8 175a8c", dict(i="e8fcff", I="c4f4ff", b="0f3f68", e="ffffff", r="2a78b4", m="124a74"), """
.....i.i....
...i.ii.....
...Iii.iI...
..i......i..
..rr....rr..
..brr..rrb..
.beeb..beeb.
..ebb..bbe..
............
i.bbbbbbbb.i
.ibwbwbwbbi.
..mbmbmbmm..
...bbbbbb.I.
...I....I...
............"""),
    # branco, a coroa de ouro e o arco-íris pelo corpo
    monochromatic=("ffffff e9e8ee c8c6d2 77748a", dict(c="ffcf3a", C="d89a1c", R="ff4a4a", O="ff9a2a", Y="ffe23a", G="3fd05a", B="3aa0ff", V="a050f0", P="ff5ad0", s="f2ead2"), """
...c.cc.c...
...cRccBc...
..cCcGGcCc..
............
..kk....kk..
..kY....Yk..
............
R...nssn...R
OR........OR
YORssssssORY
GYORssssORYG
.GYOR..ORYG.
.VBGYOOYGBV.
...VBGGBV...
............"""),
    # o esqueleto de osso claro com chifres e mãos escuros
    penasyd=("ecd79a d2b870 a88c4c 54421e", dict(b="2a2422", B="463c36", o="6e5628", r="ff7a2a", s="8a6e38"), """
...b....b...
...b....b...
...bb..bb...
..Bb.oo.bB..
............
.bbbb..bbbb.
.bbrb..brbb.
..bb.oo.bb..
.s..onno..s.
............
.wnwnwnwnww.
.nwnwnwnwnn.
.ssssssssss.
...bBBBBb...
............"""),
    # azul de ardósia, o manto vermelho bordado de ouro e a crista dupla
    saurophaganax=("5e6a80 485268 333b4e 171b26", dict(r="b42a26", R="861a1a", y="f0b832", Y="b8821e", g="4aff5a", m="3a1216"), """
...yy..yy...
...yYrrYy...
..yrrRRrry..
..rrrRRrrr..
.yrRrRRrRry.
.yryrrrryry.
..y.yrry.y..
..gk.yy.kg..
..k......k..
............
.wwwwwwwwww.
.mwmwmwmwmm.
.wmwmwmwmww.
...mmmmmm...
............"""),
    # a cenoura-cobra: o capuz de folhas aberto, os olhos e a língua
    snakarrot=("ff8a2c ee6a14 c04c0c 682404", dict(g="46b437", G="2a8228", l="8adf5a", o="a83c08", t="e02438", y="ffe85a"), """
....GggG....
...gGllGg...
..gGlggGlg..
.GgGlggGlgG.
.gGlg..glGg.
.Gg......gG.
.g.yy..yy.g.
g..yk..ky..g
G..........G
..o......o..
.ooowoowooo.
..owttttwo..
...o.tt.o...
...ootoot...
............"""),
    # amarelo de raio, as penas de energia azul
    speedon=("ffd84a f0b41e c4860e 6e4404", dict(c="58f0ff", C="1cb8e0", o="f08a14", e="c42a10", b="fff2b0", m="6a2412"), """
...c.cC.c...
...cCccCc...
..o.cCCc.o..
..oo.cC.oo..
.C..o..o..C.
.cC......Cc.
c.ew....we.c
C.ek....ke.C
.o........o.
.obbbbbbbbo.
.wwwwwwwwww.
.mwmwmwmwmm.
..wmwmwmww..
...bbbbbb...
............"""),
    # o copo de suco: a tampa, o canudo, a laranja na borda, o suco com bolhas e a calça
    sukito=("ffb03c ff9420 e87410 8a3c06", dict(r="ee2c34", l="e8f2f4", L="b4c8d0", o="ff8a1c", y="ffe48a", b="26365c", B="1a2440", s="fff0c8"), """
.....rw.....
.....wr.....
...llrwll...
..LlllllLL..
.LLLLLLLLLL.
............
..kk....kk..
.skk.y..kks.
.s........s.
..k......k..
.s.kkkkkk.s.
...yk..ky...
.bbbbbbbbbb.
...bBBBBb...
............"""),
    # barro, os olhos vermelhos afundados e a boca de lama
    terrachio=("8a7452 6c593e 4e3f2b 241c12", dict(r="ff3a24", R="a81812", d="2c2217", g="6a8a34", l="a89068", m="3c2e1e"), """
.....g......
...g.gg.g...
...lggggl...
..l..l...l..
.d..d..d..d.
.dddd..dddd.
.dRrd..drRd.
..ddd..ddd..
.l...dd...l.
l..........l
..mnmmmmnm..
.mnnnnnnnnm.
.lmwnnnnwml.
...lm..ml...
............"""),
    # azul de tubarão, a barbatana, as guelras e a barriga clara
    terrashark=("7cb0b8 5c929c 42727c 1c3a44", dict(b="d4e2de", B="aac4c4", g="28505c", y="f0e04a", f="8ec4ca", m="8a2c34"), """
.....ff.....
.....fg.....
....ffg.....
...fffgg....
............
..kk....kk..
..ky....yk..
.g........g.
g.g......g.g
.bbbbbbbbbb.
.wwwwwwwwww.
.mwmwmwmwmm.
..wmwmwmww..
...bbbbbb...
............"""),
    # laranja de braquiossauro, as listras escuras do pescoço e a carinha mansa
    ulliemurus=("e08a3c c86e26 9c4e16 4c2208", dict(l="7c3a10", c="f0c48c", C="d8a266", L="5c280a"), """
....l..l....
...l.ll.l...
...l.ll.l...
..ll....ll..
.l..l..l..l.
............
..wk....kw..
..kk....kk..
l..........l
.l.cLccLc.l.
.lcccccccCl.
..cLLLLLLC..
..CcccccCC..
...CCCCCC...
............"""),
    # vermelho, a energia de ouro, a crista cheia e os riscos do rosto
    ultravenator=("b22323 981a1b 6c1216 330609", dict(L="ff4238", y="f2a514", Y="a86a02", G="ffc83a", x="3c0a0d", p="a07759", q="7c5a45", e="ffe23a", m="4a0a10"), """
....yyyy....
...yYyyYy...
...yYyyYy...
..GyyYYyyG..
.G..G..G..G.
.GG.xxxx.GG.
..xek..kex..
L.xLx..xLx.L
.L.L....L.L.
.pnppppppnp.
.wmwmwmwmww.
.mwmwmwmwmm.
..pppppppp..
...qqqqqq...
............"""),
    # o couro claro, as placas azul-petróleo e a lâmina enferrujada atravessada
    zasworder=("d4a878 b88a5c 8e6440 422a18", dict(t="4a7a80", T="2c5258", v="7a4a88", r="c25a28", R="8a3a18", s="b8b4b0", S="8a8480", m="5a2a1c"), """
....tTTt....
...tT.vTt...
..v.tTTt.v..
..vv.tT.vv..
.t........t.
.TT......TT.
..rk....kr..
..kk....kk..
............
.s........s.
.SwwwwwwwwS.
.rRwmwmwRrR.
..rwRmmRwr..
...w.rr.w...
............"""),
    # as placas de pedra, o fóssil claro nas costas e a cara de anquilossauro
    anker=("93a04a 75823a 556028 282e10", dict(f="e8dcb4", F="bca878", d="3c4418", y="ffb42c", h="d8cca0"), """
.....fF.....
...f.fF.f...
...F.fF.F...
..ff.fF.ff..
.dFF.fF.FFd.
.d..dddd..d.
h.yk....ky.h
hhkk....kkhh
.h..d..d..h.
.....dd.....
..FffffffF..
.dFdddddddF.
..FFFFFFFF..
...dd..dd...
............"""),
    # couro verde-oliva, os espinhos de neon no alto, a sobrancelha escura, os dentes e a papada acesa
    sauronyx=("638050 4a603c 39492f 212c20", dict({"9": "7f9c60"}, L="a8fc3c", l="88f216", m="68de08", q="76da10", s="559a0e", x="212c20", e="ffdc1c", N="171f16", v="5a2a26", k="14121a"), """
....qLLq....
...sLqqLs...
..q.LqqL.q..
..s.xxxx.s..
...x9..9x...
.xxx....xxx.
.xek....kex.
.xxx....xxx.
...N.99.N...
.9999999999.
.wwwwwwwwww.
.vwvwvvwvwv.
..LlmLLmlL..
...mlLLlm...
............"""),
    # quase preto, os chifres de osso abertos em V, os olhos vermelhos, os dentes de fora, a goela acesa e as costelas
    arkarnis=("33324a 242333 191823 0a0910", dict(o="efe3bf", O="c9bb92", q="a08f69", e="ff3a26", E="8c0f12", N="0a0910", r="e02a24", R="7a1216", c="42405a", x="100f17"), """
.oo......oo.
.oo......oo.
..OO....OO..
...Oq..qO...
............
o.xx....xx.o
OqEe....eEqO
..xx....xx..
o..N....N..o
OqxxxxxxxxqO
.owowowowow.
.rRrrRRrrRr.
.wowowowowo.
..cxxccxxc..
............"""),
    # verde-mata, os chifres de galho em V, a crista de folhas, os olhos amarelos, os dentes de fora e a barriga clara com listras de casca
    arvoris=("4c7a35 365a26 2a4520 14240e", dict(o="8c6e4a", O="6a4f34", q="4a3524", l="748236", L="566226", e="fdf03a", N="14240e", r="8c3f48", g="687a48", G="5a6a3e", b="5a422c"), """
.oo......oo.
..Oo....oO..
..qO....Oq..
.lqOllllOql.
.LllLllLllL.
lLbb....bbLl
L.ee....ee.L
l..........l
L..N....N..L
.wNwrwwrwNw.
.rwrwrrwrwr.
.gggggggggg.
bGGggggggGGb
.bbGGGGGGbb.
............"""),
    # azul-gelo, a crista de gelo no alto, os chifres pretos enrolados dos dois lados, os olhos vermelhos, os dentes e o abdômen preto embaixo
    ice_lurker=("8fd0dc 6fb4c4 54909f 2b5563", dict(h="34303c", H="1d1b23", c="c4eef4", C="9fdce6", e="d81414", E="8c0808", n="1c3340", s="21404c", t="3f7887", j="24222b", J="17151c", q="5b8492"), """
....cCCc....
...h.cC.h...
..hHhcChHh..
..H.h..h.H..
.hH......Hh.
.H........H.
hH........Hh
Hhnee..eenhH
.HnEe..eEnH.
.h...ss...h.
.twtwttwtwt.
.wtwtwwtwtw.
.qjjjjjjjjq.
..jJJJJJJj..
....JJJJ...."""),
    # os dois chifrões vermelhos, os olhos amarelos, o bocão de dentes, as placas claras da barriga e o abdômen preto embaixo, com os espinhos
    giga_lurker=("3f7a4c 2f613c 21472c 0e2014", dict(R="cf3530", v="a81c22", r="5e0f14", e="f0ec50", E="beb018", n="10241a", m="5a1a22", t="f1ead0", c="98a06a", C="7c8656", a="1b1a20", A="302e38"), """
....R..R....
...RR..RR...
..RRv..vRR..
...vR..Rv...
...rv..vr...
....r..r....
..eE....Ee..
....n..n....
.mtmtmtmtmm.
.mmmmmmmmmm.
.tmtmtmtmtm.
...cccccc...
.raCCCCCCar.
.vaAAaaAAav.
..raAaaAar.."""),
    # o mesmo bicho, marrom-ferrugem e laranja, de olhos vermelhos
    rusted=("835b4a 66463a 52372e 33231d", dict({"9": "a57059"}, L="ffab14", l="fc7f0c", m="fa5a04", q="fd6313", s="c43c08", x="33231d", e="ff2a1c", N="1d1310", v="5a1f18", k="14121a"), """
....qLLq....
...sLqqLs...
..q.LqqL.q..
..s.xxxx.s..
...x9..9x...
.xxx....xxx.
.xek....kex.
.xxx....xxx.
...N.99.N...
.9999999999.
.wwwwwwwwww.
.vwvwvvwvwv.
..LlmLLmlL..
...mlLLlm...
............"""),
    # verde, as placas vermelhas em pé no alto, o olho de lado e a barriga oliva
    stegas=("6e9d40 567f32 3f5f24 1e2f12", dict(r="8c2420", R="c03a35", d="5c1613", o="7e8b4c", O="98a563", m="566a2f", e="0c0b0c", w="e4e6e2", N="263719"), """
....RrRr....
...RrddrR...
.Rr.RrRr.rR.
.rd.rddr.dr.
..Rr.rr.rR..
..rd....dr..
............
.ew......we.
............
...NNNNNN...
mmmmmmmmmmmm
.oOooOOooOo.
.OooOooOooO.
...oOooOo...
............"""),
)
def cor(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
def ovo(nome):
    tons, letras, desenho = OVOS[nome]; tons = [cor(t) for t in tons.split()]; letras = {k: cor(v) for k, v in {**COMUM, **letras}.items()}; linhas = desenho.strip("\n").split("\n"); im = Image.new("RGBA", (16, 16))
    if len(linhas) != 15 or any(len(l) != 12 for l in linhas): raise ValueError((nome, len(linhas), [len(l) for l in linhas]))
    for y, l in enumerate(linhas):
        for x, k in enumerate(l):
            m = (12 - LARGURA[y]) // 2; fora = lambda a, b: not 0 <= b < 15 or not (12 - LARGURA[b]) // 2 <= a < 12 - (12 - LARGURA[b]) // 2
            if fora(x, y): continue
            borda = fora(x - 1, y) or fora(x + 1, y) or fora(x, y - 1) or fora(x, y + 1); luz = (x - 4) * .8 + (y - 4) * .75
            c = letras[k] if k != "." else tons[0 if luz < .8 else 1 if luz < 6.2 else 2]
            if borda: c = tons[3] if k == "." else tuple(round(a * .55 + b * .45) for a, b in zip(c, tons[3]))
            im.putpixel((x + 2, y + 1), c)
    return im
if __name__ == "__main__":
    os.makedirs(os.path.join(AQUI, "itens"), exist_ok=True)
    for n in OVOS: ovo(n).save(os.path.join(AQUI, "itens", n + "_spawn_egg.png"))
    print(len(OVOS), "ovos")
