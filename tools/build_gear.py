"""Builds gear.json from Slayer Companion's wiki-derived data.

Usage: python3 tools/build_gear.py <slayer-companion checkout> <best-gear-setup checkout> src/main/resources/com/slayerroute/gear.json

The output is derived from the Old School RuneScape Wiki and stays under CC BY-NC-SA 3.0, see LICENSE-DATA.md.
"""
import json, os, re, sys, collections

import gzip

src, bgs, out = sys.argv[1], sys.argv[2], sys.argv[3]
# The wiki's own boss flag and combat level, by NPC id, from Best Gear Setup's bundled wiki data
wiki = {}
PRAYER = {'MELEE': 'melee', 'MISSILES': 'ranged', 'MAGIC': 'magic'}
rules = json.load(open(os.path.join(bgs, 'src/main/resources/com/bestgearsetup/encounter-prayers.json')))['rules']


HALBERD_ONLY = {'Aviansie', 'Wingman Skree', 'Flockleader Geerin', 'Flight Kilisa', "Kree'arra", 'Zulrah', 'Dawn'}

def rule_for(name):
    # Same matching as Best Gear Setup's Overheads: a name, one of its versions, or a "prefix:" name start
    name = name.lower()
    for rule in rules:
        for base in rule.get('names', []):
            if base.startswith('prefix:') and name.startswith(base[7:]) or name == base or name.startswith(base + ' ('):
                return rule if 'note' in rule else None
    return None
for m in json.load(gzip.open(os.path.join(bgs, 'src/main/resources/com/bestgearsetup/wiki-monsters.json.gz')))['monsters']:
    for i in m.get('ids') or [m['id']]:
        wiki.setdefault(i, []).append(m)


def wiki_entry(monster):
    # Several wiki versions can share an NPC id, so the name must match too
    name = monster['name'].lower()
    for m in wiki.get(monster['id'], []):
        if m['name'] == name or m['name'].startswith(base(name).lower() + ' (') or m['name'] == base(name).lower():
            return m
    return None
res = os.path.join(src, 'src/main/resources/com/slayercompanion')
monsters = {m['id']: m for m in json.load(open(os.path.join(res, 'monsters.json')))}
tasks = json.load(open(os.path.join(res, 'tasks.json')))

# Items found by name in game, because no fixed list of ids covers them
DRAGONFIRE = {'name': 'anti-dragon shield or dragonfire shield', 'icon': 1540,
              'names': ['anti-dragon shield', 'dragonfire shield', 'dragonfire ward', 'ancient wyvern shield']}


def kinds(style):
    s = style.lower()
    if 'dragonfire' in s:
        return {'dragonfire'}
    if 'icy breath' in s:
        return {'icy'}
    if s.startswith('typeless') or s in ('none', 'all', 'bleed', 'area of effect'):
        return set()
    # "Magical melee" and "magical ranged" hit with magic accuracy, but the protection prayer that stops them is
    # the one for how they are delivered: Protect from Melee for Bloodveld, Protect from Missiles for Zygomites.
    if 'magical melee' in s or s.startswith('ranged melee') or s.startswith('melee'):
        return {'melee'}
    if 'magical ranged' in s:
        return {'ranged'}
    if 'magic' in s:
        return {'magic'} | ({'ranged'} if s == 'ranged magic' else set())
    if 'ranged' in s:
        return {'ranged'}
    if any(k in s for k in ('crush', 'slash', 'stab')):
        return {'melee'}
    return set()


def key(name):
    k = name.lower().strip()
    k = k[4:] if k.startswith('the ') else k
    return k[:-1] if k.endswith('s') else k


def base(name):
    return re.sub(r'\s*\(.*\)\s*$', '', name).strip()


