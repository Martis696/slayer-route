package com.slayerroute;

import static com.slayerroute.GearPanel.BAD;
import static com.slayerroute.GearPanel.CARD;
import static com.slayerroute.GearPanel.CHIP;
import static com.slayerroute.GearPanel.ORANGE;
import static com.slayerroute.GearPanel.button;
import static com.slayerroute.GearPanel.column;
import static com.slayerroute.GearPanel.fullWidth;
import static com.slayerroute.GearPanel.left;
import static com.slayerroute.GearPanel.plain;
import static com.slayerroute.GearPanel.text;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import javax.swing.Box;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;

/**
 * The plugin's side panel: a header, then the Route, Gear and Tasks tabs. Must only be used on the Swing thread.
 */
class SlayerRoutePanel extends PluginPanel
{
	private static final String ROUTE = "Route";
	private static final String GEAR = "Gear";
	private static final String TASKS = "Tasks";
	private static final Color TAB_OFF = new Color(44, 44, 50);
	private static final Color TASK_BAR = ORANGE;
	private static final Color GREEN = new Color(90, 190, 100);

	private final SlayerRoutePlugin plugin;
	private final GearPanel gear;
	private final TasksPanel tasks;
	private final TaskAdvice advice;
	private final JComponent shortestPathNotice;
	private final JPanel route = column();
	private final JPanel pages = new JPanel(new BorderLayout());
	private final JPanel routePage = new JPanel(new BorderLayout());
	private final JPanel gearPage = new JPanel(new BorderLayout());
	private final JPanel tasksPage = new JPanel(new BorderLayout());
	private final JLabel routeTab = new JLabel(ROUTE, SwingConstants.CENTER);
	private final JLabel gearTab = new JLabel(GEAR, SwingConstants.CENTER);
	private final JLabel tasksTab = new JLabel(TASKS, SwingConstants.CENTER);
	private final SoundToggle healthSound;
	private final SoundToggle prayerSound;
	private final SoundToggle superiorSound;
	private String shownTab = ROUTE;

	SlayerRoutePanel(SlayerRoutePlugin plugin, GearPanel gear, TaskAdvice advice, BufferedImage icon)
	{
		this.plugin = plugin;
		this.gear = gear;
		this.advice = advice;
		tasks = new TasksPanel(advice);
		gear.setUsualTasks(() -> TaskTracker.usual(tasks.getRows(), 8));
		healthSound = new SoundToggle("HP", "health", new Color(215, 70, 60), plugin::toggleHealthSound);
		prayerSound = new SoundToggle("Prayer", "prayer", new Color(70, 185, 205), plugin::togglePrayerSound);
		superiorSound = new SoundToggle("Superior", "superior", new Color(165, 95, 215), plugin::toggleSuperiorSound);
		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		final JPanel top = column();
		top.add(header(icon));
		top.add(Box.createVerticalStrut(6));

		final JPanel notice = column();
		notice.setOpaque(true);
		notice.setBackground(new Color(90, 25, 25));
		notice.setBorder(new EmptyBorder(6, 8, 6, 8));
		notice.add(text("Shortest Path is not turned on", Color.WHITE));
		notice.add(text("The route needs it to draw the path. Install Shortest Path from the Plugin Hub and turn it on.",
			ColorScheme.LIGHT_GRAY_COLOR));
		shortestPathNotice = fullWidth(notice);
		shortestPathNotice.setVisible(false);
		top.add(shortestPathNotice);

		final JPanel tabs = new JPanel(new GridLayout(1, 3, 3, 0));
		tabs.setOpaque(false);
		tabs.add(tab(routeTab, ROUTE));
		tabs.add(tab(gearTab, GEAR));
		tabs.add(tab(tasksTab, TASKS));
		top.add(fullWidth(tabs));
		top.add(Box.createVerticalStrut(5));
		add(top, BorderLayout.NORTH);

		route.add(text("Log in to see your Slayer task.", ColorScheme.LIGHT_GRAY_COLOR));
		routePage.setOpaque(false);
		routePage.add(route, BorderLayout.NORTH);
		gearPage.setOpaque(false);
		gearPage.add(gear, BorderLayout.NORTH);
		tasksPage.setOpaque(false);
		tasksPage.add(tasks, BorderLayout.NORTH);
		pages.setOpaque(false);
		add(pages, BorderLayout.CENTER);
		select(ROUTE);
	}

