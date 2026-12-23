package com.slayerroute;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.StatChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;
import net.runelite.client.game.SpriteManager;

/**
 * The gear half of the plugin: reads the task, bank and gear, and fills the Gear tab. Registered on the event bus
 * by {@link SlayerRoutePlugin} while the plugin is on.
 */
@Slf4j
@Singleton
public class GearAdvisor
{
	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private SlayerRouteConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ItemManager itemManager;

	@Inject
	private SpriteManager spriteManager;

	@Inject
	private TaskReader taskReader;

	@Inject
	private BestGearLink bestGear;

	@Inject
	private Gson gson;

	@Inject
	private ScheduledExecutorService executor;

	// Only touched on the client thread
	private final Map<Integer, String> nameCache = new HashMap<>();
	private final Map<Integer, Optional<OwnedItem>> itemCache = new HashMap<>();
	private ItemData items;
	@Nullable
	private String gearKey;
	@Nullable
	private String pendingKey;
	private Map<CombatStyle, DpsCalc.Result> gear = Map.of();
	private final TaskWatcher watcher = new TaskWatcher();
	private GearData data;
	@Nullable
	private SlayerTask task;
	@Nullable
	private String preview;
	private int variant;

	@Nullable
	private volatile GearPanel panel;

	/**
	 * Makes the Gear tab. Call once, on the Swing thread.
	 */
	GearPanel createPanel()
	{
		if (data == null)
		{
			data = GearData.load(gson);
			items = ItemData.load(gson);
		}
		return new GearPanel(this, data, itemManager, spriteManager);
	}

	void startUp(GearPanel gearPanel)
	{
		panel = gearPanel;
		clientThread.invokeLater(this::update);
	}

	void shutDown()
	{
		panel = null;
		clientThread.invoke(() ->
		{
			task = null;
			preview = null;
			variant = 0;
			watcher.reset();
			nameCache.clear();
			itemCache.clear();
			gearKey = null;
			pendingKey = null;
			gear = Map.of();
		});
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		final GameState state = event.getGameState();
		if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING)
		{
			watcher.reset();
		}
		else if (state == GameState.LOGGED_IN)
		{
			// The saved bank belongs to the account that logged in
			update();
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		final SlayerTask current = taskReader.read();
		final TaskWatcher.Change change = watcher.update(current);
		final boolean sameTask = current != null && task != null && current.getName().equals(task.getName());
		final boolean changed = !Objects.equals(current, task);
		task = current;
		if (!sameTask && changed && preview == null)
		{
			variant = 0;
		}
		if (change == TaskWatcher.Change.STARTED && current != null)
		{
			preview = null;
			variant = 0;
			if (config.gearOnNewTask())
			{
				findBestGear();
			}
		}
		if (changed)
		{
			update();
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		final int id = event.getContainerId();
		if (id == InventoryID.BANK)
		{
			saveBank(event.getItemContainer());
			update();
		}
		else if (id == InventoryID.INV || id == InventoryID.WORN)
		{
			update();
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (SlayerRouteConfig.GROUP.equals(event.getGroup()) && "boosts".equals(event.getKey()))
		{
			clientThread.invoke(this::update);
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		// Only real level ups change what the gear finder can use
		if (gearKey != null && event.getLevel() != 0)
		{
			update();
		}
	}

	@Subscribe
	public void onPluginChanged(PluginChanged event)
	{
		clientThread.invoke(this::update);
	}

	/**
	 * Look up another task than the current one, or the current one again with null. Can be called from any
	 * thread.
	 */
	void lookUp(@Nullable String taskName, int version)
	{
		clientThread.invoke(() ->
		{
			preview = taskName;
			variant = Math.max(version, 0);
			update();
		});
	}

	/**
	 * Can be called from any thread.
	 */
	void selectVariant(int index)
	{
		clientThread.invoke(() ->
		{
			variant = index;
			update();
		});
	}

	/**
	 * Ask Best Gear Setup for the chosen version. Can be called from any thread.
	 */
	void findBestGear()
	{
		clientThread.invoke(() ->
		{
			final GearData.TaskInfo info = shownTask();
			if (info != null && !info.getVariants().isEmpty() && bestGear.isActive())
			{
				bestGear.lookup(info.getVariants().get(Math.min(variant, info.getVariants().size() - 1)));
			}
		});
	}

	@Nullable
	private String shownName()
	{
		return preview != null ? preview : task == null ? null : task.getName();
	}

	@Nullable
	private GearData.TaskInfo shownTask()
	{
		final String name = shownName();
		return name == null ? null : data.find(name);
	}

	private void saveBank(ItemContainer bank)
	{
		final Set<Integer> ids = new LinkedHashSet<>();
		for (Item item : bank.getItems())
		{
			if (item.getId() <= 0 || item.getQuantity() <= 0)
			{
				continue;
			}
			final ItemComposition composition = itemManager.getItemComposition(item.getId());
			if (composition.getPlaceholderTemplateId() != -1)
			{
				continue;
			}
			ids.add(itemManager.canonicalize(item.getId()));
		}
		configManager.setRSProfileConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.BANK,
			ids.stream().map(String::valueOf).collect(Collectors.joining(",")));
		configManager.setRSProfileConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.BANK_SAVED, System.currentTimeMillis());
	}

	private List<Integer> savedBank()
	{
		final String saved = configManager.getRSProfileConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.BANK);
		if (saved == null || saved.isEmpty())
		{
			return List.of();
		}
		final List<Integer> ids = new ArrayList<>();
		for (String part : saved.split(","))
		{
			try
			{
				ids.add(Integer.parseInt(part.trim()));
			}
			catch (NumberFormatException e)
			{
				log.debug("Bad saved bank entry {}", part);
			}
		}
		return ids;
	}

