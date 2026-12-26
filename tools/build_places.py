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
    'tzkal-zuk': 'tzhaar_city', 'cerberus': 'taverley_dungeon',
}


def boss(key, name, point, usual=None, wilderness=False, **more):
    place = {'key': key, 'name': name, 'points': [point], 'inside': more.pop('inside', True), 'cannon': 'no'}
    if usual:
        place['usual'] = usual
    if wilderness:
        place['wilderness'] = True
    return {**place, **more}


DT2 = ['DESERT_TREASURE_II__THE_FALLEN_EMPIRE']
# Bosses with a place of their own. Coordinates come from Slayer Companion's location list and Shortest Path's own
# teleport tables. Each was checked with ReachabilityCheck on Shortest Path 31ac907. No route: Duke Sucellus.
BOSS_PLACES = {
    'abyssal sire': [boss('abyssal_nexus', 'Abyssal Nexus', [3039, 4800, 0], 'Fairy ring DIP', skills={'SLAYER': 85})],
    'barrows brothers': [boss('barrows', 'Barrows', [3565, 3289, 0], "Barrows Teleport or Mort'ton minigame teleport",
                              finished=['PRIEST_IN_PERIL'], note='Bring a spade.')],
    'callisto': [boss('callistos_den', "Callisto's Den", [3290, 3848, 0], wilderness=True, combat='multi'),
                 boss('hunters_end', "Hunter's End (Artio)", [3116, 3679, 0], wilderness=True, combat='single')],
    'chaos elemental': [boss('rogues_castle', "Rogues' Castle", [3261, 3927, 0], wilderness=True, combat='multi')],
    'chaos fanatic': [boss('west_of_lava_maze', 'West of the Lava Maze', [2979, 3846, 0], wilderness=True, combat='single')],
    'crazy archaeologists': [
        boss('tar_swamp', 'Fossil Island (Deranged archaeologist)', [3685, 3698, 0], 'Digsite pendant to Fossil Island',
             finished=['BONE_VOYAGE'], combat='single', note='Not for a Konar task.'),
        boss('ruins_west', 'Ruins (Crazy archaeologist)', [2977, 3702, 0], wilderness=True, combat='single')],
    'dagannoth kings': [boss('waterbirth_island', 'Waterbirth Island Dungeon', [2523, 3739, 0], 'Waterbirth Teleport',
                             inside=False, combat='multi')],
    'deranged archaeologist': [boss('tar_swamp', 'Fossil Island tar swamp', [3685, 3698, 0], 'Digsite pendant to Fossil Island',
                                    finished=['BONE_VOYAGE'], combat='single')],
    'giant mole': [boss('mole_hole', 'Falador Park mole hill', [2985, 3387, 0], 'Falador Teleport', inside=False, combat='multi',
                        note='Bring a spade to dig in, and a light source.')],
    'king black dragon': [boss('king_black_dragon_lair', 'King Black Dragon Lair', [2273, 4695, 0], wilderness=True, combat='multi')],
    'leviathan': [boss('the_scar', 'The Scar', [2076, 6372, 0], 'Ring of shadows to The Scar', finished=DT2, combat='single')],
    'maggot king': [boss('maggot_king_lair', "Vampyrium (Maggot King's lair)", [2678, 7850, 0], finished=['THE_BLOOD_MOON_RISES'],
                         skills={'SLAYER': 74}, combat='single')],
    'phantom muspah': [boss('ghorrock_dungeon', 'Ghorrock Dungeon', [2909, 10317, 0], 'Ring of shadows to Ghorrock Dungeon',
                            finished=['SECRETS_OF_THE_NORTH'], combat='single')],
    'scorpia': [boss('scorpia_cave', 'Scorpion Pit cave', [3233, 10341, 0], wilderness=True, combat='multi')],
    'shellbane gryphon': [boss('shellbane_gryphon_cave', 'Shellbane Gryphon Cave', [3175, 2478, 0], finished=['TROUBLED_TORTUGANS'],
                               skills={'SLAYER': 51}, combat='single')],
    'vardorvis': [boss('the_stranglewood', 'The Stranglewood', [1128, 3417, 0], 'Ring of shadows to The Stranglewood', finished=DT2,
                       combat='single')],
    'venenatis': [boss('silk_chasm', 'Silk Chasm', [3319, 3798, 0], wilderness=True, combat='multi'),
                  boss('web_chasm', 'Web Chasm (Spindel)', [3181, 3743, 0], wilderness=True, combat='single')],
    "vet'ion": [boss('vetions_rest', "Vet'ion's Rest", [3219, 3788, 0], wilderness=True, combat='multi'),
                boss('skeletal_tomb', "Skeletal Tomb (Calvar'ion)", [3164, 3672, 0], wilderness=True, combat='single')],
    'vorkath': [boss('ungael', 'Ungael', [2272, 4051, 0], 'Fremennik Sea Boots or Rellekka, then the boat', finished=['DRAGON_SLAYER_II'],
                     combat='single')],
    'whisperer': [boss('lassar_undercity', 'Lassar Undercity', [2656, 6369, 0], 'Ring of shadows to Lassar Undercity', finished=DT2,
                       combat='single')],
    'zulrah': [boss('zul_andra', 'Zul-Andra', [2213, 3056, 0], 'Zul-andra teleport scroll', finished=['REGICIDE'], combat='single')],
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
        bosses[name] = [o]
    else:
        missing.append('boss ' + name)
bosses.update(BOSS_PLACES)

# Tasks Slayer Sensei has no routable place for, by lower-case name. Same source and check as BOSS_PLACES.
named = {
    'venators': [boss('virer_hunting_ground', 'Virer Hunting Ground', [2511, 7748, 0], finished=['THE_BLOOD_MOON_RISES'],
                      skills={'SLAYER': 74}, combat='single'),
                 boss('apsul_hunting_ground', 'Apsul Hunting Ground', [2583, 7760, 0], finished=['THE_BLOOD_MOON_RISES'],
                      skills={'SLAYER': 74}, combat='single')],
    'warped creatures': [boss('poison_waste_dungeon', 'Poison Waste Dungeon', [2337, 3111, 0], finished=['THE_PATH_OF_GLOUPHRIE'],
                              inside=False, combat='multi', cannon='yes')],
    'killerwatts': [boss('killerwatt_plane', 'Killerwatt plane', [2656, 5210, 2], finished=['ERNEST_THE_CHICKEN'],
                         skills={'SLAYER': 37}, combat='single')],
}
wilderness_named = {
    'magic axes': [boss('magic_axe_hut', 'Magic Axe Hut', [3190, 3959, 0], wilderness=True, skills={'THIEVING': 23}, combat='single',
                        note='Bring a lockpick.')],
    'mammoths': [boss('west_of_the_chaos_temple', 'West of the Chaos Temple', [3171, 3594, 0], wilderness=True, combat='single',
                      cannon='yes')],
    'moss giants': [boss('south_east_of_the_lava_maze', 'South-east of the Lava Maze', [3145, 3812, 0], wilderness=True,
                         combat='single', cannon='yes')],
}

json.dump({'tasks': tasks, 'wilderness': wilderness, 'areas': areas, 'bosses': bosses, 'named': named,
           'wildernessNamed': wilderness_named}, open(sys.argv[2], 'w'),
          separators=(',', ':'), ensure_ascii=True)
print(len(tasks), 'tasks,', sum(len(t['places']) for t in tasks), 'places,', len(wilderness), 'wilderness tasks,',
      len(areas), 'areas,', len(bosses), 'bosses')
print('recommended place has no checked point:', missing)
print('no place at all:', [t['name'] for t in tasks + wilderness if not t['places']])
print('unused usual keys:', [k for k in USUAL if k not in locations])
print('first choice in the Wilderness:', [t['name'] for t in tasks if t['places'] and t['places'][0].get('wilderness')])
