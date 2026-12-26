package com.slayerroute;

import static com.slayerroute.GearPanel.clickable;
import static com.slayerroute.GearPanel.column;
import static com.slayerroute.GearPanel.fullWidth;
import static com.slayerroute.GearPanel.left;
import static com.slayerroute.GearPanel.plain;
import static com.slayerroute.GearPanel.text;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.border.EmptyBorder;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.PluginPanel;

/**
 * The plugin's side panel, a hunter's journal: ribbons for the Route, Gear and Tasks tabs at the top, the page in the
 * middle and the sound buttons at the bottom. Only the page scrolls. Must only be used on the Swing thread.
 */
class SlayerRoutePanel extends PluginPanel
{
	private static final String ROUTE = "Route";
	private static final String GEAR = "Gear";
	private static final String TASKS = "Tasks";
	private static final int STOP_SIZE = 38;
	/**
	 * Slayer's enchanted gem, for where the monsters are
	 */
	private static final int GEM = 4155;

	private final SlayerRoutePlugin plugin;
	private final GearPanel gear;
	private final TasksPanel tasks;
	private final TaskAdvice advice;
	private final ItemManager itemManager;
	private final JComponent shortestPathNotice;
	private final JPanel route = column();
	private final JPanel page = new JPanel(new BorderLayout());
	private final JScrollPane scroll;
	private final Look.Ribbon routeTab = new Look.Ribbon(ROUTE);
	private final Look.Ribbon gearTab = new Look.Ribbon(GEAR);
	private final Look.Ribbon tasksTab = new Look.Ribbon(TASKS);
	private final SoundToggle healthSound;
	private final SoundToggle prayerSound;
	private final SoundToggle superiorSound;
	private String shownTab = "";

