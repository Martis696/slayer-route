package com.slayerroute;

import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.plugins.PluginManager;

/**
 * Asks the Best Gear Setup plugin to find the best gear the player owns for a monster.
 *
 * @see <a href="https://github.com/aknaus1/best-gear-setup">Best Gear Setup</a>
 */
class BestGearLink
{
	private static final String NAMESPACE = "bestgearsetup";
	private static final String PLUGIN_NAME = "Best Gear Setup";

	private final EventBus eventBus;
	private final PluginManager pluginManager;

	@Inject
	private BestGearLink(EventBus eventBus, PluginManager pluginManager)
	{
		this.eventBus = eventBus;
		this.pluginManager = pluginManager;
	}

	boolean isActive()
	{
		return pluginManager.getPlugins().stream()
			.anyMatch(plugin -> PLUGIN_NAME.equals(plugin.getName()) && pluginManager.isPluginActive(plugin));
	}

	/**
	 * Open Best Gear Setup's panel and search this monster. Must be called on the client thread.
	 */
	void lookup(GearData.Variant variant)
	{
		final Map<String, Object> data = new HashMap<>();
		data.put("npc", variant.getId());
		data.put("name", variant.getName());
		if (!variant.getLevels().isEmpty())
		{
			data.put("level", variant.getLevels().get(0));
		}
		eventBus.post(new PluginMessage(NAMESPACE, "lookup", data));
	}
}
