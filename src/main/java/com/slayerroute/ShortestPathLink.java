package com.slayerroute;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.plugins.PluginManager;

/**
 * Asks the Shortest Path plugin to find and draw routes.
 *
 * @see <a href="https://github.com/Skretzo/shortest-path/blob/master/docs/Cross-plugin-communication.md">its messages</a>
 */
class ShortestPathLink
{
	private static final String NAMESPACE = "shortestpath";
	private static final String PLUGIN_NAME = "Shortest Path";

	private final EventBus eventBus;
	private final PluginManager pluginManager;

	@Inject
	private ShortestPathLink(EventBus eventBus, PluginManager pluginManager)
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
	 * Show the quickest route to whichever point is cheapest to reach.
	 */
	void show(List<WorldPoint> points)
	{
		final Map<String, Object> data = new HashMap<>();
		data.put("target", new HashSet<>(points));
		eventBus.post(new PluginMessage(NAMESPACE, "path", data));
	}

	void clear()
	{
		eventBus.post(new PluginMessage(NAMESPACE, "clear"));
	}
}
