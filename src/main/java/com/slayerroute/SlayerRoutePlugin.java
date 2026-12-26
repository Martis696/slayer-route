package com.slayerroute;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Marti's Slayer Route",
	description = "Routes you to your Slayer task and master, shows prayers, weaknesses, the best gear you own"
		+ " and what to buy next, and warns you on low health, low prayer and superiors. Needs the Shortest Path plugin to draw the route.",
	tags = {"slayer", "task", "route", "path", "map", "master", "gear", "prayer", "bank", "boss", "warning", "afk", "superior",
		"mortimer"}
)
public class SlayerRoutePlugin extends Plugin
{
	private static final Pattern TASK_ITEM = Pattern.compile(".*(slayer helm|enchanted gem|eternal gem|slayer ring).*", Pattern.CASE_INSENSITIVE);
	private static final String CHECK = "Check";

	/**
	 * Varbits and quest states arrive over the first ticks after login
	 */
	private static final int LOGIN_SETTLE_TICKS = 3;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private SlayerRouteConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private WorldMapPointManager worldMapPointManager;

	@Inject
	private SlayerRouteOverlay overlay;

	@Inject
	private TaskReader taskReader;

	@Inject
	private ShortestPathLink shortestPath;

	@Inject
	private Gson gson;

	@Inject
	private EventBus eventBus;

	@Inject
	private GearAdvisor gearAdvisor;

	@Inject
	private LowStatWarning lowStatWarning;

	@Inject
	private ItemManager itemManager;

	@Inject
	private TaskTracker taskTracker;

	@Inject
	private BankOverlay bankOverlay;

	// Everything below is only touched on the client thread, apart from the panel's own contents
	private final TaskWatcher watcher = new TaskWatcher();
	private final List<WorldMapPoint> mapPoints = new ArrayList<>();
	private Places places;
	@Getter(AccessLevel.PACKAGE)
	@Nullable
	private Route route;
	/**
	 * Whether the route goes to the task's monsters, and not to a Slayer master
	 */
	private boolean toTask;
	private int ticksSinceLogin;
	private BufferedImage icon;

	private SlayerRoutePanel panel;
	private NavigationButton navButton;

