package com.slayerroute;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
		lastAdvice = advice;
		content.removeAll();
		if (advice.isPreview() && advice.isHasTask())
		{
			content.add(button("Back to my task", CHIP, Color.WHITE, () -> plugin.lookUp(null, 0)));
			content.add(Box.createVerticalStrut(6));
		}

		final GearData.TaskInfo info = advice.getInfo();
		if (advice.getTaskName() == null)
		{
			content.add(text("No Slayer task. Search above to look up any task, monster or boss.", ColorScheme.LIGHT_GRAY_COLOR));
		}
		else
		{
			content.add(taskCard(advice));
			if (info == null)
			{
				content.add(Box.createVerticalStrut(6));
				content.add(text("No advice for this task yet.", ColorScheme.LIGHT_GRAY_COLOR));
			}
			else
			{
				addTask(advice, info);
			}
		}

		content.add(Box.createVerticalStrut(12));
		content.add(text(advice.getBankSaved() == 0
			? "Open your bank once so the must-have check and gear finder know what you own. Until then they only see what you carry."
			: "Bank checked " + new SimpleDateFormat("d MMM HH:mm", Locale.ENGLISH).format(new Date(advice.getBankSaved()))
				+ ". Open your bank to update.", ColorScheme.MEDIUM_GRAY_COLOR));
		content.add(Box.createVerticalStrut(4));
		content.add(text("Monster, item and prayer data: Old School RuneScape Wiki (CC BY-NC-SA 3.0), through Slayer Companion and Best Gear Setup. Damage formulas from the wiki.",
			ColorScheme.MEDIUM_GRAY_COLOR));
		content.revalidate();
		content.repaint();
	}

	private JComponent taskCard(Advice advice)
	{
		final JPanel card = column();
		card.setBackground(CARD);
		card.setOpaque(true);
		card.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 4, 0, 0, advice.isPreview() ? MAGIC : ORANGE),
			new EmptyBorder(8, 10, 8, 8)));
		final JLabel title = new JLabel(advice.getTaskName());
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		card.add(left(title));
		card.add(Box.createVerticalStrut(4));
		final JPanel tags = row();
		tags.add(advice.isPreview() ? new Pill("Looking up", MAGIC, Color.WHITE) : new Pill("Your task", ORANGE, Color.BLACK));
		if (advice.getRemaining() > 0)
		{
			tags.add(Box.createHorizontalStrut(4));
			tags.add(new Pill(advice.getRemaining() + " left", CHIP, Color.WHITE));
		}
		card.add(left(tags));
		return fullWidth(card);
	}

	private void addTask(Advice advice, GearData.TaskInfo info)
	{
		final List<GearData.Variant> variants = info.getVariants();
		final GearData.Variant chosen = variants.isEmpty() ? null : variants.get(advice.getVariant());
		if (variants.size() > 1)
		{
			section("Versions", "click one for its own advice");
			for (int i = 0; i < variants.size(); i++)
			{
				content.add(variantRow(variants.get(i), i, i == advice.getVariant()));
				content.add(Box.createVerticalStrut(3));
			}
		}

		final GearData.Profile profile = chosen != null ? chosen : info;
		final String who = chosen != null ? chosen.getName() : info.getName();
		section("Prayer", who);
		content.add(prayerCard(profile));

		section("Weakness", null);
		content.add(weakness(profile));

		if (!info.getRequired().isEmpty())
		{
			section("Must bring", "bank, inventory and worn");
			for (GearData.Required need : advice.getHave())
			{
				content.add(requiredRow(need, true));
				content.add(Box.createVerticalStrut(3));
			}
			for (GearData.Required need : advice.getMissing())
			{
				content.add(requiredRow(need, false));
				content.add(Box.createVerticalStrut(3));
			}
		}

		addGear(advice, who);
		content.add(Box.createVerticalStrut(6));
		if (advice.isBestGearActive() && chosen != null)
		{
			content.add(button("Compare in Best Gear Setup", CHIP, Color.WHITE, plugin::findBestGear));
			content.add(Box.createVerticalStrut(4));
		}
		content.add(button("Open on the wiki", CHIP, Color.WHITE,
			() -> LinkBrowser.browse(WIKI + URLEncoder.encode(who, StandardCharsets.UTF_8))));
	}

	private void addGear(Advice advice, String who)
	{
		section("Best gear you own", null);
		final Map<CombatStyle, DpsCalc.Result> gear = advice.getGear();
		if (advice.isGearLoading() || gear == null)
		{
			content.add(text("Working out the best gear you own\u2026", ColorScheme.LIGHT_GRAY_COLOR));
			return;
		}
		if (gear.isEmpty())
		{
			content.add(text(advice.getBankSaved() == 0
				? "Open your bank once so the gear finder knows what you own."
				: "No weapon you own and can wield was found.", ColorScheme.LIGHT_GRAY_COLOR));
			return;
		}

		// Keep the player's chosen tab while it still has an outfit, else show the style with the most damage
		if (!who.equals(styleFor) || shownStyle == null || !gear.containsKey(shownStyle))
		{
			shownStyle = gear.values().stream().max(java.util.Comparator.comparingDouble(DpsCalc.Result::getDps)).get().getStyle();
			styleFor = who;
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
		final JPanel stats = new JPanel(new java.awt.GridLayout(2, 2, 3, 3));
		stats.setOpaque(false);
		stats.add(chip("Damage per sec", String.format(Locale.ENGLISH, "%.2f", shown.getDps()), accent));
		stats.add(chip("Max hit", String.valueOf(shown.getMaxHit()), accent));
		stats.add(chip("Hit chance", Math.round(shown.getAccuracy() * 100) + "%", accent));
		stats.add(chip("Attack speed", String.format(Locale.ENGLISH, "%.1fs", shown.getSpeed() * 0.6), accent));
		content.add(fullWidth(stats));
		content.add(Box.createVerticalStrut(4));
		content.add(text((shownStyle == CombatStyle.MAGIC ? "Cast: " : "Style: ") + shown.getHow(), Color.WHITE));
		content.add(Box.createVerticalStrut(4));

		for (Map.Entry<Integer, OwnedItem> worn : new java.util.TreeMap<>(shown.getGear()).entrySet())
		{
			content.add(gearRow(worn.getKey(), worn.getValue(), accent));
			content.add(Box.createVerticalStrut(2));
		}

		content.add(Box.createVerticalStrut(4));
		content.add(text("Worked out from your real levels" + (advice.getBoosts() == Boosts.NONE ? " with no boosts"
				: advice.getBoosts() == Boosts.POTIONS ? " with potion boosts" : " with potions and the best offensive prayer")
				+ " (change it in the plugin settings), as if on task. Not counted: special attacks, Void, set effects"
				+ " and most unique weapon effects.", ColorScheme.MEDIUM_GRAY_COLOR));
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
			off.setBorder(new EmptyBorder(5, 4, 5, 4));
			off.add(inside, BorderLayout.CENTER);
			off.setToolTipText("You don't own a " + style.getLabel().toLowerCase(Locale.ENGLISH) + " weapon you can use");
			return off;
		}
		final JPanel tab = clickable(inside, selected ? accent : CARD, () ->
		{
			shownStyle = style;
			styleFor = who;
			if (lastAdvice != null)
			{
				show(lastAdvice);
			}
		});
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

	private static Color styleColor(CombatStyle style)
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

		final JPanel panel = clickable(line, selected ? SELECTED : CARD, () -> plugin.selectVariant(index));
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

	private void section(String name, String detail)
	{
		content.add(Box.createVerticalStrut(12));
		final JPanel line = row();
		final JLabel label = new JLabel(name.toUpperCase(Locale.ENGLISH));
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(ORANGE);
		line.add(label);
		if (detail != null)
		{
			line.add(plain("  " + detail, ColorScheme.MEDIUM_GRAY_COLOR));
		}
		content.add(left(line));
		content.add(Box.createVerticalStrut(4));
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

	private static Color blend(Color a, Color b, double amount)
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
