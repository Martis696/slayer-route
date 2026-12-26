package com.slayerroute;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.components.IconTextField;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.LinkBrowser;

/**
 * The Gear tab: prayers, weaknesses, must-bring items and the best gear you own. Must only be used on the Swing
 * thread.
 */
class GearPanel extends JPanel
{
	private static final int TEXT_WIDTH = 112;
	private static final int RESULTS = 8;
	private static final String VERSIONS = "Versions";
	private static final String PRAYER = "Prayer";
	private static final String WEAKNESS = "Weakness";
	private static final String MUST_BRING = "Must bring";
	private static final String ITEM_NAMES = "Item list";
	private static final String SUPPLIES = "Pack your bag";
	private static final String UPGRADES = "What should I buy next?";
	private static final int UPGRADES_SHOWN = 6;
	/**
	 * Common tasks, to compare over until the player has done a few
	 */
	private static final List<String> COMMON = List.of("Abyssal demons", "Black demons", "Bloodveld", "Blue dragons", "Dagannoth", "Dust devils",
		"Gargoyles", "Hellhounds", "Kalphite", "Nechryael");
	private static final String ABOUT = "About these numbers";
	static final Color CARD = Look.BOX;
	static final Color HOVER = new Color(54, 48, 40);
	private static final Color SELECTED = new Color(58, 47, 34);
	static final Color ORANGE = Look.ACCENT;
	static final Color GOOD = Look.GOOD;
	static final Color BAD = Look.BAD;
	private static final Color BOSS = new Color(229, 105, 94);
	static final Color MELEE = new Color(205, 75, 60);
	static final Color RANGED = new Color(85, 175, 80);
	static final Color MAGIC = new Color(95, 155, 235);
	static final Color CHIP = new Color(62, 54, 43);
	private static final String WIKI = "https://oldschool.runescape.wiki/w/Special:Search?search=";

	private final GearAdvisor plugin;
	private final GearData data;
	private final ItemManager itemManager;
	private final SpriteManager spriteManager;
	private final IconTextField search = new IconTextField();
	private final JPanel results = column();
	private final JPanel content = column();
	@javax.annotation.Nullable
	private CombatStyle shownStyle;
	@javax.annotation.Nullable
	private String styleFor;
	@javax.annotation.Nullable
	private Advice lastAdvice;
	private java.util.function.Supplier<List<String>> usualTasks = List::of;
	/**
	 * Whether the upgrades are for the player's usual tasks, and what the shown or awaited ones are for
	 */
	private boolean upgradesForUsual;
	@javax.annotation.Nullable
	private String upgradesFor;
	@javax.annotation.Nullable
	private List<UpgradeFinder.Upgrade> upgrades;
	private Map<Integer, String> upgradeQuests = Map.of();
	private long money;
	/**
	 * Names of the folded sections that are open
	 */
	private final Set<String> open = new HashSet<>();