	private JComponent header(BufferedImage icon)
	{
		final JPanel banner = new JPanel(new BorderLayout(8, 0))
		{
			@Override
			protected void paintComponent(Graphics g)
			{
				final Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setPaint(new GradientPaint(0, 0, new Color(140, 28, 28), getWidth(), getHeight(), new Color(40, 16, 30)));
				g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
				// A thin orange line along the bottom
				g2.setColor(ORANGE);
				g2.fillRect(8, getHeight() - 2, getWidth() - 16, 2);
				g2.dispose();
			}
		};
		banner.setOpaque(false);
		banner.setBorder(new EmptyBorder(6, 9, 8, 6));
		banner.add(new JLabel(new ImageIcon(ImageUtil.resizeImage(icon, 24, 24))), BorderLayout.WEST);
		final JPanel words = column();
		final JLabel title = new JLabel("Marti's Slayer Route");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		words.add(left(title));
		words.add(Box.createVerticalStrut(3));
		final JPanel sounds = GearPanel.row();
		sounds.add(healthSound);
		sounds.add(Box.createHorizontalStrut(2));
		sounds.add(prayerSound);
		sounds.add(Box.createHorizontalStrut(2));
		sounds.add(superiorSound);
		words.add(left(sounds));
		banner.add(words, BorderLayout.CENTER);
		return fullWidth(banner);
	}

