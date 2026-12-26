package com.slayerroute;

import static com.slayerroute.GearPanel.BAD;
import static com.slayerroute.GearPanel.GOOD;
import static com.slayerroute.GearPanel.column;
import static com.slayerroute.GearPanel.fullWidth;
import static com.slayerroute.GearPanel.left;
import static com.slayerroute.GearPanel.plain;
import static com.slayerroute.GearPanel.row;
import static com.slayerroute.GearPanel.text;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

/**
 * The Tasks tab: whether the task is worth doing, how fast it goes, which task to pick from Mortimer, and the player's
 * own speed at every task. Must only be used on the Swing thread.
 */
class TasksPanel extends JPanel
{
	private final TaskAdvice advice;
	@Nullable
	private TaskTracker.View view;

	TasksPanel(TaskAdvice advice)
	{
		this.advice = advice;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(Look.PAPER);
		render();
	}

	void show(TaskTracker.View newView)
	{
		if (!newView.equals(view))
		{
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
			add(Look.title("No Slayer task"));
			add(Box.createVerticalStrut(4));
			add(text("Your speed at each task shows below.", Look.INK, 145));
		}
		else
		{
			addTask(task);
		}
		add(Box.createVerticalStrut(8));
		addMortimer();
		add(Box.createVerticalStrut(8));
		addHistory();
		add(Box.createVerticalStrut(6));
		add(text("Advice is for the fastest XP and for money, based on the Old School RuneScape Wiki's task tables. Breaks over 5 minutes"
			+ " don't count in your times.", Look.MUTED, 145));
		revalidate();
		repaint();
	}

	private void addTask(SlayerTask task)
	{
		final TaskAdvice.Entry entry = advice.find(task.getName());
		add(Look.title(task.getName()));
		add(Box.createVerticalStrut(3));
		add(left(verdicts(task, entry)));
		if (entry != null && entry.getNote() != null)
		{
			add(Box.createVerticalStrut(4));
			add(text(entry.getNote(), Look.INK, 145));
		}
		if (task.getMasterId() == SlayerMaster.MORTIMER.getId())
		{
			add(Box.createVerticalStrut(3));
			if (entry != null && entry.getMortimerNote() != null)
			{
				add(text("Mortimer: " + entry.getMortimerNote(), Look.INK, 145));
			}
			add(text("Skipping his task costs 100 points, not 30.", Look.MUTED, 145));
		}

		add(Box.createVerticalStrut(7));
		final int total = view.getTotal();
		final int done = total - task.getRemaining();
		final boolean known = total > 0 && done >= 0;
		add(fullWidth(Look.line(plain(known ? done + " of " + total + " killed" : task.getRemaining() + " left", Look.TITLE),
			plain(known ? task.getRemaining() + " left" : "", Look.MUTED))));
		if (known)
		{
			add(Box.createVerticalStrut(3));
			add(Look.progress((double) done / total));
		}
		add(Box.createVerticalStrut(8));
		add(numbers(task));
	}

	/**
	 * Small labels that say whether to do the task
	 */
	static JPanel verdicts(SlayerTask task, @Nullable TaskAdvice.Entry entry)
	{
		final JPanel tags = row();
		if (task.getMasterId() == SlayerMaster.MORTIMER.getId() && entry != null && entry.getMortimer() != null)
		{
			tags.add(new Pill("Mortimer: " + tier(entry.getMortimer()).toLowerCase(Locale.ENGLISH), color(entry.getMortimer())));
			tags.add(Box.createHorizontalStrut(4));
		}
		final TaskAdvice.Verdict xp = entry == null ? null : entry.getXp();
		final TaskAdvice.Verdict money = entry == null ? null : entry.getMoney();
		if (xp != null)
		{
			tags.add(pill("XP", xp));
		}
		if (money != null)
		{
			if (xp != null)
			{
				tags.add(Box.createHorizontalStrut(4));
			}
			tags.add(pill("Money", money));
		}
		if (tags.getComponentCount() == 0)
		{
			tags.add(new Pill(task.getTargetId() == SlayerTask.BOSS_TARGET ? "Boss: slow XP" : "No advice", Look.MUTED));
		}
		return tags;
	}

	private static Pill pill(String goal, TaskAdvice.Verdict verdict)
	{
		switch (verdict)
		{
			case DO:
				return new Pill(goal + ": do", Look.GOOD);
			case SKIP:
				return new Pill(goal + ": skip", Look.WARN);
			default:
				return new Pill(goal + ": block", Look.BAD);
		}
	}

	private static String tier(TaskAdvice.MortimerPick pick)
	{
		switch (pick)
		{
			case BEST:
				return "Best";
			case OK:
				return "Fine";
			case QUICK:
				return "Quick";
			case AVOID:
				return "Avoid";
			default:
				return "Block";
		}
	}

	private static Color color(TaskAdvice.MortimerPick pick)
	{
		switch (pick)
		{
			case BEST:
				return Look.GOOD;
			case OK:
				return Look.INK;
			case QUICK:
				return Look.BLUE;
			case AVOID:
				return Look.WARN;
			default:
				return Look.BAD;
		}
	}

