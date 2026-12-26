package com.slayerroute;

import static com.slayerroute.GearPanel.BAD;
import static com.slayerroute.GearPanel.CARD;
import static com.slayerroute.GearPanel.CHIP;
import static com.slayerroute.GearPanel.GOOD;
import static com.slayerroute.GearPanel.ORANGE;
import static com.slayerroute.GearPanel.chip;
import static com.slayerroute.GearPanel.clickable;
import static com.slayerroute.GearPanel.column;
import static com.slayerroute.GearPanel.fullWidth;
import static com.slayerroute.GearPanel.left;
import static com.slayerroute.GearPanel.plain;
import static com.slayerroute.GearPanel.row;
import static com.slayerroute.GearPanel.text;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * The Tasks tab: whether the task is worth doing, how fast it goes, which task to pick from Mortimer, and the player's
 * own speed at every task. Must only be used on the Swing thread.
 */
class TasksPanel extends JPanel
{
	private static final String MORTIMER = "Mortimer: which task to pick";
	private static final String YOURS = "Your tasks";
	private static final Color PURPLE = new Color(150, 90, 200);

	private final TaskAdvice advice;
	private final Set<String> open = new HashSet<>(Set.of(YOURS));
	@Nullable
	private TaskTracker.View view;

	TasksPanel(TaskAdvice advice)
	{
		this.advice = advice;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		render();
	}

	void show(TaskTracker.View newView)
	{
		if (!newView.equals(view))
		{
			// Mortimer's list is what you need when you are about to choose one of his tasks
			final SlayerTask before = view == null ? null : view.getTask();
			if (before != null && newView.getTask() == null && before.getMasterId() == SlayerMaster.MORTIMER.getId())
			{
				open.add(MORTIMER);
			}
			view = newView;
			render();
		}
	}

	/**
	 * The player's numbers per task, the best XP first
	 */
	List<TaskTracker.Row> getRows()
	{
		return view == null ? List.of() : view.getRows();
	}

	private void render()
	{
		removeAll();
		final SlayerTask task = view == null ? null : view.getTask();
		if (task == null)
		{
			add(text("No Slayer task right now. Your speed at each task shows below.", ColorScheme.LIGHT_GRAY_COLOR, 145));
		}
		else
		{
			add(taskCard(task));
			add(Box.createVerticalStrut(5));
			add(numbers(task));
		}

		final Map<String, TaskTracker.Row> byKey = new HashMap<>();
		getRows().forEach(r -> byKey.put(GearData.key(r.getName()), r));
		if (section(MORTIMER))
		{
			addMortimer(byKey);
		}
		if (section(YOURS))
		{
			if (getRows().isEmpty())
			{
				add(text("Nothing yet. Kill a few monsters on a task and your XP and kills per hour show here.", ColorScheme.LIGHT_GRAY_COLOR, 145));
			}
			for (TaskTracker.Row r : getRows())
			{
				add(statRow(r));
				add(Box.createVerticalStrut(2));
			}
		}
		add(Box.createVerticalStrut(6));
		add(text("Advice is for the fastest XP and for money, based on the Old School RuneScape Wiki's task tables. Breaks over 5 minutes"
			+ " don't count in your times.", ColorScheme.MEDIUM_GRAY_COLOR, 145));
		revalidate();
		repaint();
	}