	GearPanel(GearAdvisor plugin, GearData data, ItemManager itemManager, SpriteManager spriteManager)
	{
		this.plugin = plugin;
		this.data = data;
		this.itemManager = itemManager;
		this.spriteManager = spriteManager;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(Look.PAPER);
		setAlignmentX(Component.LEFT_ALIGNMENT);

		search.setIcon(IconTextField.Icon.SEARCH);
		search.setBackground(CARD);
		search.setHoverBackgroundColor(HOVER);
		search.setToolTipText("Search any task, monster or boss");
		search.setPreferredSize(new Dimension(100, 28));
		search.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				showResults();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				showResults();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				showResults();
			}
		});
		search.addClearListener(this::showResults);
		add(fullWidth(search));
		add(left(results));
		add(Box.createVerticalStrut(8));
		add(left(content));
		content.add(text("Log in to see advice for your task.", Look.INK));
	}

	private void showResults()
	{
		results.removeAll();
		final List<GearData.Match> matches = data.search(search.getText(), RESULTS);
		if (!search.getText().trim().isEmpty())
		{
			results.add(Box.createVerticalStrut(4));
			if (matches.isEmpty())
			{
				results.add(text("Nothing found.", Look.INK));
			}
		}
		for (GearData.Match match : matches)
		{
			final JPanel line = new JPanel(new BorderLayout(6, 0));
			line.setOpaque(false);
			final GearData.Variant variant = match.getVariant() >= 0 ? match.getTask().getVariants().get(match.getVariant()) : null;
			line.add(text(match.label(), Look.TITLE, 95), BorderLayout.CENTER);
			if (variant != null && variant.isBoss())
			{
				line.add(new Pill("Boss", BOSS), BorderLayout.EAST);
			}
			results.add(clickable(line, CARD, () ->
			{
				search.setText("");
				plugin.lookUp(match.getTask().getName(), match.getVariant());
			}));
			results.add(Box.createVerticalStrut(2));
		}
		results.revalidate();
		results.repaint();
	}

	void show(Advice advice)
	{
		// The inventory changes all the time in a fight; only redraw when something shown here did
		if (!advice.equals(lastAdvice))
		{
			lastAdvice = advice;
			render();
		}
	}

	private void render()
	{
		final Advice advice = lastAdvice;
		if (advice == null)
		{
			return;
		}
		content.removeAll();
		final GearData.TaskInfo info = advice.getInfo();
		if (advice.getTaskName() == null)
		{
			content.add(text("No Slayer task. Search above to look up any task, monster or boss.", Look.INK));
		}
		else if (info == null)
		{
			addTarget(advice, advice.getTaskName(), null);
			content.add(Box.createVerticalStrut(6));
			content.add(text("No advice for this task yet.", Look.INK));
		}
		else
		{
			addTask(advice, info);
		}
		content.revalidate();
		content.repaint();
	}

	/**
	 * What to fight and what it is weak to
	 */
	private void addTarget(Advice advice, String who, @javax.annotation.Nullable GearData.Profile profile)
	{
		final int versions = advice.getInfo() == null ? 0 : advice.getInfo().getVariants().size();
		content.add(Look.title(who));
		content.add(Box.createVerticalStrut(2));
		final JLabel state = plain(advice.isPreview() ? "Looking it up" : advice.getRemaining() > 0 ? advice.getRemaining() + " left" : "Your task",
			advice.isPreview() ? Look.BLUE : Look.INK);
		if (versions > 1)
		{
			final JPanel line = clickable(Look.line(state, plain(versions + " versions " + (open.contains(VERSIONS) ? "-" : "+"), ORANGE)),
				Look.PAPER, () -> toggle(VERSIONS));
			line.setBorder(new EmptyBorder(1, 0, 1, 2));
			line.setToolTipText("Click to pick another version or boss");
			content.add(fullWidth(line));
		}
		else
		{
			content.add(left(state));
		}
		if (profile != null)
		{
			content.add(left(plain((profile.isDragonfire() ? "Dragonfire! " : "") + "Weak to " + profile.weakestMelee()
				+ (profile.getElement() == null ? "" : ", " + profile.getElement() + (profile.isDragonfire() ? "" : " spells")),
				profile.isDragonfire() ? Look.WARN : Look.INK)));
		}
	}

	private void toggle(String section)
	{
		if (!open.remove(section))
		{
			open.add(section);
		}
		render();
	}

	private void addTask(Advice advice, GearData.TaskInfo info)
	{
		final List<GearData.Variant> variants = info.getVariants();
		final GearData.Variant chosen = variants.isEmpty() ? null : variants.get(advice.getVariant());
		final GearData.Profile profile = chosen != null ? chosen : info;
		final String who = chosen != null ? chosen.getName() : info.getName();

		addTarget(advice, who, profile);
		if (variants.size() > 1 && open.contains(VERSIONS))
		{
			for (int i = 0; i < variants.size(); i++)
			{
				content.add(Box.createVerticalStrut(2));
				content.add(variantRow(variants.get(i), i, i == advice.getVariant()));
			}
		}
		if (advice.isPreview() && advice.isHasTask())
		{
			content.add(Box.createVerticalStrut(3));
			content.add(button("Back to my task", CHIP, Look.TITLE, () -> plugin.lookUp(null, 0)));
		}
		if (!advice.getMissing().isEmpty())
		{
			content.add(Box.createVerticalStrut(3));
			content.add(missingLine(advice.getMissing()));
		}
		content.add(Look.rule());
		addPrayer(profile);
		content.add(Look.rule());
		final DpsCalc.Result shown = addGear(advice, who);

		// Always open, as a task can fail without these
		if (!info.getRequired().isEmpty())
		{
			content.add(Look.rule());
			content.add(Look.bold(MUST_BRING, ORANGE));
			for (GearData.Required need : advice.getMissing())
			{
				content.add(requiredRow(need, false));
			}
			for (GearData.Required need : advice.getHave())
			{
				content.add(requiredRow(need, true));
			}
		}
		addSupplies(advice, shown);
		if (section(UPGRADES))
		{
			addUpgrades(advice, who);
		}
		if (section(WEAKNESS))
		{
			content.add(weakness(profile));
		}
		if (shown != null && section(ITEM_NAMES))
		{
			for (Map.Entry<Integer, OwnedItem> item : new java.util.TreeMap<>(shown.getGear()).entrySet())
			{
				content.add(gearRow(item.getKey(), item.getValue(), styleColor(shown.getStyle())));
				content.add(Box.createVerticalStrut(2));
			}
		}
		if (section(ABOUT))
		{
			addAbout(advice);
		}

		content.add(Look.rule());
		if (advice.isBestGearActive() && chosen != null)
		{
			content.add(button("Compare in Best Gear Setup", CHIP, Look.TITLE, plugin::findBestGear));
			content.add(Box.createVerticalStrut(4));
		}
		content.add(button("Open on the wiki", CHIP, Look.TITLE, () -> openWiki(who)));
	}

	private static void openWiki(String page)
	{
		LinkBrowser.browse(WIKI + URLEncoder.encode(page, StandardCharsets.UTF_8));
	}

	private static JComponent missingLine(List<GearData.Required> missing)
	{
		final String names = missing.stream().map(GearData.Required::getName).collect(java.util.stream.Collectors.joining(", "));
		final JPanel line = new JPanel(new BorderLayout());
		line.setBackground(blend(BAD, CARD, 0.35));
		line.setBorder(new EmptyBorder(4, 8, 4, 6));
		line.add(text("Missing: " + names, Look.TITLE, 137), BorderLayout.CENTER);
		return fullWidth(line);
	}

	/**
	 * @param tasks gives the names of the tasks the player does most, or few or none when not known yet
	 */
	void setUsualTasks(java.util.function.Supplier<List<String>> tasks)
	{
		usualTasks = tasks;
	}

	void showUpgrades(boolean usual, List<UpgradeFinder.Upgrade> found, Map<Integer, String> quests, long coins)
	{
		if (usual == upgradesForUsual)
		{
			upgrades = found;
			upgradeQuests = quests;
			money = coins;
			render();
		}
	}

	private void askUpgrades(String forWhat)
	{
		upgradesFor = forWhat;
		upgrades = null;
		if (upgradesForUsual)
		{
			final List<String> usual = usualTasks.get();
			plugin.findUpgrades(usual.size() >= 3 ? usual : COMMON);
		}
		else
		{
			plugin.findUpgrades(null);
		}
	}

	/**
	 * What to pack: a row of items, or a list with the reasons when it is open
	 */
	private void addSupplies(Advice advice, @javax.annotation.Nullable DpsCalc.Result shown)
	{
		final CombatStyle style = shown == null ? CombatStyle.MELEE : shown.getStyle();
		final List<Supplies.Supply> supplies = advice.getSupplies().getOrDefault(style, List.of());
		if (supplies.isEmpty())
		{
			return;
		}
		final boolean isOpen = section(SUPPLIES);
		content.add(Box.createVerticalStrut(isOpen ? 0 : 3));
		final JPanel icons = row();
		for (Supplies.Supply supply : supplies)
		{
			final boolean have = supply.getOwned() != null;
			final Look.Round icon = new Look.Round(36, have, !have);
			itemManager.getImage(Supplies.icon(supply.getName())).addTo(icon);
			icon.setToolTipText((have ? supply.getOwned() + " (you have it)" : supply.getName() + " (you have none)") + ". " + supply.getWhy() + ".");
			if (!isOpen)
			{
				icons.add(icon);
				icons.add(Box.createHorizontalStrut(4));
				continue;
			}
			final JPanel words = column();
			words.add(text(have ? supply.getOwned() : supply.getName(), Look.TITLE, 82));
			words.add(text(supply.getWhy(), Look.INK, 82));
			final JPanel row = new JPanel(new BorderLayout(7, 0));
			row.setOpaque(false);
			row.setBorder(new EmptyBorder(2, 0, 2, 2));
			row.add(centred(icon), BorderLayout.WEST);
			row.add(words, BorderLayout.CENTER);
			row.add(centred(new Pill(have ? "Have" : "None", have ? GOOD : Look.MUTED)), BorderLayout.EAST);
			content.add(fullWidth(row));
		}
		if (!isOpen)
		{
			content.add(left(icons));
		}
	}

	private static JComponent centred(JComponent inside)
	{
		final JPanel panel = new JPanel(new java.awt.GridBagLayout());
		panel.setOpaque(false);
		panel.add(inside);
		return panel;
	}

	private void addUpgrades(Advice advice, String who)
	{
		final JPanel choice = new JPanel(new java.awt.GridLayout(1, 2, 3, 0));
		choice.setOpaque(false);
		for (boolean usual : new boolean[]{false, true})
		{
			final JLabel label = new JLabel(usual ? "My tasks" : "This monster", javax.swing.SwingConstants.CENTER);
			label.setFont(FontManager.getRunescapeSmallFont());
			label.setForeground(usual == upgradesForUsual ? new Color(30, 22, 12) : Look.TITLE);
			final JPanel tab = clickable(label, usual == upgradesForUsual ? ORANGE : CARD, () ->
			{
				upgradesForUsual = usual;
				// Clicking the shown one again looks at your bank afresh
				upgradesFor = null;
				render();
			});
			tab.setToolTipText(usual ? "The average over the tasks you do most" : "Only against " + who);
			choice.add(tab);
		}
		content.add(fullWidth(choice));
		content.add(Box.createVerticalStrut(3));

		if (advice.getGear() == null || advice.getGear().isEmpty())
		{
			content.add(text("Open your bank first, so there is an outfit to improve.", Look.INK, 145));
			return;
		}
		final String key = upgradesForUsual ? "" : who;
		if (!key.equals(upgradesFor))
		{
			askUpgrades(key);
		}
		if (upgrades == null)
		{
			content.add(text("Comparing everything on the Grand Exchange\u2026", Look.INK, 145));
			return;
		}
		if (upgrades.isEmpty())
		{
			content.add(text("Nothing you can buy and wear beats what you own here.", Look.INK, 145));
			return;
		}
		content.add(left(plain("Best value", GOOD)));
		content.add(Box.createVerticalStrut(2));
		final List<UpgradeFinder.Upgrade> value = upgrades.stream()
			.sorted(java.util.Comparator.comparingDouble(UpgradeFinder.Upgrade::value).reversed())
			.limit(UPGRADES_SHOWN / 2)
			.collect(java.util.stream.Collectors.toList());
		value.forEach(this::addUpgrade);
		final List<UpgradeFinder.Upgrade> boost = upgrades.stream()
			.filter(u -> !value.contains(u))
			.limit(UPGRADES_SHOWN / 2)
			.collect(java.util.stream.Collectors.toList());
		if (!boost.isEmpty())
		{
			content.add(Box.createVerticalStrut(3));
			content.add(left(plain("Biggest boost", ORANGE)));
			content.add(Box.createVerticalStrut(2));
			boost.forEach(this::addUpgrade);
		}
		content.add(text("Green price: you can afford it. Damage is against " + (upgradesForUsual ? "your usual tasks on average" : who)
			+ ", with the rest of your best outfit.", Look.INK, 145));
	}

	private void addUpgrade(UpgradeFinder.Upgrade upgrade)
	{
		final JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		itemManager.getImage(upgrade.getItem().getId()).addTo(icon);
		final JPanel words = column();
		words.add(text(upgrade.getItem().getName(), Look.TITLE, 100));
		final JPanel facts = row();
		facts.add(plain(String.format(Locale.ENGLISH, "+%.1f%% damage", upgrade.getGain() * 100), GOOD));
		facts.add(plain("  " + coins(upgrade.getPrice()), upgrade.getPrice() <= money ? GOOD : new Color(225, 170, 90)));
		words.add(left(facts));
		final String quest = upgradeQuests.get(upgrade.getItem().getId());
		if (quest != null)
		{
			words.add(text("Needs " + quest, BAD, 100));
		}
		final JPanel line = new JPanel(new BorderLayout(6, 0));
		line.setOpaque(false);
		line.add(icon, BorderLayout.WEST);
		line.add(words, BorderLayout.CENTER);
		final JPanel card = clickable(line, CARD, () -> openWiki(upgrade.getItem().getName()));
		card.setBorder(new EmptyBorder(2, 4, 2, 4));
		card.setToolTipText("Open on the wiki");
		content.add(fullWidth(card));
		content.add(Box.createVerticalStrut(2));
	}

	static String coins(long amount)
	{
		return amount >= 1_000_000_000 ? String.format(Locale.ENGLISH, "%.2fB", amount / 1e9)
			: amount >= 1_000_000 ? String.format(Locale.ENGLISH, "%.1fM", amount / 1e6)
			: amount >= 1_000 ? Math.round(amount / 1e3) + "k" : String.valueOf(amount);
	}

	private void addAbout(Advice advice)
	{
		content.add(text("Worked out from your real levels" + (advice.getBoosts() == Boosts.NONE ? " with no boosts"
			: advice.getBoosts() == Boosts.POTIONS ? " with potion boosts" : " with potions and the best offensive prayer")
			+ " (change it in the plugin settings), as if on task. Counts Void, crystal, obsidian and Inquisitor's sets, and the"
			+ " twisted bow, scythe, fang and dragon and demon weapons. Not counted: special attacks and enchanted bolt effects.", Look.INK, 145));
		content.add(Box.createVerticalStrut(4));
		content.add(text(advice.getBankSaved() == 0
			? "Open your bank once so the must-have check and gear finder know what you own. Until then they only see what you carry."
			: "Bank checked " + new SimpleDateFormat("d MMM HH:mm", Locale.ENGLISH).format(new Date(advice.getBankSaved()))
				+ ". Open your bank to update.", Look.INK, 145));
		content.add(Box.createVerticalStrut(4));
		content.add(text("Monster, item and prayer data: Old School RuneScape Wiki (CC BY-NC-SA 3.0), through Slayer Companion and"
			+ " Best Gear Setup. Damage formulas from the wiki.", Look.INK, 145));
	}

	/**
	 * @return the outfit that is shown, or null when there is none
	 */
	@javax.annotation.Nullable
	private DpsCalc.Result addGear(Advice advice, String who)
	{
		final Map<CombatStyle, DpsCalc.Result> gear = advice.getGear();
		if (advice.isGearLoading() || gear == null)
		{
			final JLabel wait = plain("Working out your best gear\u2026", Look.INK);
			wait.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
			final JPanel box = new JPanel(new BorderLayout());
			box.setBackground(CARD);
			// As tall as the outfit, so the panel doesn't jump when it is ready
			box.setPreferredSize(new Dimension(0, EquipmentView.HEIGHT + 78));
			box.add(wait, BorderLayout.CENTER);
			content.add(fullWidth(box));
			return null;
		}
		if (advice.getBankSaved() == 0)
		{
			content.add(text("Open your bank once so I know what you own.", ORANGE, 145));
			content.add(Box.createVerticalStrut(4));
		}
		if (gear.isEmpty())
		{
			content.add(text("None of the weapons you own and can wield work here.", Look.INK, 145));
			return null;
		}

		// Keep the player's chosen tab while it still has an outfit, else show the style with the most damage
		if (!who.equals(styleFor) || shownStyle == null || !gear.containsKey(shownStyle))
		{
			shownStyle = gear.values().stream().max(java.util.Comparator.comparingDouble(DpsCalc.Result::getDps)).get().getStyle();
			styleFor = who;
			plugin.showStyle(shownStyle);
		}
		final double top = gear.values().stream().mapToDouble(DpsCalc.Result::getDps).max().orElse(0);

		final JPanel tabs = new JPanel(new java.awt.GridLayout(1, 3, 6, 0));
		tabs.setOpaque(false);
		for (CombatStyle style : CombatStyle.values())
		{
			final DpsCalc.Result r = gear.get(style);
			tabs.add(styleTab(style, r, style == shownStyle, r != null && r.getDps() >= top - 1e-9, who));
		}
		content.add(fullWidth(tabs));
		content.add(Box.createVerticalStrut(6));

		final DpsCalc.Result shown = gear.get(shownStyle);
		final String how = (shownStyle == CombatStyle.MAGIC ? "Cast " : "") + shown.getHow();
		final long wearing = shown.getGear().values().stream().filter(i -> advice.getWorn().contains(i.getId())).count();

		// Names the item under the mouse, otherwise how to attack
		final JLabel line = plain(how, Look.TITLE);
		final JLabel count = plain("wearing " + wearing + "/" + shown.getGear().size(),
			wearing == shown.getGear().size() ? GOOD : Look.INK);
		count.setToolTipText("Items with a green frame are already on you");

		content.add(fullWidth(new EquipmentView(shown.getGear(), advice.getWorn(), itemManager, item ->
		{
			line.setText(item == null ? how : item.getName());
			line.setForeground(item == null ? Look.TITLE : ORANGE);
			count.setVisible(item == null);
		}, item -> openWiki(item.getName()))));
		content.add(Box.createVerticalStrut(5));
		content.add(fullWidth(Look.line(line, count)));
		content.add(Box.createVerticalStrut(4));

		final JPanel stats = new JPanel(new BorderLayout());
		stats.setOpaque(false);
		stats.add(stat("Max hit", String.valueOf(shown.getMaxHit())), BorderLayout.WEST);
		stats.add(centred(stat("Hits", Math.round(shown.getAccuracy() * 100) + "%")), BorderLayout.CENTER);
		stats.add(stat("Every", String.format(Locale.ENGLISH, "%.1fs", shown.getSpeed() * 0.6)), BorderLayout.EAST);
		content.add(fullWidth(stats));
		return shown;
	}

	private static JComponent stat(String name, String value)
	{
		final JPanel stat = row();
		stat.add(plain(name + " ", Look.INK));
		stat.add(Look.bold(value, ORANGE));
		return stat;
	}

	private JComponent styleTab(CombatStyle style, DpsCalc.Result result, boolean selected, boolean best, String who)
	{
		final JPanel inside = column();
		final Color color = result == null ? Look.STITCH : selected ? ORANGE : Look.INK;
		inside.add(Look.bold(style.getLabel(), color));
		inside.add(Look.bold(result == null ? "none" : String.format(Locale.ENGLISH, "%.2f", result.getDps()) + (best ? " \u2605" : ""), color));
		if (result == null)
		{
			inside.setToolTipText("You don't own a " + style.getLabel().toLowerCase(Locale.ENGLISH) + " weapon you can use");
			return inside;
		}
		final JPanel tab = clickable(inside, Look.PAPER, () ->
		{
			shownStyle = style;
			styleFor = who;
			plugin.showStyle(style);
			render();
		});
		tab.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, selected ? ORANGE : Look.PAPER),
			new EmptyBorder(0, 0, 2, 0)));
		tab.setToolTipText(style.getLabel() + ": " + String.format(Locale.ENGLISH, "%.2f", result.getDps()) + " damage per second"
			+ (best ? ", the most of your styles" : ""));
		return tab;
	}

	private JComponent gearRow(int slot, OwnedItem item, Color accent)
	{
		final JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		itemManager.getImage(item.getId()).addTo(icon);
		final JPanel words = column();
		words.add(left(plain(slotName(slot), accent)));
		words.add(left(text(item.getName(), Look.TITLE, 100)));
		final JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setBackground(CARD);
		row.setBorder(new EmptyBorder(1, 4, 1, 4));
		row.add(icon, BorderLayout.WEST);
		row.add(words, BorderLayout.CENTER);
		return fullWidth(row);
	}

	static String slotName(int slot)
	{
		switch (slot)
		{
			case 0:
				return "Head";
			case 1:
				return "Cape";
			case 2:
				return "Neck";
			case 3:
				return "Weapon";
			case 4:
				return "Body";
			case 5:
				return "Shield";
			case 7:
				return "Legs";
			case 9:
				return "Hands";
			case 10:
				return "Feet";
			case 12:
				return "Ring";
			case 13:
				return "Ammo";
			default:
				return "Worn";
		}
	}

	static Color styleColor(CombatStyle style)
	{
		switch (style)
		{
			case RANGED:
				return RANGED;
			case MAGIC:
				return MAGIC;
			default:
				return MELEE;
		}
	}

	private JComponent variantRow(GearData.Variant variant, int index, boolean selected)
	{
		final JPanel line = new JPanel(new BorderLayout(6, 0));
		line.setOpaque(false);
		final JPanel words = column();
		words.setOpaque(false);
		words.add(text(variant.getName(), selected ? ORANGE : Look.TITLE, 90));
		if (!variant.getLevels().isEmpty())
		{
			final int low = variant.getLevels().get(0);
			final int high = variant.getLevels().get(variant.getLevels().size() - 1);
			words.add(left(plain("Level " + (low == high ? String.valueOf(low) : low + "-" + high), Look.INK)));
		}
		line.add(words, BorderLayout.CENTER);

		final JPanel side = row();
		for (String prayer : variant.getPrayers())
		{
			side.add(prayerIcon(prayer, 18));
		}
		if (variant.isBoss())
		{
			side.add(Box.createHorizontalStrut(3));
			side.add(new Pill("Boss", BOSS));
		}
		line.add(side, BorderLayout.EAST);

		final JPanel panel = clickable(line, selected ? SELECTED : CARD, () ->
		{
			// Fold the list away again, so the gear is back in view
			open.remove(VERSIONS);
			plugin.selectVariant(index);
			render();
		});
		panel.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 3, 0, 0, selected ? ORANGE : (variant.isBoss() ? BOSS : CARD)),
			new EmptyBorder(5, 7, 5, 6)));
		return panel;
	}

	/**
	 * Which prayer to use, above the gear. The full tips open with a click.
	 */
	private void addPrayer(GearData.Profile profile)
	{
		final List<String> prayers = profile.getPrayers();
		final List<String> close = profile.getMeleePrayers();
		final boolean isOpen = open.contains(PRAYER);
		final String note = profile.getNote();
		final String brief = note == null ? null : shorten(note, 52);
		final boolean more = note != null && !note.equals(brief) || !close.isEmpty() && profile.getMeleeNote() != null;

		final JPanel words = column();
		final int wide = prayers.size() > 1 ? 96 : 115;
		words.add(Look.bold(prayers.isEmpty() ? "No protection prayer" : prayers.size() == 1 ? prayerName(prayers.get(0))
			: profile.isMixed() ? "Switch prayers" : "Use these in turn", ORANGE));
		if (note != null)
		{
			words.add(text(isOpen ? note : brief, Look.INK, wide));
		}
		if (!close.isEmpty())
		{
			final JPanel melee = row();
			melee.add(plain("In melee range: ", Look.TITLE));
			close.forEach(p -> melee.add(prayerIcon(p, 18)));
			words.add(left(melee));
			if (isOpen && profile.getMeleeNote() != null)
			{
				words.add(text(profile.getMeleeNote(), Look.INK, wide));
			}
		}
		if (more)
		{
			words.add(plain(isOpen ? "less" : "more...", Look.MUTED));
		}

		final JPanel line = new JPanel(new BorderLayout(8, 0));
		line.setOpaque(false);
		if (!prayers.isEmpty())
		{
			final int size = prayers.size() == 1 ? 42 : prayers.size() == 2 ? 32 : 24;
			final JPanel seals = row();
			for (String prayer : prayers)
			{
				seals.add(seal(prayer, size));
			}
			final JPanel top = new JPanel(new BorderLayout());
			top.setOpaque(false);
			top.add(seals, BorderLayout.NORTH);
			line.add(top, BorderLayout.WEST);
		}
		line.add(words, BorderLayout.CENTER);
		if (more)
		{
			final JPanel card = clickable(line, Look.PAPER, () -> toggle(PRAYER));
			card.setBorder(new EmptyBorder(0, 0, 0, 0));
			content.add(fullWidth(card));
		}
		else
		{
			content.add(fullWidth(line));
		}
	}

	private JComponent seal(String prayer, int size)
	{
		final Look.Seal seal = new Look.Seal(size);
		seal.setToolTipText(prayerName(prayer));
		final int inside = size * 2 / 3;
		spriteManager.getSpriteAsync(prayerSprite(prayer), 0, image -> javax.swing.SwingUtilities.invokeLater(
			() -> seal.setIcon(new ImageIcon(ImageUtil.resizeImage(image, inside, inside)))));
		return seal;
	}

	/**
	 * The first sentences that fit, or else the text cut off after a whole word
	 */
	static String shorten(String text, int most)
	{
		if (text.length() <= most)
		{
			return text;
		}
		final int sentence = text.lastIndexOf(". ", most);
		if (sentence > 0)
		{
			return text.substring(0, sentence + 1);
		}
		final int end = text.lastIndexOf(' ', most);
		return text.substring(0, end <= 0 ? most : end).replaceAll("[,;:. ]+$", "") + "\u2026";
	}

	private JComponent weakness(GearData.Profile profile)
	{
		final JPanel grid = new JPanel(new java.awt.GridLayout(0, 2, 4, 4));
		grid.setOpaque(false);
		final String melee = profile.weakestMelee();
		grid.add(chip("Melee", capital(melee), MELEE));
		final Map<String, Integer> defence = profile.getDefence();
		final int meleeDefence = defence.getOrDefault(melee, Integer.MAX_VALUE);
		// On a tie, name the same melee type as the chip beside it
		final String lowest = defence.entrySet().stream()
			.min(Map.Entry.<String, Integer>comparingByValue().thenComparing(e -> e.getKey().equals(melee) ? 0 : 1))
			.map(e -> e.getValue() >= meleeDefence ? melee : e.getKey()).orElse(null);
		if (lowest != null)
		{
			grid.add(chip("Weakest to", capital(lowest), color(lowest)));
		}
		if (profile.getElement() != null)
		{
			grid.add(chip("Spells", capital(profile.getElement()), MAGIC));
		}
		if (profile.getMaxHit() > 0)
		{
			grid.add(chip("Max hit", String.valueOf(profile.getMaxHit()), CHIP));
		}
		if (profile.getHitpoints() > 0)
		{
			grid.add(chip("Hitpoints", String.valueOf(profile.getHitpoints()), CHIP));
		}
		final JPanel box = column();
		box.add(fullWidth(grid));
		if (profile.isDragonfire())
		{
			box.add(Box.createVerticalStrut(4));
			final JPanel warn = row();
			warn.add(new Pill("Dragonfire", Look.WARN));
			warn.add(plain(" bring antifire", Look.INK));
			box.add(left(warn));
		}
		return left(box);
	}

	static JComponent chip(String label, String value, Color accent)
	{
		final JPanel chip = column();
		chip.setOpaque(true);
		chip.setBackground(CARD);
		chip.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 3, 0, 0, accent), new EmptyBorder(3, 6, 3, 4)));
		chip.add(left(plain(label, Look.INK)));
		final JLabel big = new JLabel(value);
		big.setFont(FontManager.getRunescapeBoldFont());
		big.setForeground(Look.TITLE);
		chip.add(left(big));
		return chip;
	}

	private JComponent requiredRow(GearData.Required need, boolean have)
	{
		final JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		if (need.getIcon() > 0)
		{
			itemManager.getImage(need.getIcon()).addTo(icon);
		}
		final JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		row.add(icon, BorderLayout.WEST);
		row.add(text(capital(need.getName()), Look.TITLE, 80), BorderLayout.CENTER);
		row.add(centred(new Pill(have ? "Have" : "Missing", have ? GOOD : BAD)), BorderLayout.EAST);
		return fullWidth(row);
	}

	private JLabel prayerIcon(String prayer, int size)
	{
		final JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(size, size));
		icon.setToolTipText(prayerName(prayer));
		spriteManager.getSpriteAsync(prayerSprite(prayer), 0, image -> javax.swing.SwingUtilities.invokeLater(
			() -> icon.setIcon(new ImageIcon(ImageUtil.resizeImage(image, size, size)))));
		return icon;
	}

	/**
	 * Adds a heading that folds its section open or closed
	 *
	 * @return whether the section is open
	 */
	private boolean section(String name)
	{
		final boolean isOpen = open.contains(name);
		content.add(Look.rule());
		final JPanel head = clickable(sectionLine(name, isOpen), Look.PAPER, () -> toggle(name));
		head.setBorder(new EmptyBorder(0, 0, 0, 2));
		content.add(fullWidth(head));
		if (isOpen)
		{
			content.add(Box.createVerticalStrut(5));
		}
		return isOpen;
	}

	static JPanel sectionLine(String name, boolean isOpen)
	{
		return Look.line(Look.bold(name, ORANGE), plain(isOpen ? "close" : "open", Look.MUTED));
	}

	static JButton button(String text, Color background, Color foreground, Runnable action)
	{
		final JButton button = new JButton(text);
		button.setBackground(background);
		button.setForeground(foreground);
		style(button, action);
		return (JButton) fullWidth(button);
	}

	static void style(JButton button, Runnable action)
	{
		button.setFont(FontManager.getRunescapeBoldFont());
		button.setFocusPainted(false);
		button.setBorder(new EmptyBorder(8, 10, 9, 10));
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.addActionListener(e -> action.run());
	}

	static JPanel clickable(JComponent inside, Color background, Runnable action)
	{
		final JPanel panel = new JPanel(new BorderLayout());
		panel.setBackground(background);
		panel.setBorder(new EmptyBorder(5, 7, 5, 6));
		panel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		panel.add(inside, BorderLayout.CENTER);
		panel.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				action.run();
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				panel.setBackground(HOVER);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				panel.setBackground(background);
			}
		});
		return (JPanel) fullWidth(panel);
	}

	static Color color(String kind)
	{
		switch (kind)
		{
			case "ranged":
				return RANGED;
			case "magic":
				return MAGIC;
			default:
				return MELEE;
		}
	}

	static Color blend(Color a, Color b, double amount)
	{
		return new Color(
			(int) (a.getRed() * amount + b.getRed() * (1 - amount)),
			(int) (a.getGreen() * amount + b.getGreen() * (1 - amount)),
			(int) (a.getBlue() * amount + b.getBlue() * (1 - amount)));
	}

	private static int prayerSprite(String kind)
	{
		switch (kind)
		{
			case "ranged":
				return SpriteID.Prayeron.PROTECT_FROM_MISSILES;
			case "magic":
				return SpriteID.Prayeron.PROTECT_FROM_MAGIC;
			default:
				return SpriteID.Prayeron.PROTECT_FROM_MELEE;
		}
	}

	static String prayerName(String kind)
	{
		switch (kind)
		{
			case "ranged":
				return "Protect from Missiles";
			case "magic":
				return "Protect from Magic";
			default:
				return "Protect from Melee";
		}
	}

	private static String capital(String name)
	{
		return name.isEmpty() ? name : Character.toUpperCase(name.charAt(0)) + name.substring(1);
	}

	static JPanel column()
	{
		final JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setOpaque(false);
		return panel;
	}

	static JPanel row()
	{
		final JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		panel.setOpaque(false);
		return panel;
	}

	static JLabel plain(String text, Color color)
	{
		final JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		return label;
	}

	static JLabel text(String text, Color color)
	{
		return text(text, color, TEXT_WIDTH);
	}

	/**
	 * Wrapping text
	 *
	 * @param width text width in CSS pixels
	 */
	static JLabel text(String text, Color color, int width)
	{
		final String escaped = text.replace("&", "&amp;").replace("<", "&lt;");
		final JLabel label = new JLabel("<html><body style='width:" + width + "px'>" + escaped + "</body></html>");
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		label.setAlignmentX(Component.LEFT_ALIGNMENT);
		return label;
	}

	static <T extends JComponent> T left(T component)
	{
		component.setAlignmentX(Component.LEFT_ALIGNMENT);
		return component;
	}

	static JComponent fullWidth(JComponent component)
	{
		component.setAlignmentX(Component.LEFT_ALIGNMENT);
		component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
		return component;
	}
}