	SlayerRoutePanel(SlayerRoutePlugin plugin, GearPanel gear, TaskAdvice advice, ItemManager itemManager)
	{
		// This panel scrolls its own page, so the ribbons and the sound buttons stay in view
		super(false);
		this.plugin = plugin;
		this.gear = gear;
		this.advice = advice;
		this.itemManager = itemManager;
		tasks = new TasksPanel(advice);
		gear.setUsualTasks(() -> TaskTracker.usual(tasks.getRows(), 8));
		healthSound = new SoundToggle("HP", "health", new Color(215, 70, 60), plugin::toggleHealthSound);
		prayerSound = new SoundToggle("Prayer", "prayer", new Color(70, 165, 190), plugin::togglePrayerSound);
		superiorSound = new SoundToggle("Superior", "superior", new Color(150, 90, 200), plugin::toggleSuperiorSound);
		setLayout(new BorderLayout());
		setBackground(Look.PAPER);

		final JPanel ribbons = new JPanel(new GridLayout(1, 3, 3, 0));
		ribbons.setBackground(Look.PAPER);
		ribbons.setBorder(new EmptyBorder(0, 8, 0, 8));
		ribbons.add(tab(routeTab, ROUTE));
		ribbons.add(tab(gearTab, GEAR));
		ribbons.add(tab(tasksTab, TASKS));
		add(ribbons, BorderLayout.NORTH);

		final JPanel words = column();
		words.add(text("Shortest Path is not turned on", Look.TITLE, 140));
		words.add(text("The route needs it to draw the path. Install Shortest Path from the Plugin Hub and turn it on.", Look.INK, 140));
		final JPanel notice = new JPanel(new BorderLayout());
		notice.setBackground(new Color(84, 32, 26));
		notice.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(150, 60, 48)), new EmptyBorder(6, 7, 6, 7)));
		notice.add(words, BorderLayout.CENTER);
		shortestPathNotice = new JPanel(new BorderLayout());
		shortestPathNotice.setOpaque(false);
		shortestPathNotice.setBorder(new EmptyBorder(0, 0, 8, 0));
		shortestPathNotice.add(notice, BorderLayout.CENTER);
		shortestPathNotice.setVisible(false);

		page.setBackground(Look.PAPER);
		page.setBorder(new EmptyBorder(8, 10, 10, 10));
		final JPanel north = new Page();
		north.add(page, BorderLayout.NORTH);
		scroll = new JScrollPane(north);
		scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getViewport().setBackground(Look.PAPER);
		add(scroll, BorderLayout.CENTER);

		final JPanel sounds = GearPanel.row();
		sounds.add(healthSound);
		sounds.add(Box.createHorizontalStrut(4));
		sounds.add(prayerSound);
		sounds.add(Box.createHorizontalStrut(4));
		sounds.add(superiorSound);
		final JPanel foot = new JPanel(new BorderLayout());
		foot.setBackground(Look.PAPER);
		foot.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Look.RIM), new EmptyBorder(5, 10, 6, 6)));
		foot.add(sounds, BorderLayout.CENTER);
		add(foot, BorderLayout.SOUTH);

		route.add(text("Log in to see your Slayer task.", Look.INK, 145));
		select(ROUTE);
	}

	/**
	 * Without a height of its own, like RuneLite's scrolling panels, so a long page can't stretch the window
	 */
	@Override
	public Dimension getPreferredSize()
	{
		return new Dimension(PANEL_WIDTH + SCROLLBAR_WIDTH, 0);
	}

	private JComponent tab(Look.Ribbon ribbon, String name)
	{
		ribbon.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		ribbon.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				select(name);
			}
		});
		return ribbon;
	}

	private void select(String name)
	{
		if (name.equals(shownTab))
		{
			return;
		}
		shownTab = name;
		// Only the shown tab is added, so the page is as tall as that tab and no taller
		page.removeAll();
		page.add(shortestPathNotice, BorderLayout.NORTH);
		page.add(ROUTE.equals(name) ? route : GEAR.equals(name) ? gear : tasks, BorderLayout.CENTER);
		routeTab.setSelected(ROUTE.equals(name));
		gearTab.setSelected(GEAR.equals(name));
		tasksTab.setSelected(TASKS.equals(name));
		scroll.getVerticalScrollBar().setValue(0);
		revalidate();
		repaint();
	}

	/**
	 * Show the Gear tab, for when the player looks something up from the Route tab
	 */
	void showGear()
	{
		select(GEAR);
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
	 * @param chosen the place the trail goes to
	 */
	void show(@Nullable SlayerTask task, List<Choice> choices, @Nullable Choice chosen)
	{
		route.removeAll();
		if (task == null)
		{
			route.add(Look.title("No Slayer task"));
			route.add(Box.createVerticalStrut(4));
			route.add(text("Get one from a Slayer master, then the trail to it shows here.", Look.INK, 145));
			route.add(Box.createVerticalStrut(8));
			route.add(buttons("Trail to master", plugin::routeToMaster));
		}
		else
		{
			addTask(task);
			route.add(Look.rule());
			if (chosen != null)
			{
				addTrail(chosen);
			}
			else if (choices.isEmpty())
			{
				route.add(text("No checked place for this task yet.", Look.INK, 145));
			}
			route.add(Box.createVerticalStrut(8));
			route.add(buttons("Follow the trail", plugin::routeToTask));
			addOthers(choices, chosen);
			route.add(Look.rule());
			route.add(link(Look.bold("Back to Slayer master", Look.ACCENT), Look.GOOD, plugin::routeToMaster, "Show the way to your Slayer master"));
		}
		route.revalidate();
		route.repaint();
	}

	private void addTask(SlayerTask task)
	{
		route.add(Look.title(task.getName()));
		route.add(Box.createVerticalStrut(2));
		final JComponent verdicts = TasksPanel.verdicts(task, advice.find(task.getName()));
		final String left = task.getRemaining() + " left to slay";
		if (task.getAreaName() == null && task.getMasterId() != SlayerMaster.MORTIMER.getId())
		{
			route.add(left(Look.line(plain(left, Look.INK), verdicts)));
		}
		else
		{
			// Konar's area and Mortimer's advice need the room
			route.add(text(left + (task.getAreaName() == null ? "" : ", only in " + task.getAreaName()), Look.INK, 145));
			route.add(Box.createVerticalStrut(3));
			route.add(left(verdicts));
		}
	}

	private JComponent buttons(String go, Runnable action)
	{
		final JPanel buttons = new JPanel(new BorderLayout(6, 0));
		buttons.setOpaque(false);
		buttons.add(Look.action(go, action), BorderLayout.CENTER);
		buttons.add(GearPanel.button("Stop", GearPanel.CHIP, Look.TITLE, plugin::stop), BorderLayout.EAST);
		return fullWidth(buttons);
	}

	/**
	 * The way to the chosen place, one stop under the other
	 */
	private void addTrail(Choice choice)
	{
		final Places.Place place = choice.getPlace();
		boolean bendRight = true;
		for (String step : Trail.steps(place.getUsual()))
		{
			route.add(stop(Trail.icon(step), text(step, Look.ACCENT, 108), null));
			route.add(Look.dashes(STOP_SIZE / 2, bendRight));
			bendRight = !bendRight;
		}
		final JPanel words = column();
		words.add(text(place.getName(), Look.ACCENT, 90));
		words.add(text(facts(place), Look.INK, 90));
		if (!choice.isOpen())
		{
			words.add(text("Needs " + String.join(", ", choice.getMissing()), Look.BAD, 90));
		}
		route.add(stop(GEM, words, Look.title("X")));
		if (place.getNote() != null)
		{
			route.add(Box.createVerticalStrut(4));
			route.add(text(place.getNote(), Look.MUTED, 145));
		}
	}

	private JComponent stop(int item, JComponent words, @Nullable JComponent mark)
	{
		final Look.Round icon = new Look.Round(STOP_SIZE, false, false);
		itemManager.getImage(item).addTo(icon);
		final JPanel stop = new JPanel(new BorderLayout(8, 0));
		stop.setOpaque(false);
		stop.add(middle(icon), BorderLayout.WEST);
		stop.add(middleLeft(words), BorderLayout.CENTER);
		if (mark != null)
		{
			mark.setForeground(Look.BAD);
			mark.setToolTipText("Your monsters are here");
			stop.add(mark, BorderLayout.EAST);
		}
		return fullWidth(stop);
	}

	private static JComponent middle(JComponent inside)
	{
		final JPanel panel = new JPanel(new GridBagLayout());
		panel.setOpaque(false);
		panel.add(inside);
		return panel;
	}

	private static JComponent middleLeft(JComponent inside)
	{
		final JPanel panel = column();
		panel.add(Box.createVerticalGlue());
		panel.add(left(inside));
		panel.add(Box.createVerticalGlue());
		return panel;
	}

	private void addOthers(List<Choice> choices, @Nullable Choice chosen)
	{
		boolean first = true;
		for (Choice choice : choices)
		{
			if (choice.equals(chosen))
			{
				continue;
			}
			if (first)
			{
				route.add(Look.rule());
				route.add(Look.bold(chosen == null ? "Hunting grounds" : "Other hunting grounds", Look.ACCENT));
				route.add(Box.createVerticalStrut(2));
				first = false;
			}
			final Places.Place place = choice.getPlace();
			final JPanel words = column();
			words.add(text(place.getName(), Look.TITLE, 118));
			words.add(text(facts(place), Look.MUTED, 118));
			if (!choice.isOpen())
			{
				words.add(text("Needs " + String.join(", ", choice.getMissing()), Look.BAD, 118));
			}
			if (place.getNote() != null)
			{
				words.add(text(place.getNote(), Look.MUTED, 118));
			}
			route.add(link(words, choice.isOpen() && !place.isWilderness() ? Look.GOOD : Look.BAD, () -> plugin.pick(place),
				"Route here, and remember this place for the task"));
		}
	}

	/**
	 * A line that does something when clicked
	 */
	private static JComponent link(JComponent words, Color color, Runnable action, String tip)
	{
		final JPanel link = clickable(Look.line(words, Look.bold("go", color)), Look.PAPER, action);
		link.setBorder(new EmptyBorder(3, 0, 3, 2));
		link.setToolTipText(tip);
		return fullWidth(link);
	}

	private static String facts(Places.Place place)
	{
		final StringBuilder facts = new StringBuilder();
		append(facts, place.isWilderness() ? "wilderness" : null);
		append(facts, place.getCombat());
		append(facts, "yes".equals(place.getCannon()) ? "cannon"
			: "no".equals(place.getCannon()) ? "no cannon" : null);
		append(facts, place.isInside() ? null : "route to entrance");
		return facts.length() == 0 ? "" : Character.toUpperCase(facts.charAt(0)) + facts.substring(1);
	}

	private static void append(StringBuilder text, @Nullable String part)
	{
		if (part != null)
		{
			text.append(text.length() == 0 ? "" : ", ").append(part);
		}
	}

	/**
	 * Always as wide as the space there is, so nothing ends up under the scroll bar
	 */
	private static class Page extends JPanel implements Scrollable
	{
		Page()
		{
			super(new BorderLayout());
			setBackground(Look.PAPER);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction)
		{
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction)
		{
			return Math.max(16, visible.height - 32);
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}
}
