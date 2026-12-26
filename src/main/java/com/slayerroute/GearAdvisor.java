package com.slayerroute;

import com.google.gson.Gson;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.StatChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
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
	private static final Color MUST_BRING = GearPanel.ORANGE;
	private static final int OFFERS_PER_CALL = 120;
	private static final long OFFERS_KEEP_MS = 30 * 60_000L;
	/**
	 * Recoloured, locked and imbued versions. They fight like the item they are made from or can't be bought as they are.
	 */
	private static final Pattern COSMETIC = Pattern.compile("\\((or|g|t|i|ei|cr|bh|l|o|h\\d|deadman.*|beta|last man standing)\\)", Pattern.CASE_INSENSITIVE);

	/**
	 * Bounty Hunter and Gauntlet gear, which can't be used on slayer monsters
	 */
	private static final Pattern UNUSABLE = Pattern.compile("\\((bh|attuned|basic|perfected)\\)", Pattern.CASE_INSENSITIVE);
	/**
	 * Worn down Barrows gear, such as "Karil's crossbow 75", which is the same as the new one
	 */
	private static final Pattern WORN_DOWN = Pattern.compile(" (0|25|50|75|100)$");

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
	private Places places;
	/**
	 * The style whose outfit the panel shows, or null for the one with the most damage
	 */
	@Nullable
	private CombatStyle shownStyle;
	private List<UpgradeFinder.Offer> offers = List.of();
	private long offersMade;
	/**
	 * Item id to outline colour while the bank is open. Replaced as a whole, as the overlay reads it.
	 */
	@Getter
	private volatile Map<Integer, Color> bankMarks = Map.of();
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

	void startUp(GearPanel gearPanel, Places allPlaces)
	{
		panel = gearPanel;
		places = allPlaces;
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
			bankMarks = Map.of();
			offers = List.of();
			offersMade = 0;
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
		if (SlayerRouteConfig.GROUP.equals(event.getGroup()) && ("boosts".equals(event.getKey()) || "bankHighlight".equals(event.getKey())))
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
		configManager.setRSProfileConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.BANK_COINS, coins(bank));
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

	private static long coins(@Nullable ItemContainer container)
	{
		return container == null ? 0 : container.count(ItemID.COINS) + 1000L * container.count(ItemID.PLATINUM);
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
		final Map<CombatStyle, List<Supplies.Supply>> supplies = new EnumMap<>(CombatStyle.class);
		if (info != null)
		{
			final GearData.Profile profile = info.getVariants().isEmpty() ? info : info.getVariants().get(shownVariant);
			final List<String> names = owned.stream().map(this::name).collect(Collectors.toList());
			final String cannon = cannonPlace(info.getName());
			for (CombatStyle style : CombatStyle.values())
			{
				supplies.put(style, Supplies.of(profile, style, cannon, names));
			}
		}
		updateBankMarks(best, have);
		final Advice advice = new Advice(shownName(), info, preview != null, preview == null && task != null ? task.getRemaining() : 0,
			shownVariant, have, missing, saved == null ? 0 : saved, bestGear.isActive(), task != null, best,
			info != null && best == null, boosts, worn, supplies);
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

		final Map<String, Integer> levels = levels();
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

		final Map<Integer, Predicate<OwnedItem>> locked = locks(have, owned);
		final DpsCalc.Fighter fighter = fighter(levels);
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

	/**
	 * The task's must-bring items that are worn, such as earmuffs or a nose peg, keep their slot
	 */
	private static Map<Integer, Predicate<OwnedItem>> locks(List<GearData.Required> have, List<OwnedItem> owned)
	{
		final Map<Integer, Predicate<OwnedItem>> locked = new HashMap<>();
		for (GearData.Required need : have)
		{
			owned.stream()
				.filter(i -> need.matches(i.getId(), i.getName()))
				.findFirst()
				.ifPresent(i -> locked.put(i.getSlot(), o -> need.matches(o.getId(), o.getName())));
		}
		locked.remove(DpsCalc.WEAPON);
		return locked;
	}

	/**
	 * A place outside the Wilderness where the task can be done with a cannon
	 */
	@Nullable
	private String cannonPlace(String taskName)
	{
		if (places == null)
		{
			return null;
		}
		return places.getTasks().stream()
			.filter(t -> GearData.key(t.getName()).equals(GearData.key(taskName)))
			.flatMap(t -> t.getPlaces().stream())
			.filter(p -> "yes".equals(p.getCannon()) && !p.isWilderness())
			.map(Places.Place::getName)
			.findFirst()
			.orElse(null);
	}

	private void updateBankMarks(@Nullable Map<CombatStyle, DpsCalc.Result> best, List<GearData.Required> have)
	{
		if (!config.bankHighlight() || best == null)
		{
			bankMarks = Map.of();
			return;
		}
		final Map<Integer, Color> marks = new HashMap<>();
		for (int id : savedBank())
		{
			if (have.stream().anyMatch(need -> need.matches(id, name(id))))
			{
				marks.put(id, MUST_BRING);
			}
		}
		final DpsCalc.Result shown = shownStyle != null && best.containsKey(shownStyle) ? best.get(shownStyle)
			: best.values().stream().max(Comparator.comparingDouble(DpsCalc.Result::getDps)).orElse(null);
		if (shown != null)
		{
			shown.getGear().values().forEach(i -> marks.put(i.getId(), GearPanel.styleColor(shown.getStyle())));
		}
		bankMarks = marks;
	}

	/**
	 * The panel shows this style's outfit now. Can be called from any thread.
	 */
	void showStyle(@Nullable CombatStyle style)
	{
		clientThread.invoke(() ->
		{
			if (shownStyle != style)
			{
				shownStyle = style;
				update();
			}
		});
	}

	// ---------------------------------------------------------------- what to buy next

	/**
	 * Work out which items on the Grand Exchange would help the most, and show them in the panel. Can be called from
	 * any thread.
	 *
	 * @param usual names of tasks to compare over, or null for only the monster shown now
	 */
	void findUpgrades(@Nullable List<String> usual)
	{
		clientThread.invoke(() ->
		{
			final GearData.TaskInfo info = shownTask();
			if (client.getGameState() != GameState.LOGGED_IN || usual == null && info == null)
			{
				showUpgrades(usual != null, List.of(), Map.of());
				return;
			}
			if (!offers.isEmpty() && System.currentTimeMillis() - offersMade < OFFERS_KEEP_MS)
			{
				searchUpgrades(info, usual);
				return;
			}
			// Reading thousands of items at once would freeze the game for a moment, so a few are read each time
			final Iterator<Integer> ids = new ArrayList<>(items.ids()).iterator();
			final List<UpgradeFinder.Offer> made = new ArrayList<>();
			clientThread.invokeLater(() ->
			{
				for (int i = 0; i < OFFERS_PER_CALL && ids.hasNext(); i++)
				{
					final int id = ids.next();
					final long price = itemManager.getItemPrice(id);
					if (price > 0 && !COSMETIC.matcher(name(id)).find() && !WORN_DOWN.matcher(name(id)).find())
					{
						itemCache.computeIfAbsent(id, this::toOwned).ifPresent(item -> made.add(new UpgradeFinder.Offer(item, price)));
					}
				}
				if (ids.hasNext())
				{
					return false;
				}
				offers = made;
				offersMade = System.currentTimeMillis();
				searchUpgrades(shownTask(), usual);
				return true;
			});
		});
	}

	private void searchUpgrades(@Nullable GearData.TaskInfo info, @Nullable List<String> usual)
	{
		final Set<Integer> ids = new LinkedHashSet<>(savedBank());
		carried(ids, InventoryID.INV);
		carried(ids, InventoryID.WORN);
		final List<OwnedItem> owned = new ArrayList<>();
		ids.forEach(id -> itemCache.computeIfAbsent(id, this::toOwned).ifPresent(owned::add));

		final List<UpgradeFinder.Target> targets = new ArrayList<>();
		if (usual == null)
		{
			if (info != null)
			{
				targets.add(target(info, Math.min(variant, Math.max(info.getVariants().size() - 1, 0)), ids, owned));
			}
		}
		else
		{
			usual.stream().map(data::find).filter(Objects::nonNull).distinct().forEach(t -> targets.add(target(t, 0, ids, owned)));
		}

		final Map<String, Integer> levels = levels();
		final DpsCalc.Fighter fighter = fighter(levels);
		final long most = config.upgradeBudget() <= 0 ? Long.MAX_VALUE : config.upgradeBudget() * 1_000_000L;
		final List<UpgradeFinder.Offer> affordable = offers.stream().filter(o -> o.getPrice() <= most).collect(Collectors.toList());
		executor.execute(() ->
		{
			List<UpgradeFinder.Upgrade> found;
			try
			{
				found = UpgradeFinder.find(owned, affordable, levels, fighter, targets);
			}
			catch (RuntimeException e)
			{
				log.warn("Upgrade search failed", e);
				found = List.of();
			}
			final List<UpgradeFinder.Upgrade> result = found;
			clientThread.invokeLater(() ->
			{
				final Map<Integer, String> quests = new HashMap<>();
				result.forEach(u -> quests.put(u.getItem().getId(), missingQuest(u.getItem())));
				showUpgrades(usual != null, result, quests);
			});
		});
	}

	private void showUpgrades(boolean usual, List<UpgradeFinder.Upgrade> upgrades, Map<Integer, String> quests)
	{
		final Long bank = configManager.getRSProfileConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.BANK_COINS, Long.class);
		final long money = (bank == null ? 0 : bank) + coins(client.getItemContainer(InventoryID.INV));
		final GearPanel target = panel;
		if (target != null)
		{
			SwingUtilities.invokeLater(() -> target.showUpgrades(usual, upgrades, quests, money));
		}
	}

	private UpgradeFinder.Target target(GearData.TaskInfo info, int version, Set<Integer> ids, List<OwnedItem> owned)
	{
		final GearData.Variant chosen = info.getVariants().isEmpty() ? null : info.getVariants().get(version);
		final List<GearData.Required> missing = GearData.missing(info.getRequired(), ids, this::name);
		final List<GearData.Required> have = info.getRequired().stream().filter(r -> !missing.contains(r)).collect(Collectors.toList());
		return new UpgradeFinder.Target(chosen != null ? chosen : info, chosen != null ? chosen.getName() : info.getName(), locks(have, owned));
	}

	/**
	 * A quest the player still needs to wear it, or null
	 */
	@Nullable
	private String missingQuest(OwnedItem item)
	{
		final ItemData.Entry entry = items.find(item.getId(), item.getName());
		if (entry == null || entry.getQ() == null)
		{
			return null;
		}
		for (String name : entry.getQ())
		{
			try
			{
				final Quest quest = Quest.valueOf(name);
				if (quest.getState(client) != QuestState.FINISHED)
				{
					return quest.getName();
				}
			}
			catch (IllegalArgumentException e)
			{
				log.debug("Unknown quest {}", name);
			}
		}
		return null;
	}

	private Map<String, Integer> levels()
	{
		final Map<String, Integer> levels = new HashMap<>();
		for (Skill skill : Skill.values())
		{
			levels.put(skill.name(), client.getRealSkillLevel(skill));
		}
		return levels;
	}

	private DpsCalc.Fighter fighter(Map<String, Integer> levels)
	{
		return new DpsCalc.Fighter(levels.get("ATTACK"), levels.get("STRENGTH"), levels.get("RANGED"), levels.get("MAGIC"),
			levels.get("PRAYER"), config.boosts());
	}

	/**
	 * Whether a monster with this name counts for the task
	 */
	boolean isTarget(SlayerTask task, String monster)
	{
		return data != null && data.isTarget(task.getName(), monster);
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
		if (entry != null && entry.isX() || UNUSABLE.matcher(name).find())
		{
			return Optional.empty();
		}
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
