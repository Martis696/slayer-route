package com.slayerroute;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(SlayerRouteConfig.GROUP)
public interface SlayerRouteConfig extends Config
{
	String GROUP = "slayer-route";
	String PLACE_KEY = "place_";

	@ConfigItem(
		keyName = "routeOnNewTask",
		name = "Route on new task",
		description = "Show the way when you get a task",
		position = 1
	)
	default boolean routeOnNewTask()
	{
		return true;
	}

	@ConfigItem(
		keyName = "routeOnCheck",
		name = "Route on Check",
		description = "Show the way when you check your Slayer helmet, gem or ring",
		position = 2
	)
	default boolean routeOnCheck()
	{
		return true;
	}

	@ConfigItem(
		keyName = "routeOnFinish",
		name = "Route to master when done",
		description = "Show the way to your Slayer master when you finish a task",
		position = 3
	)
	default boolean routeOnFinish()
	{
		return true;
	}

	@ConfigItem(
		keyName = "master",
		name = "Slayer master",
		description = "Which master to go to for a new task",
		position = 4
	)
	default MasterChoice master()
	{
		return MasterChoice.LAST_USED;
	}

	@ConfigItem(
		keyName = "closestPlace",
		name = "Closest place",
		description = "Go to whichever place is quickest to reach, not the recommended one. A place you picked still comes first.",
		position = 5
	)
	default boolean closestPlace()
	{
		return false;
	}

	@ConfigItem(
		keyName = "allowWilderness",
		name = "Suggest the Wilderness",
		description = "Allow Wilderness places for tasks that can be done elsewhere",
		position = 6
	)
	default boolean allowWilderness()
	{
		return false;
	}

	@ConfigItem(
		keyName = "showOverlay",
		name = "Show overlay",
		description = "Show where you are going on screen until you arrive",
		position = 7
	)
	default boolean showOverlay()
	{
		return true;
	}
}