	private JComponent tab(JLabel label, String name)
	{
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setOpaque(true);
		label.setBorder(new EmptyBorder(5, 4, 5, 4));
		label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		label.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				select(name);
			}
		});
		return label;
	}

	private void select(String name)
	{
		shownTab = name;
		// Only the shown tab is added, so the panel is as tall as that tab and no taller
		pages.removeAll();
		pages.add(ROUTE.equals(name) ? routePage : GEAR.equals(name) ? gearPage : tasksPage, BorderLayout.NORTH);
		style(routeTab, ROUTE.equals(name));
		style(gearTab, GEAR.equals(name));
		style(tasksTab, TASKS.equals(name));
		revalidate();
		repaint();
	}

	private static void style(JLabel tab, boolean selected)
	{
		tab.setBackground(selected ? ORANGE : TAB_OFF);
		tab.setForeground(selected ? Color.BLACK : ColorScheme.LIGHT_GRAY_COLOR);
	}

	/**
	 * Show the Gear tab, for when the player looks something up from the Route tab
	 */
	void showGear()
	{
		if (!GEAR.equals(shownTab))
		{
			select(GEAR);
		}
	}

	GearPanel getGear()
	{
		return gear;
	}

	TasksPanel getTasks()
	{
		return tasks;
	}

	/**
	 * Show which warning sounds are on
	 */
	void setSounds(boolean health, boolean prayer, boolean superior)
	{
		superiorSound.setOn(superior);
		healthSound.setOn(health);
		prayerSound.setOn(prayer);
	}

	void setShortestPathMissing(boolean missing)
	{
		shortestPathNotice.setVisible(missing);
		revalidate();
		repaint();
	}

	/**
	 * @param chosen the place "Route to task" goes to
	 */
	void show(@Nullable SlayerTask task, List<Choice> choices, @Nullable Choice chosen)
	{
		route.removeAll();
		route.add(taskCard(task));
		route.add(Box.createVerticalStrut(8));

		route.add(button("Route to task", ORANGE, Color.BLACK, plugin::routeToTask));
		route.add(Box.createVerticalStrut(4));
		final JPanel pair = new JPanel(new GridLayout(1, 2, 4, 0));
		pair.setOpaque(false);
		pair.add(button("To master", CHIP, Color.WHITE, plugin::routeToMaster));
		pair.add(button("Stop", CHIP, Color.WHITE, plugin::stop));
		route.add(fullWidth(pair));

		if (task != null)
		{
			route.add(Box.createVerticalStrut(4));
			route.add(button("Prayers and gear", new Color(70, 45, 40), Color.WHITE, this::showGear));
			section("Places", choices.isEmpty() ? null : "Go remembers your pick");
			if (choices.isEmpty())
			{
				route.add(text("No checked place for this task yet.", ColorScheme.LIGHT_GRAY_COLOR));
			}
			for (Choice choice : choices)
			{
				route.add(placeCard(choice, choice.equals(chosen)));
				route.add(Box.createVerticalStrut(4));
			}
		}
		route.revalidate();
		route.repaint();
	}

	private JComponent taskCard(@Nullable SlayerTask task)
	{
		final JPanel inside = column();
		if (task == null)
		{
			inside.add(left(bold("No Slayer task", Color.WHITE)));
			inside.add(text("Get one from a Slayer master, then the way there shows here.", ColorScheme.LIGHT_GRAY_COLOR));
		}
		else
		{
			inside.add(left(plain("YOUR TASK", ORANGE)));
			inside.add(left(bold(task.getName(), Color.WHITE)));
			inside.add(left(plain(task.getRemaining() + " left" + (task.getAreaName() == null ? "" : " \u00b7 " + task.getAreaName()),
				ColorScheme.LIGHT_GRAY_COLOR)));
			inside.add(Box.createVerticalStrut(4));
			inside.add(left(TasksPanel.verdicts(task, advice.find(task.getName()))));
		}
		final JPanel card = new JPanel(new BorderLayout());
		card.setBackground(CARD);
		card.setBorder(new MatteBorder(0, 4, 0, 0, task == null ? ColorScheme.MEDIUM_GRAY_COLOR : TASK_BAR));
		final JPanel padded = new JPanel(new BorderLayout());
		padded.setOpaque(false);
		padded.setBorder(new EmptyBorder(7, 8, 7, 8));
		padded.add(inside, BorderLayout.CENTER);
		card.add(padded, BorderLayout.CENTER);
		return fullWidth(card);
	}

	private JComponent placeCard(Choice choice, boolean chosen)
	{
		final Places.Place place = choice.getPlace();
		final JPanel lines = column();
		lines.add(left(text(place.getName(), chosen ? ORANGE : Color.WHITE, 105)));
		final String facts = facts(place);
		if (!facts.isEmpty())
		{
			lines.add(text(facts, ColorScheme.LIGHT_GRAY_COLOR, 105));
		}
		if (!choice.isOpen())
		{
			lines.add(text("Needs " + String.join(", ", choice.getMissing()), BAD, 105));
		}
		if (place.getNote() != null)
		{
			lines.add(text(place.getNote(), ColorScheme.MEDIUM_GRAY_COLOR, 105));
		}

		final JLabel go = new JLabel("Go", SwingConstants.CENTER);
		go.setFont(FontManager.getRunescapeBoldFont());
		go.setOpaque(true);
		go.setBackground(chosen ? ORANGE : CHIP);
		go.setForeground(chosen ? Color.BLACK : Color.WHITE);
		go.setBorder(new EmptyBorder(4, 9, 4, 9));
		go.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		go.setToolTipText("Route here, and remember this place for the task");
		go.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				plugin.pick(place);
			}
		});
		final JPanel side = new JPanel(new BorderLayout());
		side.setOpaque(false);
		side.add(go, BorderLayout.NORTH);

		final Color bar = !choice.isOpen() ? BAD : chosen ? ORANGE : place.isWilderness() ? new Color(150, 60, 160) : GREEN;
		final JPanel card = new JPanel(new BorderLayout(6, 0));
		card.setBackground(chosen ? new Color(50, 42, 36) : CARD);
		card.setBorder(new javax.swing.border.CompoundBorder(new MatteBorder(0, 4, 0, 0, bar), new EmptyBorder(6, 7, 6, 6)));
		card.add(lines, BorderLayout.CENTER);
		card.add(side, BorderLayout.EAST);
		return fullWidth(card);
	}

	private void section(String name, @Nullable String detail)
	{
		route.add(Box.createVerticalStrut(12));
		final JPanel line = GearPanel.row();
		line.add(plain(name.toUpperCase(Locale.ENGLISH), ORANGE));
		if (detail != null)
		{
			line.add(plain("  " + detail, ColorScheme.MEDIUM_GRAY_COLOR));
		}
		route.add(left(line));
		route.add(Box.createVerticalStrut(4));
	}

	private static JLabel bold(String text, Color color)
	{
		final JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setForeground(color);
		return label;
	}

	private static String facts(Places.Place place)
	{
		final StringBuilder facts = new StringBuilder();
		append(facts, place.isWilderness() ? "Wilderness" : null);
		append(facts, place.getCombat());
		append(facts, "yes".equals(place.getCannon()) ? "cannon"
			: "no".equals(place.getCannon()) ? "no cannon" : null);
		append(facts, place.isInside() ? null : "route to entrance");
		return facts.toString();
	}

	private static void append(StringBuilder text, @Nullable String part)
	{
		if (part != null)
		{
			text.append(text.length() == 0 ? "" : ", ").append(part);
		}
	}
}
