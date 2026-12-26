# Marti's Slayer Route

A RuneLite plugin for Slayer, all in one side panel:

- **Route:** shows the way to your Slayer task, and to your Slayer master when the task is done.
- **Gear:** the protection prayer, weakness, must-bring items and the best gear you own for your task, or any monster you search.
- **Tasks:** whether a task is worth doing, which task to pick from Mortimer, and your own XP and kills per hour.
- **Bank:** can outline the best gear for your task while your bank is open (off by default).
- **Sounds:** a soft sound before your health or prayer runs out, or when a superior appears, for when you look away.

| Route | Gear | Tasks |
|---|---|---|
| ![Route tab](docs/route.png) | ![Gear tab](docs/gear.png) | ![Tasks tab](docs/tasks.png) |

> **Needs the Shortest Path plugin for the route.** The plugin works out where to go, and [Shortest Path](https://runelite.net/plugin-hub/show/shortest-path) draws the route. Install both from the Plugin Hub and make sure both are turned on. Without Shortest Path you only get the place name, the usual way there and a pin on the world map, and the side panel shows a warning.

## Install

1. In RuneLite, open the Plugin Hub.
2. Install **Shortest Path** and turn it on.
3. Install **Marti's Slayer Route**.

## When it routes

- You get a new task: to the recommended place for it.
- You use "Check" on a Slayer helmet, enchanted gem, eternal gem or Slayer ring: to the task, or to a master if you have none.
- You finish a task: to your Slayer master. This is the last one you used, unless you choose one in the settings.
- You press a button in the side panel.

## When the route stops

- You arrive.
- You hit a monster that counts for your task, wherever you are. Turn this off with "Stop when you attack" in the settings. Konar's and Krystilia's tasks only count in one area, so there it waits for a kill that counts.
- You press **Stop**.

## How it picks a place

- Places are listed best first. The first one you have the quests and levels for is used.
- The Route tab shows the way as a trail: the usual teleport and walk when there is a tip for the place, then where the monsters are.
- Press "go" on another place to use that one for this task from now on.
- "Closest place" in the settings goes to whichever open place is quickest to reach.
- Konar's tasks only go to the area she gave you, and Krystilia's only to the Wilderness. Other tasks avoid the Wilderness unless you allow it.

"Usual way" is a hand-written tip with a common teleport. It is not measured from other players. It can differ from the drawn route, which only uses what Shortest Path knows you have. Set up your teleports and bank in Shortest Path's settings for the best result.

## Gear tab

- **Gear first:** the outfit is in two rows of round slots, so it fits on screen without scrolling. A green ring means you already wear the item. Point at an item for its name, or click it for the wiki.
- **Prayer:** the protection prayer is on the red seal above the gear. Click it for all the tips.
- **Versions:** click "versions" under the name to pick another version or boss.
- **Must-bring items:** always shown right under the gear, marked "Have" or "Missing".
- **Sections that open:** full weakness, the item list and how the numbers are worked out. Items you are missing are always shown in red above the gear.
- **Best gear you own:** the outfit with the most damage per second for melee, ranged and magic, worked out with the wiki's damage formulas from your real levels and everything you own. It counts the Slayer helmet (as if on task), salve amulets, Void, crystal, obsidian and Inquisitor's sets, the twisted bow, scythe and Osmumten's fang, dragon, demon and kalphite weapons, leaf-bladed weapons and elemental weaknesses. It skips gear you can't wear or that doesn't work on the monster, and keeps must-wear items like earmuffs or an anti-dragon shield. Not counted: special attacks, enchanted bolt effects and effects that build up. **Assume boosts** in the settings adds potions, or potions and prayers.
- **Pack your bag:** potions, food, antifire and a cannon where the place allows one. A green ring means you have it. Open it for the reasons.
- **What should I buy next?** Compares gear on the Grand Exchange with what you own, for this monster or for the tasks you do most. It shows the best value and the biggest boost, the price, and a quest you still need. You can set a budget in the settings. Prices are RuneLite's, and for untradeable gear they are the price of its parts.
- **In your bank:** turn on "Highlight gear in the bank" in the settings to give the best outfit for the style you are looking at a coloured outline, and must-bring items an orange one.
- Open your bank once so it knows what you own. Search any task, monster or boss from the search bar.
- With [Best Gear Setup](https://runelite.net/plugin-hub/show/best-gear-setup) installed you can compare there with one click.

## Tasks tab

- **Do, skip or block** for XP and for money, on this tab and on the Route tab.
- **Mortimer:** all of his tasks, from best to block. He only gives tasks with superiors, and skipping one costs 100 points.
- **Your numbers:** kills left, time left, and kills and Slayer XP per hour for each task. Breaks over 5 minutes don't count. They are saved per account, on your computer or in your RuneLite profile.

The advice is a guide based on the wiki's task tables. Your gear and goals can make another choice better.

## Warning sounds

Turn each sound on or off with the **HP**, **Prayer** and **Superior** speaker buttons at the bottom of the side panel. **Superior** is the alarm for superior Slayer monsters.

A soft chime plays when your hitpoints drop below a share of your Hitpoints level (35% by default), and a higher chime when your prayer points drop below a number (15 by default) while a prayer is on. It repeats every 10 seconds while you stay low. You can change the levels, volume and repeat, warn only on a Slayer task, or also send a RuneLite notification.

## Known gaps

- Some places only have a route to the entrance. The panel says so.
- The Charred Dungeon, the Barrows crypt and the Viyeldi Caves are left out, because Shortest Path has no way in.
- Warped creatures only have a route to the entrance, and Duke Sucellus has no route.
- Some bosses are reached by boat, a portal or an instance. Those routes stop at the last place you can walk to.
- No route for Konar's Waterfall Dungeon, Kebos Swamp, Poison Waste Dungeon or Wyrmscraig when the task's own list does not include them.

## Run it from source (developers)

You need a Java JDK, version 11 or newer. From this folder:

- Windows: double-click `Start Martis Slayer Route.bat`, or run `gradlew.bat run`
- macOS or Linux: `./gradlew run`

This starts RuneLite in developer mode with the plugin loaded. If you use a Jagex account, follow [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) to log in.

To run the unit tests: `gradlew.bat test`

## Data

Monster, prayer and item data in `gear.json` and `items.json`, and the task advice in `advice.json`, comes from the Old School RuneScape Wiki under CC BY-NC-SA 3.0, see `LICENSE-DATA.md`. `tools/build_gear.py` builds them.

Places come from [Slayer Sensei](https://github.com/rRexhepi/slayer-sensei) (BSD 2-Clause, see `THIRD_PARTY_LICENSES`), with boss places added by hand. `tools/build_places.py` turns them into `places.json`. Every place and Slayer master was checked against the map in Shortest Path commit `e12fa009`, ignoring quest, level and item requirements.