	private JComponent taskCard(SlayerTask task)
	{
		final TaskAdvice.Entry entry = advice.find(task.getName());
		final JPanel card = column();
		card.setOpaque(true);
		card.setBackground(CARD);
		card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 4, 0, 0, ORANGE), new EmptyBorder(7, 8, 7, 6)));
		card.add(left(bold(task.getName())));
		card.add(Box.createVerticalStrut(3));
		card.add(left(verdicts(task, entry)));
		if (entry != null && entry.getNote() != null)
		{
			card.add(Box.createVerticalStrut(3));
			card.add(text(entry.getNote(), new Color(225, 225, 225), 130));
		}
		if (task.getMasterId() == SlayerMaster.MORTIMER.getId())
		{
			card.add(Box.createVerticalStrut(4));
			if (entry != null && entry.getMortimerNote() != null)
			{
				card.add(text("Mortimer: " + entry.getMortimerNote(), new Color(205, 175, 235), 130));
			}
			card.add(text("Skipping his task costs 100 points, not 30.", ColorScheme.LIGHT_GRAY_COLOR, 130));
		}
		return fullWidth(card);
	}

	/**
	 * Small labels that say whether to do the task
	 */
	static JPanel verdicts(SlayerTask task, @Nullable TaskAdvice.Entry entry)
	{
		final JPanel tags = row();
		if (task.getMasterId() == SlayerMaster.MORTIMER.getId() && entry != null && entry.getMortimer() != null)
		{
			tags.add(mortimerPill(entry.getMortimer()));
			tags.add(Box.createHorizontalStrut(4));
		}
		if (entry != null && entry.getXp() != null)
		{
			tags.add(pill("XP", entry.getXp()));
			tags.add(Box.createHorizontalStrut(4));
		}
		if (entry != null && entry.getMoney() != null)
		{
			tags.add(pill("Money", entry.getMoney()));
		}
		if (tags.getComponentCount() == 0)
		{
			tags.add(new Pill(task.getTargetId() == SlayerTask.BOSS_TARGET ? "Boss: slow XP" : "No advice", CHIP, Color.WHITE));
		}
		return tags;
	}

	private static Pill pill(String goal, TaskAdvice.Verdict verdict)
	{
		switch (verdict)
		{
			case DO:
				return new Pill(goal + ": do", GOOD, Color.BLACK);
			case SKIP:
				return new Pill(goal + ": skip", ORANGE, Color.BLACK);
			default:
				return new Pill(goal + ": block", BAD, Color.WHITE);
		}
	}

	private static Pill mortimerPill(TaskAdvice.MortimerPick pick)
	{
		switch (pick)
		{
			case BEST:
				return new Pill("Top pick", GOOD, Color.BLACK);
			case OK:
				return new Pill("Fine", CHIP, Color.WHITE);
			case QUICK:
				return new Pill("Quick", PURPLE, Color.WHITE);
			case AVOID:
				return new Pill("Avoid", ORANGE, Color.BLACK);
			default:
				return new Pill("Avoid", BAD, Color.WHITE);
		}
	}

	private JComponent numbers(SlayerTask task)
	{
		final JPanel grid = new JPanel(new GridLayout(2, 2, 3, 3));
		grid.setOpaque(false);
		final TaskTracker.Row session = view.getSession();
		grid.add(chip("Kills left", String.valueOf(task.getRemaining()), ORANGE));
		grid.add(chip("Time left", view.getTimeLeft() <= 0 ? "-" : time(view.getTimeLeft()), ORANGE));
		grid.add(chip("Kills / hour", session.getKillsPerHour() <= 0 ? "-" : String.valueOf(Math.round(session.getKillsPerHour())), GearPanel.RANGED));
		grid.add(chip("XP / hour", session.getXpPerHour() <= 0 ? "-" : thousands(session.getXpPerHour()), GearPanel.MAGIC));
		return fullWidth(grid);
	}

	private void addMortimer(Map<String, TaskTracker.Row> byKey)
	{
		final int done = view == null ? 0 : view.getMortimerTasks();
		add(text(done >= 50 ? "He offers you three tasks. Pick the one highest in this list."
			: "He offers two tasks, and three once you finish 50 of his (" + done + " done). Pick the one highest in this list.",
			ColorScheme.LIGHT_GRAY_COLOR, 145));
		for (TaskAdvice.MortimerPick pick : TaskAdvice.MortimerPick.values())
		{
			add(Box.createVerticalStrut(6));
			add(left(plain(pick.getLabel(), pick == TaskAdvice.MortimerPick.BEST ? GOOD : pick == TaskAdvice.MortimerPick.QUICK
				? new Color(190, 150, 225) : pick == TaskAdvice.MortimerPick.OK ? Color.WHITE : ORANGE)));
			add(Box.createVerticalStrut(2));
			for (String name : advice.mortimer(pick))
			{
				final TaskAdvice.Entry entry = advice.find(name);
				final TaskTracker.Row mine = byKey.get(GearData.key(name));
				final JPanel line = new JPanel(new BorderLayout(4, 0));
				line.setBackground(CARD);
				line.setBorder(new EmptyBorder(3, 7, 3, 6));
				line.add(plain(name, Color.WHITE), BorderLayout.CENTER);
				if (mine != null && mine.getXpPerHour() > 0)
				{
					line.add(plain(thousands(mine.getXpPerHour()) + "/h", GearPanel.MAGIC), BorderLayout.EAST);
				}
				final String note = entry == null ? null : entry.getMortimerNote() != null ? entry.getMortimerNote() : entry.getNote();
				line.setToolTipText(note);
				add(fullWidth(line));
				add(Box.createVerticalStrut(1));
			}
		}
		add(Box.createVerticalStrut(4));
		add(text("Point at a task for the reason. A big XP modifier can make an \"avoid\" task worth it.", ColorScheme.LIGHT_GRAY_COLOR, 145));
	}

	private static JComponent statRow(TaskTracker.Row r)
	{
		final JPanel words = column();
		words.add(left(plain(r.getName(), Color.WHITE)));
		words.add(left(plain(r.getKills() + " kills, " + r.getFinished() + (r.getFinished() == 1 ? " task" : " tasks"),
			ColorScheme.LIGHT_GRAY_COLOR)));
		final JPanel speed = column();
		final JLabel xp = plain(r.getXpPerHour() <= 0 ? "-" : thousands(r.getXpPerHour()) + " XP/h", GearPanel.MAGIC);
		final JLabel kills = plain(r.getKillsPerHour() <= 0 ? "" : Math.round(r.getKillsPerHour()) + " kills/h", ColorScheme.LIGHT_GRAY_COLOR);
		xp.setAlignmentX(Component.RIGHT_ALIGNMENT);
		kills.setAlignmentX(Component.RIGHT_ALIGNMENT);
		speed.add(xp);
		speed.add(kills);
		final JPanel line = new JPanel(new BorderLayout(4, 0));
		line.setBackground(CARD);
		line.setBorder(new EmptyBorder(4, 7, 4, 6));
		line.add(words, BorderLayout.CENTER);
		line.add(speed, BorderLayout.EAST);
		return fullWidth(line);
	}

	private boolean section(String name)
	{
		final boolean isOpen = open.contains(name);
		add(Box.createVerticalStrut(5));
		add(clickable(GearPanel.sectionLine(name, isOpen), GearPanel.TAB, () ->
		{
			if (!open.remove(name))
			{
				open.add(name);
			}
			render();
		}));
		add(Box.createVerticalStrut(isOpen ? 4 : 0));
		return isOpen;
	}

	static String thousands(double number)
	{
		return number >= 1000 ? String.format(Locale.ENGLISH, number >= 100_000 ? "%.0fk" : "%.1fk", number / 1000) : String.valueOf(Math.round(number));
	}

	static String time(long ms)
	{
		final long minutes = Math.max(1, Math.round(ms / 60_000.0));
		return minutes < 60 ? minutes + "m" : minutes / 60 + "h " + minutes % 60 + "m";
	}

	private static JLabel bold(String text)
	{
		final JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setForeground(Color.WHITE);
		return label;
	}
}
