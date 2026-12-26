package com.slayerroute;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Skill;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;

/**
 * Keeps kills, XP and time per task for each account and fills the Tasks tab. Registered on the event bus by
 * {@link SlayerRoutePlugin} while the plugin is on.
 */
@Slf4j
@Singleton
class TaskTracker
{
	/**
	 * Levels and task arrive over the first ticks after login
	 */
	private static final int SETTLE_TICKS = 4;

	/**
	 * One task's numbers, for the panel
	 */
	@Value
	static class Row
	{
		String name;
		int finished;
		int kills;
		double killsPerHour;
		double xpPerHour;
	}

	/**
	 * Everything the Tasks tab shows
	 */
	@Value
	static class View
	{
		@Nullable
		SlayerTask task;
		Row session;
		long timeLeft;
		/**
		 * The best XP per hour first
		 */
		List<Row> rows;
		int mortimerTasks;
		/**
		 * How many the task was for when it was given, 0 when not known
		 */
		int total;
	}

	@Inject
	private Client client;

	@Inject
	private ConfigManager configManager;

	@Inject
	private TaskReader taskReader;

	@Inject
	private Gson gson;

	// Only touched on the client thread
	private TaskStats stats = new TaskStats();
	private int ticks;
	@Nullable
	private SlayerTask shown;
	@Nullable
	private volatile TasksPanel panel;

	void startUp(TasksPanel tasksPanel)
	{
		panel = tasksPanel;
	}

	void shutDown()
	{
		panel = null;
	}

	/**
	 * Call on the client thread
	 */
	void reset()
	{
		stats.leave();
		ticks = 0;
		shown = null;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			reset();
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (++ticks < SETTLE_TICKS)
		{
			return;
		}
		final boolean first = ticks == SETTLE_TICKS;
		if (first)
		{
			load();
		}
		final SlayerTask task = taskReader.read();
		final boolean changed = stats.update(task == null ? null : task.getName(), task == null ? 0 : task.getRemaining(),
			client.getSkillExperience(Skill.SLAYER), System.currentTimeMillis());
		if (changed)
		{
			configManager.setRSProfileConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.TASK_STATS, gson.toJson(stats));
		}
		if (first || changed || !Objects.equals(task, shown))
		{
			shown = task;
			show(task);
		}
	}

	private void load()
	{
		stats = new TaskStats();
		final String saved = configManager.getRSProfileConfiguration(SlayerRouteConfig.GROUP, SlayerRouteConfig.TASK_STATS);
		if (saved == null)
		{
			return;
		}
		try
		{
			final TaskStats read = gson.fromJson(saved, TaskStats.class);
			if (read != null && read.getRecords() != null)
			{
				stats = read;
			}
		}
		catch (JsonSyntaxException e)
		{
			log.warn("Couldn't read the saved task stats", e);
		}
	}

	private void show(@Nullable SlayerTask task)
	{
		final TasksPanel target = panel;
		if (target == null)
		{
			return;
		}
		final List<Row> rows = new ArrayList<>();
		for (Map.Entry<String, TaskStats.Rec> e : stats.getRecords().entrySet())
		{
			rows.add(row(e.getKey(), e.getValue()));
		}
		rows.sort(Comparator.comparingDouble(Row::getXpPerHour).reversed());
		final View view = new View(task, row(task == null ? "" : task.getName(), stats.getSession()),
			task == null ? 0 : stats.timeLeft(task.getName(), task.getRemaining()), rows,
			client.getVarpValue(VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED),
			client.getVarpValue(VarPlayerID.SLAYER_COUNT_ORIGINAL));
		SwingUtilities.invokeLater(() -> target.show(view));
	}

	private static Row row(String name, TaskStats.Rec rec)
	{
		return new Row(name, rec.getFinished(), rec.getKills(), rec.killsPerHour(), rec.xpPerHour());
	}

	/**
	 * The tasks killed the most, for "my usual tasks"
	 */
	static List<String> usual(List<Row> rows, int most)
	{
		return rows.stream()
			.sorted(Comparator.comparingInt(Row::getKills).reversed())
			.limit(most)
			.map(Row::getName)
			.collect(Collectors.toList());
	}
}