	private void carried(Collection<Integer> into, int containerId)
	{
		final ItemContainer container = client.getItemContainer(containerId);
		if (container == null)
		{
			return;
		}
		Arrays.stream(container.getItems())
			.filter(i -> i.getId() > 0 && i.getQuantity() > 0)
			.forEach(i -> into.add(itemManager.canonicalize(i.getId())));
	}

	private String name(int id)
	{
		return nameCache.computeIfAbsent(id, i -> itemManager.getItemComposition(i).getName());
	}

	private void update()
	{
		final GearPanel target = panel;
		if (target == null || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		final GearData.TaskInfo info = shownTask();
		final List<GearData.Required> required = info == null ? List.of() : info.getRequired();
		final Set<Integer> owned = new LinkedHashSet<>(savedBank());
		carried(owned, InventoryID.INV);
		final Set<Integer> worn = new LinkedHashSet<>();
		carried(worn, InventoryID.WORN);
		owned.addAll(worn);
		final List<GearData.Required> missing = GearData.missing(required, owned, this::name);
		final List<GearData.Required> have = required.stream().filter(r -> !missing.contains(r)).collect(Collectors.toList());
		final int shownVariant = info == null || info.getVariants().isEmpty() ? 0 : Math.min(variant, info.getVariants().size() - 1);

		final Long saved = configManager.getRSProfileConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.BANK_SAVED, Long.class);
		final Boosts boosts = config.boosts();
		final Map<CombatStyle, DpsCalc.Result> best = info == null ? Map.of() : bestGear(info, shownVariant, owned, have, boosts);
		final Advice advice = new Advice(shownName(), info, preview != null, preview == null && task != null ? task.getRemaining() : 0,
			shownVariant, have, missing, saved == null ? 0 : saved, bestGear.isActive(), task != null, best,
			info != null && best == null, boosts, worn);
		SwingUtilities.invokeLater(() -> target.show(advice));
	}