	@Provides
	SlayerRouteConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(SlayerRouteConfig.class);
	}

	@Override
	protected void startUp()
	{
		places = Places.load(gson);
		icon = ImageUtil.loadImageResource(SlayerRoutePlugin.class, "icon.png");
		panel = new SlayerRoutePanel(this, gearAdvisor.createPanel(), TaskAdvice.load(gson), itemManager);
		navButton = NavigationButton.builder()
			.tooltip("Marti's Slayer Route")
			.icon(icon)
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
		overlayManager.add(overlay);
		overlayManager.add(bankOverlay);
		updateShortestPathNotice();
		updateSounds();
		gearAdvisor.startUp(panel.getGear(), places);
		taskTracker.startUp(panel.getTasks());
		eventBus.register(gearAdvisor);
		eventBus.register(lowStatWarning);
		eventBus.register(taskTracker);
	}

	@Override
	protected void shutDown()
	{
		eventBus.unregister(taskTracker);
		eventBus.unregister(lowStatWarning);
		eventBus.unregister(gearAdvisor);
		gearAdvisor.shutDown();
		taskTracker.shutDown();
		overlayManager.remove(bankOverlay);
		overlayManager.remove(overlay);
		clientToolbar.removeNavigation(navButton);
		navButton = null;
		panel = null;
		clientThread.invoke(() ->
		{
			stopRoute();
			watcher.reset();
			ticksSinceLogin = 0;
			lowStatWarning.reset();
			taskTracker.reset();
		});
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			ticksSinceLogin = 0;
			watcher.reset();
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (++ticksSinceLogin < LOGIN_SETTLE_TICKS)
		{
			return;
		}

		final SlayerTask before = watcher.getTask();
		final TaskWatcher.Change change = watcher.update(taskReader.read());
		final SlayerTask now = watcher.getTask();
		if (ticksSinceLogin == LOGIN_SETTLE_TICKS || (now == null ? before != null : !now.equals(before)))
		{
			updatePanel();
		}

		if (change == TaskWatcher.Change.STARTED && config.routeOnNewTask())
		{
			routeToTask();
		}
		else if (change == TaskWatcher.Change.FINISHED && config.routeOnFinish())
		{
			routeToMaster();
		}

		// A kill that counted, in case the hit wasn't recognised by the monster's name
		if (change == TaskWatcher.Change.NONE && now != null && before != null && now.getRemaining() < before.getRemaining())
		{
			stopAtMonster();
		}

		final Player player = client.getLocalPlayer();
		if (route != null && player != null && route.hasArrived(WorldPoint.fromLocalInstance(client, player.getLocalLocation())))
		{
			// Shortest Path removes its own line on arrival
			clearRoute();
		}
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		final SlayerTask task = watcher.getTask();
		if (route == null || !toTask || task == null || !event.getHitsplat().isMine() || !(event.getActor() instanceof NPC))
		{
			return;
		}
		// These tasks only count in one area, so a hit elsewhere says nothing; a counted kill does
		if (task.getAreaName() != null || task.getMasterId() == SlayerMaster.KRYSTILIA.getId())
		{
			return;
		}
		final String name = event.getActor().getName();
		if (name != null && gearAdvisor.isTarget(task, Text.removeTags(name)))
		{
			stopAtMonster();
		}
	}

	/**
	 * The player has found the monsters, so the route is no longer needed
	 */
	private void stopAtMonster()
	{
		if (toTask && config.stopOnAttack())
		{
			stopRoute();
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (config.routeOnCheck() && CHECK.equals(event.getMenuOption())
			&& TASK_ITEM.matcher(Text.removeTags(event.getMenuTarget())).matches())
		{
			clientThread.invokeLater(() ->
			{
				if (watcher.getTask() == null)
				{
					routeToMaster();
				}
				else
				{
					routeToTask();
				}
			});
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (SlayerRouteConfig.GROUP.equals(event.getGroup()))
		{
			clientThread.invoke(this::updatePanel);
			updateSounds();
		}
	}

	/**
	 * Show in the panel which warning sounds are on
	 */
	private void updateSounds()
	{
		final SlayerRoutePanel target = panel;
		if (target != null)
		{
			final boolean health = config.lowHealthWarning();
			final boolean prayer = config.lowPrayerWarning();
			final boolean superior = config.superiorSound();
			SwingUtilities.invokeLater(() -> target.setSounds(health, prayer, superior));
		}
	}

	/**
	 * Can be called from any thread.
	 */
	void toggleHealthSound()
	{
		configManager.setConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.LOW_HEALTH, !config.lowHealthWarning());
	}

	/**
	 * Can be called from any thread.
	 */
	void toggleSuperiorSound()
	{
		configManager.setConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.SUPERIOR, !config.superiorSound());
	}

	/**
	 * Can be called from any thread.
	 */
	void togglePrayerSound()
	{
		configManager.setConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.LOW_PRAYER, !config.lowPrayerWarning());
	}

	@Subscribe
	public void onPluginChanged(PluginChanged event)
	{
		updateShortestPathNotice();
	}

	private void updateShortestPathNotice()
	{
		final SlayerRoutePanel target = panel;
		if (target != null)
		{
			final boolean active = shortestPath.isActive();
			SwingUtilities.invokeLater(() -> target.setShortestPathMissing(!active));
		}
	}

	/**
	 * Can be called from any thread.
	 */
	void routeToTask()
	{
		clientThread.invoke(() ->
		{
			final SlayerTask task = watcher.getTask();
			if (task == null || client.getGameState() != GameState.LOGGED_IN)
			{
				return;
			}

			toTask = true;
			final String title = task.getRemaining() + " x " + task.getName();
			final List<Choice> choices = getChoices(task);
			final Choice chosen = choose(task, choices);
			if (chosen == null)
			{
				final String where = task.getAreaName() == null ? "Unknown" : task.getAreaName();
				start(new Route(title, where, List.of(), null, "There is no checked route for this task yet"));
				return;
			}

			final Places.Place place = chosen.getPlace();
			if (config.closestPlace() && !place.getKey().equals(getPick(task)))
			{
				final List<Places.Place> open = choices.stream()
					.filter(Choice::isOpen)
					.map(Choice::getPlace)
					.filter(p -> !p.isWilderness() || place.isWilderness() || config.allowWilderness())
					.collect(Collectors.toList());
				if (open.size() > 1)
				{
					final List<WorldPoint> points = open.stream().flatMap(p -> p.getWorldPoints().stream()).collect(Collectors.toList());
					final boolean wilderness = open.stream().anyMatch(Places.Place::isWilderness);
					start(new Route(title, "closest of " + open.size() + " places", points, null,
						wilderness ? "This may lead into the Wilderness" : null));
					return;
				}
			}

			String warning = null;
			if (!chosen.isOpen())
			{
				warning = "Needs " + String.join(", ", chosen.getMissing());
			}
			else if (place.isWilderness())
			{
				warning = "This is in the Wilderness";
			}
			start(new Route(title, place.getName() + (place.isInside() ? "" : " (entrance)"), place.getWorldPoints(), place.getUsual(), warning));
		});
	}

	/**
	 * Can be called from any thread.
	 */
	void routeToMaster()
	{
		clientThread.invoke(() ->
		{
			if (client.getGameState() != GameState.LOGGED_IN)
			{
				return;
			}
			toTask = false;
			final SlayerMaster master = config.master().resolve(client.getVarbitValue(VarbitID.SLAYER_MASTER));
			if (master == null)
			{
				start(new Route("Get a Slayer task", "Unknown", List.of(), null, "Choose a Slayer master in the plugin settings"));
				return;
			}
			start(new Route("Get a Slayer task", master.getDisplayName(), List.of(master.getLocation()), null, null));
		});
	}

	/**
	 * Remember a place for the current task and go there. Can be called from any thread.
	 */
	void pick(Places.Place place)
	{
		clientThread.invoke(() ->
		{
			final SlayerTask task = watcher.getTask();
			if (task != null)
			{
				configManager.setConfiguration(SlayerRouteConfig.GROUP, pickKey(task), place.getKey());
				routeToTask();
			}
		});
	}

	/**
	 * Remove the route. Can be called from any thread.
	 */
	void stop()
	{
		clientThread.invoke(this::stopRoute);
	}

	private void stopRoute()
	{
		// Without a route of our own, a path on the map is one the player set themselves
		if (route != null)
		{
			clearRoute();
			shortestPath.clear();
		}
	}

	private void start(Route newRoute)
	{
		stopRoute();
		if (newRoute.getPoints().isEmpty())
		{
			route = newRoute;
			return;
		}

		for (WorldPoint point : newRoute.getPoints())
		{
			final WorldMapPoint mapPoint = new WorldMapPoint(point, icon);
			mapPoint.setName(newRoute.getDestination());
			mapPoint.setTooltip(newRoute.getTitle());
			mapPoint.setJumpOnClick(true);
			worldMapPointManager.add(mapPoint);
			mapPoints.add(mapPoint);
		}

		if (shortestPath.isActive())
		{
			route = newRoute;
			shortestPath.show(newRoute.getPoints());
		}
		else
		{
			route = new Route(newRoute.getTitle(), newRoute.getDestination(), newRoute.getPoints(), newRoute.getUsual(),
				"Install and turn on the Shortest Path plugin to see the route");
		}
	}

	private void clearRoute()
	{
		route = null;
		mapPoints.forEach(worldMapPointManager::remove);
		mapPoints.clear();
	}

	private List<Choice> getChoices(SlayerTask task)
	{
		return Choice.of(places.forTask(task), this::getMissing);
	}

	@Nullable
	private Choice choose(SlayerTask task, List<Choice> choices)
	{
		return Choice.best(choices, getPick(task), config.allowWilderness());
	}

	@Nullable
	private String getPick(SlayerTask task)
	{
		return configManager.getConfiguration(SlayerRouteConfig.GROUP, pickKey(task));
	}

	private static String pickKey(SlayerTask task)
	{
		// Krystilia's places differ from everyone else's, so her picks are kept apart
		final boolean krystilia = task.getMasterId() == SlayerMaster.KRYSTILIA.getId();
		return SlayerRouteConfig.PLACE_KEY + (krystilia ? "wilderness_" : "") + task.getTargetId();
	}

	private List<String> getMissing(Places.Place place)
	{
		final List<String> missing = new ArrayList<>();
		for (String name : place.getFinished())
		{
			final Quest quest = getQuest(name);
			if (quest != null && quest.getState(client) != QuestState.FINISHED)
			{
				missing.add(quest.getName());
			}
		}
		for (String name : place.getStarted())
		{
			final Quest quest = getQuest(name);
			if (quest != null && quest.getState(client) == QuestState.NOT_STARTED)
			{
				missing.add(quest.getName() + " started");
			}
		}
		for (Map.Entry<String, Integer> entry : place.getSkills().entrySet())
		{
			final Skill skill = Skill.valueOf(entry.getKey());
			if (client.getRealSkillLevel(skill) < entry.getValue())
			{
				missing.add(entry.getValue() + " " + skill.getName());
			}
		}
		return missing;
	}

	@Nullable
	private static Quest getQuest(String name)
	{
		try
		{
			return Quest.valueOf(name);
		}
		catch (IllegalArgumentException e)
		{
			log.debug("Unknown quest {}", name);
			return null;
		}
	}

	private void updatePanel()
	{
		final SlayerRoutePanel target = panel;
		if (target == null || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		final SlayerTask task = watcher.getTask();
		final List<Choice> choices = task == null ? List.of() : getChoices(task);
		final Choice chosen = task == null ? null : choose(task, choices);
		SwingUtilities.invokeLater(() -> target.show(task, choices, chosen));
	}
}
