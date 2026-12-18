"""Novo Bestiario Torto: le as loot tables dos chefes e escreve assets/ucdm/bestiary/drops.json para a aba Drops.
Rode da raiz do projeto: python Recursos/bestiario/gerar_drops.py"""
import json, os

RAIZ = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TABELAS = os.path.join(RAIZ, 'src/main/resources/data/ucdm/loot_table/entities')
SAIDA = os.path.join(RAIZ, 'src/main/resources/assets/ucdm/bestiary/drops.json')
# id do bestiario -> id da entidade
CHEFES = {i: i for i in "rocket_tyrant kakareko penasyd scathrax dryoskel vankyu zasworder mothok lushfiend king_lurker xalthurion lord_golem "
          "saurophaganax nexus_drake made_in_sauron sageki_kyiozaki aerocolossus pyrotitan electronite monochromatic".split()}
CHEFES['gaia'] = 'mater_natura_gaia'


def contagem(entry):
    for fn in entry.get('functions', []):
        if fn['function'] == 'minecraft:set_count':
            c = fn['count']
            if isinstance(c, dict):
                return int(c.get('min', 1)), int(c.get('max', 1))
            return int(c), int(c)
    return 1, 1


saida = {}
for chefe, entidade in CHEFES.items():
    caminho = os.path.join(TABELAS, entidade + '.json')
    itens = []
    if os.path.exists(caminho):
        for pool in json.load(open(caminho, encoding='utf-8')).get('pools', []):
            chance = 1.0
            jogador = False
            for c in pool.get('conditions', []):
                if c['condition'] == 'minecraft:random_chance_with_enchanted_bonus':
                    chance = float(c.get('unenchanted_chance', 1.0))
                elif c['condition'] == 'minecraft:random_chance':
                    chance = float(c.get('chance', 1.0))
                elif c['condition'] == 'minecraft:killed_by_player':
                    jogador = True
            entradas = pool.get('entries', [])
            for e in entradas:
                if e['type'] != 'minecraft:item':
                    continue
                lo, hi = contagem(e)
                peso = e.get('weight', 1) / max(1, sum(x.get('weight', 1) for x in entradas)) if len(entradas) > 1 else 1.0
                itens.append({'item': e['name'], 'min': lo, 'max': hi, 'chance': round(chance * peso, 4), 'player': jogador})
    saida[chefe] = itens

os.makedirs(os.path.dirname(SAIDA), exist_ok=True)
with open(SAIDA, 'w', encoding='utf-8', newline='\n') as f:
    json.dump(saida, f, indent=1, ensure_ascii=False)
print({k: len(v) for k, v in saida.items()})
