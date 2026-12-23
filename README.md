# Marti's Slayer Route

A RuneLite plugin for Slayer, all in one side panel:

- **Route:** shows the way to your Slayer task, and to your Slayer master when the task is done.
- **Gear:** the protection prayer, weakness, must-bring items and the best gear you own for your task, or any monster you search.
- **Warnings:** a soft sound before your health or prayer runs out, for when you look away from the game.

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

## How it picks a place

- Places are listed best first. The first one you have the quests and levels for is used.
- Press "Go" on another place to use that one for this task from now on.
- "Closest place" in the settings goes to whichever open place is quickest to reach.
- Konar's tasks only go to the area she gave you, and Krystilia's only to the Wilderness. Other tasks avoid the Wilderness unless you allow it.

"Usual way" is a hand-written tip with a common teleport. It is not measured from other players. It can differ from the drawn route, which only uses what Shortest Path knows you have. Set up your teleports and bank in Shortest Path's settings for the best result.

## Gear tab

- **Gear first:** the outfit is laid out like the game's worn equipment tab, so it fits on screen without scrolling. A green frame means you already wear the item. Point at an item for its name, or click it for the wiki.
- **Monster card:** kills left, protection prayer and weakness at a glance. Click it to pick another version or boss.
- **Foldable sections:** prayer tips, must-bring items, full weakness, the item list and how the numbers are worked out. Items you are missing are always shown in red above the gear.
- **Best gear you own:** the outfit with the most damage per second for melee, ranged and magic, worked out with the wiki's damage formulas from your real levels and everything you own. It counts the Slayer helmet (as if on task), salve amulets, dragon hunter weapons, Arclight, keris, leaf-bladed weapons and elemental weaknesses, skips gear you can't wear, and keeps must-wear items like earmuffs or an anti-dragon shield. Not counted yet: special attacks, Void and other set effects, and most unique weapon effects. **Assume boosts** in the settings adds potions, or potions and prayers.
- Open your bank once so it knows what you own. Search any task, monster or boss from the search bar.
- With [Best Gear Setup](https://runelite.net/plugin-hub/show/best-gear-setup) installed you can compare there with one click.

## Low health and prayer warning

Turn each sound on or off with the **Health** and **Prayer** speaker buttons at the top of the side panel.

A soft chime plays when your hitpoints drop below a share of your Hitpoints level (35% by default), and a higher chime when your prayer points drop below a number (15 by default) while a prayer is on. It repeats every 10 seconds while you stay low. You can change the levels, volume and repeat, warn only on a Slayer task, or also send a RuneLite notification.

## Known gaps

- Some places only have a route to the entrance. The panel says so.
- The Charred Dungeon, the Barrows crypt and the Viyeldi Caves are left out, because Shortest Path has no way in.
- No checked place: Warped creatures, Killerwatts, and Krystilia's Magic axes, Mammoths and Moss giants.
- No route for many boss tasks, including Vorkath, Zulrah, Giant Mole, Barrows and the Desert Treasure II bosses.
- No route for Konar's Waterfall Dungeon, Kebos Swamp, Poison Waste Dungeon or Wyrmscraig when the task's own list does not include them.

## Run it from source (developers)

You need a Java JDK, version 11 or newer. From this folder:

- Windows: double-click `Start Martis Slayer Route.bat`, or run `gradlew.bat run`
- macOS or Linux: `./gradlew run`

This starts RuneLite in developer mode with the plugin loaded. If you use a Jagex account, follow [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) to log in.

To run the unit tests: `gradlew.bat test`

## Data

Monster, prayer and item data in `gear.json` and `items.json` comes from the Old School RuneScape Wiki under CC BY-NC-SA 3.0, see `LICENSE-DATA.md`. `tools/build_gear.py` builds them.

Places come from [Slayer Sensei](https://github.com/rRexhepi/slayer-sensei) (BSD 2-Clause, see `THIRD_PARTY_LICENSES`). `tools/build_places.py` turns them into `places.json`. Every place and Slayer master was checked against the map in Shortest Path commit `e12fa009`, ignoring quest, level and item requirements.