def summary(ms):
    count = collections.Counter()
    flags = set()
    for m in ms:
        ks = set()
        for st in m['attackStyles']:
            ks |= kinds(st)
        flags |= ks & {'dragonfire', 'icy'}
        for k in ks - {'dragonfire', 'icy'}:
            count[k] += 1
    d = collections.defaultdict(float)
    for m in ms:
        for k, v in m['defensiveBonuses'].items():
            d[k] += v / len(ms)
    elem = collections.Counter(m['elementalWeakness'] for m in ms if m.get('elementalWeakness'))
    found = [x for x in (rule_for(m['name']) for m in ms) if x]
    melee_prayers, melee_note = [], None
    if found:
        # The most common advice among the versions; ties go to the first listed
        votes = collections.Counter(tuple(x['prayers']) for x in found if x.get('prayers'))
        if votes:
            best = votes.most_common(1)[0][0]
            rule = next(x for x in found if tuple(x.get('prayers', ())) == best)
            prayers, mixed, note = [PRAYER[p] for p in best], False, rule['note']
            melee = rule.get('melee')
            if melee and melee.get('prayers') and [PRAYER[p] for p in melee['prayers']] != prayers:
                melee_prayers, melee_note = [PRAYER[p] for p in melee['prayers']], melee.get('note')
        else:
            prayers, mixed, note = [], False, found[0]['note']
    else:
        prayers = [k for k, n in count.most_common() if n >= 0.3 * len(ms)]
        mixed = len(count) > 1 and count.most_common(2)[0][1] == count.most_common(2)[1][1]
        note = None
    first = ms[0]
    names = ' '.join(m['name'].lower() for m in ms)
    known = [w for w in (wiki_entry(m) for m in ms) if w]
    traits = [{a['name'] for a in w['attributes']} for w in known]

    def every(*names):
        return bool(traits) and all(t & set(names) for t in traits)
    # Styles that do nothing at all to every version
    immune = [style for style, names in (
        ('melee', ('melee immune', 'magic only', 'ranged only')),
        ('ranged', ('ranged immune', 'magic only', 'melee only')),
        ('magic', ('magic immune', 'melee only', 'ranged only'))) if every(*names)]
    return {
        'size': round(sum(w['size'] for w in known) / len(known)) if known else 1,
        'magicBonus': round(sum(w['magicAttackBonus'] or 0 for w in known) / len(known)) if known else 0,
        'poison': any(m['poisonous'] for m in ms),
        'venom': any(m['venomous'] for m in ms),
        'immune': immune,
        # In the air or out of reach, so only halberds work of all melee weapons
        'halberdOnly': all(m['name'].split(' (')[0] in HALBERD_ONLY for m in ms),
        'vampyre': every('vampyre (t2)', 'vampyre (t3)'),
        'defenceLevel': round(sum(m['defenceLevel'] for m in ms) / len(ms)),
        'magicLevel': round(sum(m['magicLevel'] for m in ms) / len(ms)),
        'armour': {'light': round(d['light']), 'standard': round(d['standard']), 'heavy': round(d['heavy'])},
        'undead': any(m['undead'] for m in ms),
        'demon': any(m['demon'] for m in ms),
        'dragon': any(m['dragon'] for m in ms),
        'kalphite': 'kalphite' in names or 'scarab' in names,
        'weakness': max((m.get('elementalWeaknessPercent') or 0) for m in ms),
        'prayers': prayers,
        # No attack is more common than another, so there is no main prayer
        'mixed': mixed,
        'note': note,
        'reviewed': bool(found),
        'meleePrayers': melee_prayers,
        'meleeNote': melee_note,
        'defence': {'stab': round(d['stab']), 'slash': round(d['slash']), 'crush': round(d['crush']),
                    'magic': round(d['magic']), 'ranged': round((d['light'] + d['standard'] + d['heavy']) / 3)},
        'element': elem.most_common(1)[0][0] if elem else None,
        'dragonfire': 'dragonfire' in flags,
        'maxHit': max(m.get('maxHit') or 0 for m in ms),
        'hitpoints': max(m['hitpoints'] for m in ms),
    }


# Boss tasks, which Konar, Nieve, Duradel and others assign as "Boss" tasks
BOSS_TASKS = {
    'Araxxor', 'Barrows Brothers', 'Callisto', 'Cerberus', 'Commander Zilyana', 'Crazy Archaeologists', 'Dagannoth Kings',
    'Deranged Archaeologist', 'Duke Sucellus', 'General Graardor', "K'ril Tsutsaroth", "Kree'arra", 'Sarachnis', 'Scorpia',
    'The Abyssal Sire', 'The Alchemical Hydra', 'The Cave Kraken Boss', 'The Chaos Elemental', 'The Chaos Fanatic',
    'The Giant Mole', 'The Grotesque Guardians', 'The Kalphite Queen', 'The King Black Dragon', 'The Leviathan',
    'The Maggot King', 'The Phantom Muspah', 'The Shellbane Gryphon', 'The Thermonuclear Smoke Devil', 'The Whisperer',
    'TzKal-Zuk', 'TzTok-Jad', 'Vardorvis', 'Venenatis', "Vet'ion", 'Vorkath', 'Zulrah',
}
missing = BOSS_TASKS - {t['name'] for t in tasks}
assert not missing, missing

