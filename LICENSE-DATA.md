# Data licence

The code is BSD 2-Clause, see `LICENSE`.

`src/main/resources/com/slayerroute/gear.json`, `items.json` and `advice.json` are **not** covered by that licence. The first two are built by
`tools/build_gear.py` from the data files of [Slayer Companion](https://github.com/idayley/slayer-companion)
(code BSD 2-Clause, Copyright (c) 2026, idayley), whose monster and task data comes from the
[Old School RuneScape Wiki](https://oldschool.runescape.wiki), partly through Weird Gloop's
[osrs-dps-calc](https://github.com/weirdgloop/osrs-dps-calc). `items.json` (weapon types and wear requirements) comes from Slayer Companion's equipment data, from the same sources.

The protection prayer advice comes from Best Gear Setup's hand-reviewed `encounter-prayers.json`, based on the wiki's
strategy pages and attack styles. Which versions are bosses, and their combat levels, come from the wiki monster data bundled with
[Best Gear Setup](https://github.com/aknaus1/best-gear-setup) (code BSD 2-Clause, Copyright (c) 2026, aknaus).

`advice.json` (which tasks to do, skip or block, and the advice for Mortimer) is written by hand from the wiki's Slayer task and
Slayer master pages. The positions of the boss places in `places.json` come from Slayer Companion's location data.

That data, and `gear.json`, `items.json` and `advice.json` as works derived from it, is licensed under
[CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/):
credit the Old School RuneScape Wiki, no commercial use, and share changes under the same licence.
The plugin credits the wiki in its side panel.

Old School RuneScape is the property of Jagex Ltd. This plugin is not affiliated with Jagex.
