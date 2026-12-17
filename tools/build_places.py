"""Builds places.json from a checkout of Slayer Sensei. Usage: build_places.py <slayer-sensei checkout> <output>"""
import json, os, sys

src = json.load(open(sys.argv[1] + '/src/main/resources/slayer_areas.json'))
locations = {l['key']: l for l in src['locations']}

# Commonly used teleports, written by hand. Not based on player statistics.
USUAL = {
    'slayer_tower': 'Slayer ring to the Slayer Tower, or fairy ring CKS',
    'fremennik_slayer_dungeon': 'Slayer ring to the Fremennik Slayer Dungeon',
    'stronghold_slayer_dungeon': 'Slayer ring to the Stronghold Slayer Cave',
    'tarns_lair': "Slayer ring to Tarn's Lair",
    'catacombs_of_kourend': "Xeric's talisman to Xeric's Heart",
    'karuulm_slayer_dungeon': "Rada's blessing 3 or 4 to Mount Karuulm",
    'taverley_dungeon': 'Falador Teleport, then walk west',
    'god_wars_dungeon': 'Trollheim Teleport, then walk north',
    'smoke_devil_dungeon': 'Ring of dueling to Castle Wars, then walk south',
    'iorwerth_dungeon': 'Teleport crystal to Prifddinas',
    'fossil_island': 'Digsite pendant to Fossil Island',
    'wyvern_cave': 'Digsite pendant to Fossil Island',
    'lithkren_vault': 'Digsite pendant to Lithkren',
    'ancient_cavern': 'Games necklace to the Barbarian Outpost, then the whirlpool',
    'chasm_of_fire': 'Fairy ring DJR',
    'brine_rat_cavern': 'Fairy ring DKS',
    'kraken_cove': 'Fairy ring AKQ',
    'lighthouse': 'Fairy ring ALP',
    'kalphite_cave': 'Desert amulet 4, or glory to Al Kharid and walk south',
    'neypotzli': "Pendant of ates to Ralos' Rise",
    'brimhaven_dungeon': 'House teleport with a Brimhaven house, or the boat from Ardougne',
    'asgarnian_ice_dungeon': 'Fairy ring AIQ, then walk north',
    'death_plateau': 'Games necklace to Burthorpe, then walk north',
    'darkmeyer': "Drakan's medallion to Darkmeyer",
    'karamja_near_the_volcano': 'Amulet of glory to Karamja',
    'lumbridge': 'Lumbridge Teleport, then walk',
    'lumbridge_east_farm': 'Lumbridge Teleport, then walk north',
    'lumbridge_swamp_caves': 'Lumbridge Teleport, then walk south',
    'varrock_sewers': 'Varrock Teleport',
    'stronghold_of_security': 'Skull sceptre, or glory to Edgeville and walk south',
    'al_kharid_mine': 'Amulet of glory to Al Kharid, then walk north',
    'white_wolf_mountain': 'Camelot Teleport, then walk west',
    'north_east_of_ardougne': 'Fairy ring BLR',
    'combat_training_camp': 'Ardougne Teleport, then walk',
    'outpost': 'Necklace of passage to the Outpost',
    'legends_guild_dungeon': 'Quest point cape, or fairy ring BLR',
    'canifis': 'Kharyrll Teleport, or fairy ring CKS',
    'zanaris': 'Fairy ring to Zanaris',
    'iorwerth_camp': 'Iorwerth camp teleport scroll',
    'dwarven_mine': 'Falador Teleport, then walk',
    'mortton': "Mort'ton teleport scroll or Shades of Mort'ton minigame teleport",
    'mudskipper_point': 'Fairy ring AIQ',
    'kharidian_desert_north_of_nardah': 'Fairy ring DLQ',
    'uzer_mastaba': 'Fairy ring DLQ, then walk',
    'braindeath_island': 'Ectophial, then talk to Pirate Pete',
    'miscellania_and_etceteria_dungeon': 'Ring of wealth to Miscellania, or fairy ring CIP',
    'ice_mountain': 'Lassar Teleport',
    'mos_leharmless': "Mos le'harmless teleport scroll",
    'mos_leharmless_cave': "Mos le'harmless teleport scroll",
    'north_lunar_isle': 'Moonclan Teleport',
    'dorgesh_kaan_south_dungeon': 'Fairy ring AJQ',
    'tzhaar_city': 'Fairy ring BLP',
    'morytania_spider_cave': 'Spider cave teleport scroll',
    'eastern_gryphon_dungeon': 'Fairy ring CJQ',
    'sourhog_cave': 'Draynor Manor Teleport, then walk',
}
# Bosses that share an entrance with a known place. Others have no checked route.
BOSSES = {
    'araxxor': 'morytania_spider_cave', 'commander zilyana': 'god_wars_dungeon', 'general graardor': 'god_wars_dungeon',
    "k'ril tsutsaroth": 'god_wars_dungeon', "kree'arra": 'god_wars_dungeon', 'alchemical hydra': 'karuulm_slayer_dungeon',
    'cave kraken boss': 'kraken_cove', 'grotesque guardians': 'slayer_tower', 'kalphite queen': 'kalphite_lair',
    'thermonuclear smoke devil': 'smoke_devil_dungeon', 'sarachnis': 'forthos_dungeon', 'tztok-jad': 'tzhaar_city',
    'tzkal-zuk': 'tzhaar_city', 'cerberus': 'taverley_dungeon', 'barrows brothers': 'barrows',
}