	private JComponent numbers(SlayerTask task)
	{
		final TaskTracker.Row session = view.getSession();
		final int finished = getRows().stream().filter(r -> r.getName().equals(task.getName())).mapToInt(TaskTracker.Row::getFinished).sum();
		final JPanel grid = new JPanel(new GridLayout(2, 2));
		grid.setOpaque(false);
		grid.add(number("Kills per hour", session.getKillsPerHour() <= 0 ? "-" : String.valueOf(Math.round(session.getKillsPerHour())), 1, 1));
		grid.add(number("XP per hour", session.getXpPerHour() <= 0 ? "-" : thousands(session.getXpPerHour()), 1, 0));
		grid.add(number("Time left", view.getTimeLeft() <= 0 ? "-" : time(view.getTimeLeft()), 0, 1));
		grid.add(number("Tasks finished", String.valueOf(finished), 0, 0));
		return fullWidth(Look.box(null, grid));
	}

	private static JComponent number(String name, String value, int bottom, int right)
	{
		final JPanel cell = column();
		cell.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, bottom, right, Look.RIM), new EmptyBorder(5, 7, 5, 4)));
		cell.add(left(plain(name, Look.MUTED)));
		cell.add(Look.bold(value, Look.TITLE));
		return cell;
	}

	private void addMortimer()
	{
		final int done = view == null ? 0 : view.getMortimerTasks();
		final JPanel rows = column();
		for (TaskAdvice.MortimerPick pick : TaskAdvice.MortimerPick.values())
		{
			final List<String> names = advice.mortimer(pick);
			final StringBuilder list = new StringBuilder();
			final StringBuilder why = new StringBuilder("<html>");
			for (String name : names)
			{
				list.append(list.length() == 0 ? name : ", " + name.toLowerCase(Locale.ENGLISH));
				final TaskAdvice.Entry entry = advice.find(name);
				final String note = entry == null ? null : entry.getMortimerNote() != null ? entry.getMortimerNote() : entry.getNote();
				why.append("<b>").append(name).append("</b>").append(note == null ? "" : ": " + note.replace("&", "&amp;").replace("<", "&lt;")).append("<br>");
			}
			final Pill pill = new Pill(tier(pick), color(pick));
			pill.setHorizontalAlignment(SwingConstants.CENTER);
			pill.setPreferredSize(new Dimension(40, pill.getPreferredSize().height));
			final JPanel tag = new JPanel(new BorderLayout());
			tag.setOpaque(false);
			tag.add(pill, BorderLayout.NORTH);
			final JPanel row = new JPanel(new BorderLayout(7, 0));
			row.setOpaque(false);
			row.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(rows.getComponentCount() == 0 ? 0 : 1, 0, 0, 0, Look.BOX_HEAD), new EmptyBorder(5, 7, 5, 4)));
			row.add(tag, BorderLayout.WEST);
			row.add(text(list.toString(), Look.TITLE, 104), BorderLayout.CENTER);
			row.setToolTipText(why.append("</html>").toString());
			rows.add(fullWidth(row));
		}
		final JLabel tip = text((done >= 50 ? "He offers three tasks." : "He offers two tasks, three after 50 (" + done + " done).")
			+ " Point at a row for the reasons.", Look.MUTED, 138);
		tip.setBorder(new EmptyBorder(4, 7, 5, 4));
		rows.add(tip);
		add(fullWidth(Look.box(Look.bold("Mortimer's tasks", Look.ACCENT), rows)));
	}

	private void addHistory()
	{
		final JPanel rows = column();
		if (getRows().isEmpty())
		{
			final JLabel none = text("Nothing yet. Kill a few monsters on a task and your speed shows here.", Look.INK, 138);
			none.setBorder(new EmptyBorder(5, 7, 5, 4));
			rows.add(none);
		}
		else
		{
			rows.add(historyRow("Task", "Kills/h", "XP/h", Look.MUTED, 0));
			for (TaskTracker.Row r : getRows())
			{
				final JComponent row = historyRow(r.getName(), r.getKillsPerHour() <= 0 ? "-" : String.valueOf(Math.round(r.getKillsPerHour())),
					r.getXpPerHour() <= 0 ? "-" : thousands(r.getXpPerHour()), Look.TITLE, 1);
				row.setToolTipText(r.getName() + ": " + r.getKills() + " kills, " + r.getFinished() + (r.getFinished() == 1 ? " task" : " tasks") + " finished");
				rows.add(row);
			}
		}
		add(fullWidth(Look.box(Look.bold("Task history", Look.ACCENT), rows)));
	}

	private static JComponent historyRow(String name, String kills, String xp, Color color, int line)
	{
		final JPanel numbers = new JPanel(new GridLayout(1, 2));
		numbers.setOpaque(false);
		for (String number : new String[]{kills, xp})
		{
			final JLabel label = plain(number, color);
			label.setHorizontalAlignment(SwingConstants.RIGHT);
			numbers.add(label);
		}
		final JPanel row = Look.line(plain(name, color), numbers);
		numbers.setPreferredSize(new Dimension(88, row.getPreferredSize().height));
		row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(line, 0, 0, 0, Look.BOX_HEAD), new EmptyBorder(4, 7, 4, 7)));
		return fullWidth(row);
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
}
