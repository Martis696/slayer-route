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
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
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
	private static final String SUPPLIES = "Supplies";
	private static final String UPGRADES = "What should I buy next?";
	private static final int UPGRADES_SHOWN = 6;
	/**
	 * Common tasks, to compare over until the player has done a few
	 */
	private static final List<String> COMMON = List.of("Abyssal demons", "Black demons", "Bloodveld", "Blue dragons", "Dagannoth", "Dust devils",
		"Gargoyles", "Hellhounds", "Kalphite", "Nechryael");
	private static final String ABOUT = "About these numbers";
	static final Color CARD = new Color(36, 36, 40);
	static final Color HOVER = new Color(52, 52, 58);
	private static final Color SELECTED = new Color(58, 48, 40);
	static final Color ORANGE = ColorScheme.BRAND_ORANGE;
	static final Color GOOD = new Color(90, 190, 100);
	static final Color BAD = new Color(220, 75, 65);
	private static final Color BOSS = new Color(175, 40, 40);
	static final Color MELEE = new Color(205, 75, 60);
	static final Color RANGED = new Color(85, 175, 80);
	static final Color MAGIC = new Color(75, 135, 225);
	static final Color TAB = new Color(46, 46, 52);
	static final Color CHIP = new Color(60, 60, 66);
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
	 * Names of the folded sections that are open. Prayer starts open, as it can hurt most to miss.
	 */
	private final Set<String> open = new HashSet<>(Set.of(PRAYER));

	GearPanel(GearAdvisor plugin, GearData data, ItemManager itemManager, SpriteManager spriteManager)
	{
		this.plugin = plugin;
		this.data = data;
		this.itemManager = itemManager;
		this.spriteManager = spriteManager;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setAlignmentX(Component.LEFT_ALIGNMENT);

		search.setIcon(IconTextField.Icon.SEARCH);
		search.setBackground(CARD);
		search.setHoverBackgroundColor(HOVER);
		search.setToolTipText("Search any task, monster or boss");
		search.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH, 30));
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
		content.add(text("Log in to see advice for your task.", ColorScheme.LIGHT_GRAY_COLOR));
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
				results.add(text("Nothing found.", ColorScheme.LIGHT_GRAY_COLOR));
			}
		}
		for (GearData.Match match : matches)
		{
			final JPanel line = new JPanel(new BorderLayout(6, 0));
			line.setOpaque(false);
			final GearData.Variant variant = match.getVariant() >= 0 ? match.getTask().getVariants().get(match.getVariant()) : null;
			line.add(text(match.label(), Color.WHITE, 95), BorderLayout.CENTER);
			if (variant != null && variant.isBoss())
			{
				line.add(new Pill("BOSS", BOSS, Color.WHITE), BorderLayout.EAST);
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
			content.add(text("No Slayer task. Search above to look up any task, monster or boss.", ColorScheme.LIGHT_GRAY_COLOR));
		}
		else if (info == null)
		{
			content.add(targetCard(advice, advice.getTaskName(), null));
			content.add(Box.createVerticalStrut(6));
			content.add(text("No advice for this task yet.", ColorScheme.LIGHT_GRAY_COLOR));
		}
		else
		{
			addTask(advice, info);
		}
		content.revalidate();
		content.repaint();
	}

	/**
	 * What to fight, how to pray and what it is weak to, in one card. Click it for the monster's other versions.
	 */
	private JComponent targetCard(Advice advice, String who, @javax.annotation.Nullable GearData.Profile profile)
	{
		final int versions = advice.getInfo() == null ? 0 : advice.getInfo().getVariants().size();
		final JPanel words = column();
		final JLabel title = new JLabel(who);
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		title.setToolTipText(who);
		words.add(left(title));
		words.add(Box.createVerticalStrut(3));
		final JPanel tags = row();
		tags.add(advice.isPreview() ? new Pill("Looking up", MAGIC, Color.WHITE)
			: new Pill(advice.getRemaining() > 0 ? advice.getRemaining() + " left" : "Your task", ORANGE, Color.BLACK));
		if (versions > 1)
		{
			tags.add(Box.createHorizontalStrut(4));
			tags.add(new Pill((open.contains(VERSIONS) ? "- " : "+ ") + versions + " versions", CHIP, Color.WHITE));
		}
		words.add(left(tags));

		final JPanel line = new JPanel(new BorderLayout(4, 0));
		line.setOpaque(false);
		line.add(words, BorderLayout.CENTER);
		if (profile != null)
		{
			final JPanel prayers = row();
			for (String prayer : profile.getPrayers())
			{
				prayers.add(prayerIcon(prayer, profile.getPrayers().size() > 2 ? 20 : 26));
			}
			line.add(prayers, BorderLayout.EAST);
		}

		final JPanel inside = column();
		inside.add(left(line));
		if (profile != null)
		{
			inside.add(Box.createVerticalStrut(3));
			inside.add(left(plain((profile.isDragonfire() ? "Dragonfire! " : "") + "Weak to " + profile.weakestMelee()
				+ (profile.getElement() == null ? "" : ", " + profile.getElement() + (profile.isDragonfire() ? "" : " spells")),
				profile.isDragonfire() ? new Color(245, 160, 70) : new Color(215, 200, 180))));
		}

		final Color bar = advice.isPreview() ? MAGIC : ORANGE;
		final JPanel card = versions > 1 ? clickable(inside, CARD, () -> toggle(VERSIONS)) : new JPanel(new BorderLayout());
		if (versions <= 1)
		{
			card.setBackground(CARD);
			card.add(inside, BorderLayout.CENTER);
		}
		else
		{
			card.setToolTipText("Click to pick another version or boss");
		}
		card.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 4, 0, 0, bar), new EmptyBorder(6, 8, 6, 6)));
		return fullWidth(card);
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

		content.add(targetCard(advice, who, profile));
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
			content.add(button("Back to my task", CHIP, Color.WHITE, () -> plugin.lookUp(null, 0)));
		}
		if (!advice.getMissing().isEmpty())
		{
			content.add(Box.createVerticalStrut(3));
			content.add(missingLine(advice.getMissing()));
		}
		content.add(Box.createVerticalStrut(5));
		final DpsCalc.Result shown = addGear(advice, who);

		// Always open, as a task can fail without these
		if (!info.getRequired().isEmpty())
		{
			content.add(Box.createVerticalStrut(6));
			content.add(left(plain(MUST_BRING, ORANGE)));
			content.add(Box.createVerticalStrut(3));
			for (GearData.Required need : advice.getMissing())
			{
				content.add(requiredRow(need, false));
				content.add(Box.createVerticalStrut(3));
			}
			for (GearData.Required need : advice.getHave())
			{
				content.add(requiredRow(need, true));
				content.add(Box.createVerticalStrut(3));
			}
		}
		content.add(Box.createVerticalStrut(3));
		if (section(PRAYER))
		{
			content.add(prayerCard(profile));
		}
		if (section(SUPPLIES))
		{
			addSupplies(advice, shown);
		}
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

		content.add(Box.createVerticalStrut(6));
		if (advice.isBestGearActive() && chosen != null)
		{
			content.add(button("Compare in Best Gear Setup", CHIP, Color.WHITE, plugin::findBestGear));
			content.add(Box.createVerticalStrut(4));
		}
		content.add(button("Open on the wiki", CHIP, Color.WHITE, () -> openWiki(who)));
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
		line.add(text("Missing: " + names, Color.WHITE, 145), BorderLayout.CENTER);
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

	private void addSupplies(Advice advice, @javax.annotation.Nullable DpsCalc.Result shown)
	{
		final CombatStyle style = shown == null ? CombatStyle.MELEE : shown.getStyle();
		for (Supplies.Supply supply : advice.getSupplies().getOrDefault(style, List.of()))
		{
			final boolean have = supply.getOwned() != null;
			final JPanel words = column();
			words.add(text(have ? supply.getOwned() : supply.getName(), Color.WHITE, 100));
			words.add(text(supply.getWhy(), ColorScheme.LIGHT_GRAY_COLOR, 100));
			final JPanel row = new JPanel(new BorderLayout(4, 0));
			row.setBackground(CARD);
			row.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(0, 3, 0, 0, have ? GOOD : CHIP), new EmptyBorder(4, 6, 4, 6)));
			row.add(words, BorderLayout.CENTER);
			final JPanel status = new JPanel(new java.awt.GridBagLayout());
			status.setOpaque(false);
			status.add(new Pill(have ? "Have" : "None", have ? GOOD : CHIP, have ? Color.BLACK : Color.WHITE));
			row.add(status, BorderLayout.EAST);
			content.add(fullWidth(row));
			content.add(Box.createVerticalStrut(2));
		}
	}

	private void addUpgrades(Advice advice, String who)
	{
		final JPanel choice = new JPanel(new java.awt.GridLayout(1, 2, 3, 0));
		choice.setOpaque(false);
		for (boolean usual : new boolean[]{false, true})
		{
			final JLabel label = new JLabel(usual ? "My tasks" : "This monster", javax.swing.SwingConstants.CENTER);
			label.setFont(FontManager.getRunescapeSmallFont());
			label.setForeground(usual == upgradesForUsual ? Color.BLACK : Color.WHITE);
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
			content.add(text("Open your bank first, so there is an outfit to improve.", ColorScheme.LIGHT_GRAY_COLOR, 145));
			return;
		}
		final String key = upgradesForUsual ? "" : who;
		if (!key.equals(upgradesFor))
		{
			askUpgrades(key);
		}
		if (upgrades == null)
		{
			content.add(text("Comparing everything on the Grand Exchange\u2026", ColorScheme.LIGHT_GRAY_COLOR, 145));
			return;
		}
		if (upgrades.isEmpty())
		{
			content.add(text("Nothing you can buy and wear beats what you own here.", ColorScheme.LIGHT_GRAY_COLOR, 145));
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
			+ ", with the rest of your best outfit.", ColorScheme.LIGHT_GRAY_COLOR, 145));
	}

	private void addUpgrade(UpgradeFinder.Upgrade upgrade)
	{
		final JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		itemManager.getImage(upgrade.getItem().getId()).addTo(icon);
		final JPanel words = column();
		words.add(text(upgrade.getItem().getName(), Color.WHITE, 100));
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
			+ " twisted bow, scythe, fang and dragon and demon weapons. Not counted: special attacks and enchanted bolt effects.", ColorScheme.LIGHT_GRAY_COLOR, 145));
		content.add(Box.createVerticalStrut(4));
		content.add(text(advice.getBankSaved() == 0
			? "Open your bank once so the must-have check and gear finder know what you own. Until then they only see what you carry."
			: "Bank checked " + new SimpleDateFormat("d MMM HH:mm", Locale.ENGLISH).format(new Date(advice.getBankSaved()))
				+ ". Open your bank to update.", ColorScheme.LIGHT_GRAY_COLOR, 145));
		content.add(Box.createVerticalStrut(4));
		content.add(text("Monster, item and prayer data: Old School RuneScape Wiki (CC BY-NC-SA 3.0), through Slayer Companion and"
			+ " Best Gear Setup. Damage formulas from the wiki.", ColorScheme.LIGHT_GRAY_COLOR, 145));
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
			final JLabel wait = plain("Working out your best gear\u2026", ColorScheme.LIGHT_GRAY_COLOR);
			wait.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
			final JPanel box = new JPanel(new BorderLayout());
			box.setBackground(CARD);
			// As tall as the outfit, so the panel doesn't jump when it is ready
			box.setPreferredSize(new Dimension(0, EquipmentView.HEIGHT + 60));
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
			content.add(text("None of the weapons you own and can wield work here.", ColorScheme.LIGHT_GRAY_COLOR, 145));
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

		final JPanel tabs = new JPanel(new java.awt.GridLayout(1, 3, 3, 0));
		tabs.setOpaque(false);
		for (CombatStyle style : CombatStyle.values())
		{
			final DpsCalc.Result r = gear.get(style);
			tabs.add(styleTab(style, r, style == shownStyle, r != null && r.getDps() >= top - 1e-9, who));
		}
		content.add(fullWidth(tabs));
		content.add(Box.createVerticalStrut(4));

		final DpsCalc.Result shown = gear.get(shownStyle);
		final Color accent = styleColor(shownStyle);
		final String how = (shownStyle == CombatStyle.MAGIC ? "Cast " : "") + shown.getHow();
		final long wearing = shown.getGear().values().stream().filter(i -> advice.getWorn().contains(i.getId())).count();

		// Names the item under the mouse, otherwise how to attack
		final JLabel line = plain(how, Color.WHITE);
		final JLabel count = plain("wearing " + wearing + "/" + shown.getGear().size(),
			wearing == shown.getGear().size() ? GOOD : ColorScheme.LIGHT_GRAY_COLOR);
		count.setToolTipText("Items with a green frame are already on you");

		final JPanel stats = new JPanel(new java.awt.GridLayout(4, 1, 0, 3));
		stats.setOpaque(false);
		stats.add(chip("Damage/sec", String.format(Locale.ENGLISH, "%.2f", shown.getDps()), accent));
		stats.add(chip("Max hit", String.valueOf(shown.getMaxHit()), accent));
		stats.add(chip("Hit chance", Math.round(shown.getAccuracy() * 100) + "%", accent));
		stats.add(chip("Speed", String.format(Locale.ENGLISH, "%.1fs", shown.getSpeed() * 0.6), accent));

		final JPanel outfit = new JPanel(new BorderLayout(5, 0));
		outfit.setOpaque(false);
		outfit.add(new EquipmentView(shown.getGear(), advice.getWorn(), accent, itemManager, item ->
		{
			line.setText(item == null ? how : item.getName());
			line.setForeground(item == null ? Color.WHITE : ORANGE);
			count.setVisible(item == null);
		}, item -> openWiki(item.getName())), BorderLayout.WEST);
		outfit.add(stats, BorderLayout.CENTER);
		content.add(fullWidth(outfit));

		final JPanel bottom = new JPanel(new BorderLayout(4, 0));
		bottom.setBackground(CARD);
		bottom.setBorder(new EmptyBorder(3, 7, 3, 7));
		bottom.add(line, BorderLayout.CENTER);
		bottom.add(count, BorderLayout.EAST);
		content.add(Box.createVerticalStrut(3));
		content.add(fullWidth(bottom));
		return shown;
	}

	private JComponent styleTab(CombatStyle style, DpsCalc.Result result, boolean selected, boolean best, String who)
	{
		final Color accent = styleColor(style);
		final JPanel inside = column();
		final JLabel name = new JLabel(style.getLabel());
		name.setFont(FontManager.getRunescapeSmallFont());
		name.setForeground(result == null ? ColorScheme.MEDIUM_GRAY_COLOR : selected ? Color.BLACK : Color.WHITE);
		name.setAlignmentX(Component.CENTER_ALIGNMENT);
		final JLabel dps = new JLabel(result == null ? "none" : String.format(Locale.ENGLISH, "%.2f", result.getDps()) + (best ? " \u2605" : ""));
		dps.setFont(FontManager.getRunescapeBoldFont());
		dps.setForeground(result == null ? ColorScheme.MEDIUM_GRAY_COLOR : selected ? Color.BLACK : accent);
		dps.setAlignmentX(Component.CENTER_ALIGNMENT);
		inside.add(name);
		inside.add(dps);
		if (result == null)
		{
			final JPanel off = new JPanel(new BorderLayout());
			off.setBackground(CARD);
			off.setBorder(new EmptyBorder(3, 4, 3, 4));
			off.add(inside, BorderLayout.CENTER);
			off.setToolTipText("You don't own a " + style.getLabel().toLowerCase(Locale.ENGLISH) + " weapon you can use");
			return off;
		}
		final JPanel tab = clickable(inside, selected ? accent : CARD, () ->
		{
			shownStyle = style;
			styleFor = who;
			plugin.showStyle(style);
			render();
		});
		tab.setBorder(new EmptyBorder(3, 4, 3, 4));
		fullWidth(tab);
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
		words.add(left(text(item.getName(), Color.WHITE, 100)));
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
		words.add(text(variant.getName(), selected ? ORANGE : Color.WHITE, 90));
		if (!variant.getLevels().isEmpty())
		{
			final int low = variant.getLevels().get(0);
			final int high = variant.getLevels().get(variant.getLevels().size() - 1);
			words.add(left(plain("Level " + (low == high ? String.valueOf(low) : low + "-" + high), ColorScheme.LIGHT_GRAY_COLOR)));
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
			side.add(new Pill("BOSS", BOSS, Color.WHITE));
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

	private JComponent prayerCard(GearData.Profile profile)
	{
		final List<String> prayers = profile.getPrayers();
		final Color tint = prayers.isEmpty() ? CHIP : color(prayers.get(0));
		final JPanel card = column();
		card.setOpaque(true);
		card.setBackground(blend(tint, CARD, 0.25));
		card.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 4, 0, 0, tint), new EmptyBorder(7, 9, 7, 8)));

		if (prayers.isEmpty())
		{
			card.add(text("No protection prayer", Color.WHITE));
		}
		else
		{
			final JPanel icons = row();
			for (int i = 0; i < prayers.size(); i++)
			{
				if (i > 0)
				{
					icons.add(plain(profile.isMixed() ? "  " : " then ", ColorScheme.LIGHT_GRAY_COLOR));
				}
				icons.add(prayerIcon(prayers.get(i), 30));
			}
			card.add(left(icons));
			card.add(Box.createVerticalStrut(4));
			final JLabel name = new JLabel(profile.isMixed() ? "Switch prayers" : prayerName(prayers.get(0)));
			name.setFont(FontManager.getRunescapeBoldFont());
			name.setForeground(Color.WHITE);
			card.add(left(name));
		}
		if (profile.getNote() != null)
		{
			card.add(Box.createVerticalStrut(3));
			card.add(text(profile.getNote(), new Color(225, 225, 225)));
		}
		if (!profile.getMeleePrayers().isEmpty())
		{
			card.add(Box.createVerticalStrut(6));
			final JPanel melee = row();
			melee.add(plain("In melee range: ", ColorScheme.LIGHT_GRAY_COLOR));
			profile.getMeleePrayers().forEach(p -> melee.add(prayerIcon(p, 18)));
			card.add(left(melee));
			card.add(text(prayerName(profile.getMeleePrayers().get(0))
				+ (profile.getMeleeNote() != null ? ". " + profile.getMeleeNote() : ""), new Color(225, 225, 225)));
		}
		return fullWidth(card);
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
			warn.add(new Pill("Dragonfire", new Color(200, 110, 20), Color.WHITE));
			warn.add(plain(" bring antifire", ColorScheme.LIGHT_GRAY_COLOR));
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
		chip.add(left(plain(label, ColorScheme.LIGHT_GRAY_COLOR)));
		final JLabel big = new JLabel(value);
		big.setFont(FontManager.getRunescapeBoldFont());
		big.setForeground(Color.WHITE);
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
		final JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setBackground(have ? blend(GOOD, CARD, 0.15) : blend(BAD, CARD, 0.2));
		row.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 3, 0, 0, have ? GOOD : BAD), new EmptyBorder(2, 4, 2, 6)));
		row.add(icon, BorderLayout.WEST);
		row.add(text(capital(need.getName()), Color.WHITE, 72), BorderLayout.CENTER);
		final JPanel status = new JPanel(new java.awt.GridBagLayout());
		status.setOpaque(false);
		status.add(new Pill(have ? "Have" : "Missing", have ? GOOD : BAD, Color.BLACK));
		row.add(status, BorderLayout.EAST);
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
		content.add(Box.createVerticalStrut(3));
		content.add(clickable(sectionLine(name, isOpen), TAB, () -> toggle(name)));
		if (isOpen)
		{
			content.add(Box.createVerticalStrut(3));
		}
		return isOpen;
	}

	static JPanel sectionLine(String name, boolean isOpen)
	{
		final JPanel line = new JPanel(new BorderLayout());
		line.setOpaque(false);
		line.add(plain(name, isOpen ? ORANGE : Color.WHITE), BorderLayout.CENTER);
		line.add(plain(isOpen ? "-" : "+", ORANGE), BorderLayout.EAST);
		return line;
	}

	static JButton button(String text, Color background, Color foreground, Runnable action)
	{
		final JButton button = new JButton(text);
		button.setBackground(background);
		button.setForeground(foreground);
		button.setFont(FontManager.getRunescapeBoldFont());
		button.setFocusPainted(false);
		button.setBorder(new EmptyBorder(7, 8, 7, 8));
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.addActionListener(e -> action.run());
		return (JButton) fullWidth(button);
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