	/**
	 * The best outfit for each style against the shown version. The search runs in the background when something it
	 * uses changed; until it is done this returns null and the panel says it is working.
	 */
	@Nullable
	private Map<CombatStyle, DpsCalc.Result> bestGear(GearData.TaskInfo info, int shownVariant, Set<Integer> ownedIds,
		List<GearData.Required> have, Boosts boosts)
	{
		final GearData.Variant version = info.getVariants().isEmpty() ? null : info.getVariants().get(shownVariant);
		final GearData.Profile target = version != null ? version : info;
		final String targetName = version != null ? version.getName() : info.getName();

		final Map<String, Integer> levels = new HashMap<>();
		for (Skill skill : Skill.values())
		{
			levels.put(skill.name(), client.getRealSkillLevel(skill));
		}
		final List<OwnedItem> owned = new ArrayList<>();
		for (int id : ownedIds)
		{
			itemCache.computeIfAbsent(id, this::toOwned).ifPresent(owned::add);
		}
		// Only wearable items matter, so eating food or picking up loot doesn't start a new search
		final String key = info.getName() + "|" + shownVariant + "|" + boosts + "|" + levels + "|"
			+ owned.stream().map(i -> String.valueOf(i.getId())).collect(Collectors.joining(",")) + "|" + have.size();
		if (key.equals(gearKey))
		{
			return gear;
		}
		if (key.equals(pendingKey))
		{
			return null;
		}

		// The task's must-bring items that are worn, such as earmuffs or a nose peg, keep their slot
		final Map<Integer, Predicate<OwnedItem>> locked = new HashMap<>();
		for (GearData.Required need : have)
		{
			owned.stream()
				.filter(i -> need.matches(i.getId(), i.getName()))
				.findFirst()
				.ifPresent(i -> locked.put(i.getSlot(), o -> need.matches(o.getId(), o.getName())));
		}
		locked.remove(DpsCalc.WEAPON);

		final DpsCalc.Fighter fighter = new DpsCalc.Fighter(levels.get("ATTACK"), levels.get("STRENGTH"), levels.get("RANGED"),
			levels.get("MAGIC"), levels.get("PRAYER"), boosts);
		pendingKey = key;
		executor.execute(() ->
		{
			Map<CombatStyle, DpsCalc.Result> found;
			try
			{
				found = GearFinder.find(owned, levels, fighter, target, targetName, locked);
			}
			catch (RuntimeException e)
			{
				log.warn("Gear search failed for {}", targetName, e);
				found = Map.of();
			}
			final Map<CombatStyle, DpsCalc.Result> result = found;
			clientThread.invokeLater(() ->
			{
				// A newer search may have started while this one ran
				if (key.equals(pendingKey))
				{
					gear = result;
					gearKey = key;
					pendingKey = null;
					update();
				}
			});
		});
		return null;
	}

	private Optional<OwnedItem> toOwned(int id)
	{
		final ItemStats stats = itemManager.getItemStats(id);
		if (stats == null || !stats.isEquipable() || stats.getEquipment() == null)
		{
			return Optional.empty();
		}
		final ItemEquipmentStats e = stats.getEquipment();
		final String name = name(id);
		final ItemData.Entry entry = items.find(id, name);
		return Optional.of(OwnedItem.builder()
			.id(id)
			.name(name)
			.slot(e.getSlot())
			.twoHanded(e.isTwoHanded())
			.astab(e.getAstab())
			.aslash(e.getAslash())
			.acrush(e.getAcrush())
			.amagic(e.getAmagic())
			.arange(e.getArange())
			.str(e.getStr())
			.rstr(e.getRstr())
			.mdmg(e.getMdmg())
			.prayer(e.getPrayer())
			.defence(e.getDstab() + e.getDslash() + e.getDcrush() + e.getDmagic() + e.getDrange())
			.speed(e.getAspeed())
			.category(entry == null ? null : entry.getC())
			.requirements(entry == null || entry.getR() == null ? Map.of() : entry.getR())
			.build());
	}
}