def in_wilderness(p):
    x, y, _ = p
    return (2944 <= x < 3392 and 3523 <= y < 3971) or (2944 <= x < 3264 and 9918 <= y < 10360)


# Tiles that Shortest Path's map cannot reach: most are the entrance object itself, moved to the nearest
# tile that can be stood on. Found with Slayer Sensei's ReachabilityCheck on Shortest Path e12fa009.
fixes = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'tile_fixes.json')))


def fix(points):
    names = [(p, ' '.join(map(str, p))) for p in points or [] if p]
    return [fixes['move'].get(n, list(p)) for p, n in names if n not in fixes['unreachable']]


def option(key, task_id, spots, entrance, label=None):
    loc = locations[key]
    task = next((t for t in loc.get('tasks', []) if t['taskId'] == task_id), {})
    routable = loc.get('entranceRoutable') is not False
    spots = fix(spots)
    points = spots or (fix([entrance]) if routable else [])
    if not points:
        return None
    out = {'key': key, 'name': label or loc['label'], 'points': points, 'inside': bool(spots)}
    if any(in_wilderness(p) for p in points + ([entrance] if entrance else [])) or 'ilderness' in out['name']:
        out['wilderness'] = True
    for field in ('combat', 'cannon'):
        value = task.get(field, loc.get(field))
        if value:
            out[field] = value
    access = [a for a in (loc.get('access'), task.get('access')) if a]
    finished = sorted({q for a in access for q in a.get('questsFinished', [])})
    started = sorted({q for a in access for q in a.get('questsStarted', [])} - set(finished))
    skills = {}
    for a in access:
        for name, level in a.get('skills', {}).items():
            skills[name] = max(level, skills.get(name, 0))
    notes = [a['note'] for a in access if a.get('note')] + [n for n in (loc.get('note'), task.get('note')) if n]
    for name, value in (('finished', finished), ('started', started), ('skills', skills), ('note', ' '.join(notes)),
                        ('usual', USUAL.get(key)), ('area', loc.get('areaId'))):
        if value:
            out[name] = value
    return out


def spots_of(key, task_id):
    return [s for t in locations[key].get('tasks', []) if t['taskId'] == task_id for s in t.get('spots') or []]


tasks, missing = [], []
for t in src['taskLocations']:
    keys = [t['recommended']] + [k for k in t['locations'] if k != t['recommended']]
    options = [option(k, t['taskId'], spots_of(k, t['taskId']), locations[k].get('entrance')) for k in keys]
    if options[0] is None:
        missing.append(t['task'])
    tasks.append({'id': t['taskId'], 'name': t['task'], 'places': [o for o in options if o]})

wilderness = []
for t in src['wildernessTaskLocations']:
    rec = t.get('recommended')
    places = sorted(t['places'], key=lambda p: p['key'] != rec)
    options = [option(p['key'], t['taskId'], p.get('spots'), p.get('entrance'), p.get('label')) for p in places]
    for o in options:
        if o:
            o['wilderness'] = True
    wilderness.append({'id': t['taskId'], 'name': t['task'], 'places': [o for o in options if o]})

areas = []
for loc in src['locations']:
    if loc.get('areaId'):
        o = option(loc['key'], 0, None, loc.get('entrance'))
        if o:
            areas.append(o)

bosses = {}
for name, key in BOSSES.items():
    loc = locations[key]
    o = option(key, 0, None, loc.get('entrance'))
    if o:
        bosses[name] = o
    else:
        missing.append('boss ' + name)

json.dump({'tasks': tasks, 'wilderness': wilderness, 'areas': areas, 'bosses': bosses}, open(sys.argv[2], 'w'),
          separators=(',', ':'), ensure_ascii=True)
print(len(tasks), 'tasks,', sum(len(t['places']) for t in tasks), 'places,', len(wilderness), 'wilderness tasks,',
      len(areas), 'areas,', len(bosses), 'bosses')
print('recommended place has no checked point:', missing)
print('no place at all:', [t['name'] for t in tasks + wilderness if not t['places']])
print('unused usual keys:', [k for k in USUAL if k not in locations])
print('first choice in the Wilderness:', [t['name'] for t in tasks if t['places'] and t['places'][0].get('wilderness')])
