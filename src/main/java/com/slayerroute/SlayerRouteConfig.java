package com.slayerroute;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(SlayerRouteConfig.GROUP)
public interface SlayerRouteConfig extends Config
{
	String GROUP = "slayer-route";
	String PLACE_KEY = "place_";
	/**
	 * Per account: the item ids last seen in the bank, and when
	 */
	String BANK = "bank";
	String BANK_SAVED = "bankSaved";
	String LOW_HEALTH = "lowHealthWarning";
	String LOW_PRAYER = "lowPrayerWarning";
	String SUPERIOR = "superiorSound";
	/**
	 * Per account: coins and platinum last seen in the bank, and kills, XP and time per task
	 */
	String BANK_COINS = "bankCoins";
	String TASK_STATS = "taskStats";

	@ConfigSection(
		name = "Route",
		description = "Showing the way to your task and Slayer master",
		position = 0
	)
	String routeSection = "route";

	@ConfigSection(
		name = "Gear",
		description = "The gear finder and Best Gear Setup",
		position = 1
	)
	String gearSection = "gear";

	@ConfigSection(
		name = "Warning sounds",
		description = "A soft sound before your health or prayer runs out, or when a superior appears, for when you look away",
		position = 2
	)
	String warningSection = "warning";

	@ConfigItem(
		keyName = "routeOnNewTask",
		name = "Route on new task",
		description = "Show the way when you get a task",
		position = 1,
		section = routeSection
	)
	default boolean routeOnNewTask()
	{
		return true;
	}

	@ConfigItem(
		keyName = "routeOnCheck",
		name = "Route on Check",
		description = "Show the way when you check your Slayer helmet, gem or ring",
		position = 2,
		section = routeSection
	)
	default boolean routeOnCheck()
	{
		return true;
	}

	@ConfigItem(
		keyName = "stopOnAttack",
		name = "Stop when you attack",
		description = "Remove the route once you hit a monster for your task, even if you went somewhere else",
		position = 8,
		section = routeSection
	)
	default boolean stopOnAttack()
	{
		return true;
	}

	@ConfigItem(
		keyName = "routeOnFinish",
		name = "Route to master when done",
		description = "Show the way to your Slayer master when you finish a task",
		position = 3,
		section = routeSection
	)
	default boolean routeOnFinish()
	{
		return true;
	}

	@ConfigItem(
		keyName = "master",
		name = "Slayer master",
		description = "Which master to go to for a new task",
		position = 4,
		section = routeSection
	)
	default MasterChoice master()
	{
		return MasterChoice.LAST_USED;
	}

	@ConfigItem(
		keyName = "closestPlace",
		name = "Closest place",
		description = "Go to whichever place is quickest to reach, not the recommended one. A place you picked still comes first.",
		position = 5,
		section = routeSection
	)
	default boolean closestPlace()
	{
		return false;
	}

	@ConfigItem(
		keyName = "allowWilderness",
		name = "Suggest the Wilderness",
		description = "Allow Wilderness places for tasks that can be done elsewhere",
		position = 6,
		section = routeSection
	)
	default boolean allowWilderness()
	{
		return false;
	}

	@ConfigItem(
		keyName = "showOverlay",
		name = "Show overlay",
		description = "Show where you are going on screen until you arrive",
		position = 7,
		section = routeSection
	)
	default boolean showOverlay()
	{
		return true;
	}

	@ConfigItem(
		keyName = "boosts",
		name = "Assume boosts",
		description = "What the gear finder assumes you use: no boosts, super combat / ranging / magic potions,"
			+ " or potions plus Piety, Rigour and Augury (or the best prayer your Prayer level allows)",
		position = 10,
		section = gearSection
	)
	default Boosts boosts()
	{
		return Boosts.NONE;
	}

	@ConfigItem(
		keyName = "gearOnNewTask",
		name = "Open Best Gear Setup on new task",
		description = "Also search Best Gear Setup (if installed) for your new task's monster as soon as you get the task",
		position = 11,
		section = gearSection
	)
	default boolean gearOnNewTask()
	{
		return false;
	}

	@ConfigItem(
		keyName = "bankHighlight",
		name = "Highlight gear in the bank",
		description = "Outline the best gear for your task, and its must-bring items, while your bank is open",
		position = 12,
		section = gearSection
	)
	default boolean bankHighlight()
	{
		return true;
	}

	@Range(max = 10_000)
	@ConfigItem(
		keyName = "upgradeBudget",
		name = "Upgrade budget (millions)",
		description = "The most an item in \"What should I buy next?\" may cost, in millions of coins. 0 for no limit.",
		position = 13,
		section = gearSection
	)
	default int upgradeBudget()
	{
		return 0;
	}

	@ConfigItem(
		keyName = LOW_HEALTH,
		name = "Low health sound",
		description = "Play a soft warning sound when your hitpoints drop below the level below. Off also stops its notification.",
		position = 20,
		section = warningSection
	)
	default boolean lowHealthWarning()
	{
		return true;
	}

	@Range(min = 5, max = 90)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "lowHealthPercent",
		name = "Health below",
		description = "Warn when your hitpoints are below this share of your Hitpoints level",
		position = 21,
		section = warningSection
	)
	default int lowHealthPercent()
	{
		return 35;
	}

	@ConfigItem(
		keyName = LOW_PRAYER,
		name = "Low prayer sound",
		description = "Play a soft warning sound when your prayer points drop below the number below while a prayer is on."
			+ " Off also stops its notification.",
		position = 22,
		section = warningSection
	)
	default boolean lowPrayerWarning()
	{
		return true;
	}

	@Range(min = 1, max = 99)
	@ConfigItem(
		keyName = "lowPrayerPoints",
		name = "Prayer below",
		description = "Warn when your prayer points are below this number",
		position = 23,
		section = warningSection
	)
	default int lowPrayerPoints()
	{
		return 15;
	}

	@ConfigItem(
		keyName = SUPERIOR,
		name = "Superior sound",
		description = "Play a sound when a superior Slayer monster appears. Off also stops its notification.",
		position = 23,
		section = warningSection
	)
	default boolean superiorSound()
	{
		return true;
	}

	@Range(max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "warningVolume",
		name = "Volume",
		description = "How loud the warning sound is",
		position = 24,
		section = warningSection
	)
	default int warningVolume()
	{
		return 60;
	}

	@Range(max = 120)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "warningRepeat",
		name = "Repeat every",
		description = "Play the warning again this often while you stay low. 0 plays it once.",
		position = 25,
		section = warningSection
	)
	default int warningRepeat()
	{
		return 10;
	}

	@ConfigItem(
		keyName = "warningOnlyOnTask",
		name = "Only on a Slayer task",
		description = "Only warn about health and prayer while you have a Slayer task",
		position = 26,
		section = warningSection
	)
	default boolean warningOnlyOnTask()
	{
		return false;
	}

	@ConfigItem(
		keyName = "warningNotification",
		name = "Also notify",
		description = "Also send a RuneLite notification (tray message, window flash) with the warning",
		position = 27,
		section = warningSection
	)
	default Notification warningNotification()
	{
		return Notification.OFF;
	}
}