result = []
for t in tasks:
    ms = [monsters[i] for i in t['monsterIds'] if i in monsters]
    if not ms:
        continue
    main_hp = ms[0]['hitpoints']
    groups = collections.OrderedDict()
    for m in ms:
        groups.setdefault(base(m['name']), []).append(m)
    variants = []
    for name, group in groups.items():
        known = [w for w in (wiki_entry(m) for m in group) if w]
        boss = any(w.get('boss') for w in known) if known else all(m['hitpoints'] > 3 * main_hp for m in group)
        if t['name'] in BOSS_TASKS:
            boss = True
        elif key(t['name']) == key(name) or key(t['name']).startswith(key(name)):
            # The wiki files some ordinary monsters, such as the Black demon, under bosses
            boss = False
        levels = sorted({w['combatLevel'] for w in known if w.get('combatLevel')})
        v = {'name': name, 'id': group[0]['id'], 'boss': boss, 'levels': levels}
        v.update(summary(group))
        variants.append(v)
    # The monster the task is named after first, then the other monsters, bosses last
    def named(v):
        a, b = key(t['name']), key(v['name'])
        return 0 if a == b or a.startswith(b) or b.startswith(a) else 1
    variants.sort(key=lambda v: (v['boss'], named(v)))
    boss_names = {v['name'] for v in variants if v['boss']}
    normal = [m for m in ms if base(m['name']) not in boss_names]
    main = [v for v in variants if not v['boss'] and named(v) == 0]
    boss_names = set()

    required = [{'name': r['name'], 'ids': r['itemIds'], 'icon': r['itemIds'][0]} for r in t['requiredItems'] if r['itemIds']]
    if any(v['dragonfire'] for v in variants if not v['boss']) and not any('shield' in r['name'] for r in required):
        required.append(DRAGONFIRE)
    task = {'name': t['name'], 'required': required, 'variants': variants}
    main_monsters = [m for m in normal if base(m['name']) in {v['name'] for v in main}]
    task.update(summary(main_monsters or normal or ms))
    result.append(task)

# Gear that can't be used on slayer monsters: Bounty Hunter's, the Gauntlet's, and Deadman and league gear, plus one event reward
UNUSABLE = re.compile(r"\((bh|deadman|deadman mode|attuned|basic|perfected|beta|the gauntlet)\)|blighted|^starter |^echo (?!boots)|^corrupted "
                      r"|^wilderness champion amulet", re.I)
UNUSABLE_SOURCE = re.compile(r"League|Grid Master|From Echo |Gauntlet|Deadman|From Bounty Hunter Store")

items = {}
for e in json.load(open(os.path.join(res, 'equipment.json'))):
    entry = {'n': e['name']}
    if e.get('category'):
        entry['c'] = e['category']
    if e.get('skillReqs'):
        entry['r'] = {k.upper(): v for k, v in e['skillReqs'].items()}
    if e.get('questReqs'):
        entry['q'] = e['questReqs']
    if UNUSABLE.search(e['name']) or UNUSABLE_SOURCE.search(e.get('source') or ''):
        entry['x'] = True
    items[e['itemId']] = entry
json.dump({'source': 'Old School RuneScape Wiki via Slayer Companion, CC BY-NC-SA 3.0', 'items': items},
          open(os.path.join(os.path.dirname(out), 'items.json'), 'w'), separators=(',', ':'))

json.dump({'source': 'Old School RuneScape Wiki via Slayer Companion, CC BY-NC-SA 3.0', 'tasks': result},
          open(out, 'w'), separators=(',', ':'))
print(len(result), 'tasks;', sum(len(t['variants']) for t in result), 'versions;',
      sum(v['boss'] for t in result for v in t['variants']), 'bosses')
