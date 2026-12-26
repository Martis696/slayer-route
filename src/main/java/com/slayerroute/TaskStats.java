package com.slayerroute;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import lombok.Getter;

/**
 * Kills, Slayer XP and time per task. Only time between kills counts, and not when it is longer than a break, so
 * banking for a minute counts but going away doesn't.
 */
class TaskStats
{
	static final long BREAK_MS = 5 * 60_000L;
	/**
	 * A task that ends with this few kills left was finished rather than skipped
	 */
	private static final int LAST_KILLS = 3;

	@Getter
	static class Rec
	{
		private int finished;
		private int kills;
		private long xp;
		/**
		 * Kills and XP that {@link #timedMs} covers
		 */
		private int timedKills;
		private long timedXp;
		private long timedMs;

		double killsPerHour()
		{
			return timedMs <= 0 ? 0 : timedKills * 3_600_000.0 / timedMs;
		}

		double xpPerHour()
		{
			return timedMs <= 0 ? 0 : timedXp * 3_600_000.0 / timedMs;
		}

		private void add(int newKills, long newXp, long ms)
		{
			kills += newKills;
			xp += newXp;
			if (ms > 0 && ms <= BREAK_MS)
			{
				timedKills += newKills;
				timedXp += newXp;
				timedMs += ms;
			}
		}
	}

	/**
	 * By task name
	 */
	@Getter
	private Map<String, Rec> records = new LinkedHashMap<>();
	/**
	 * This task alone, since it was first seen
	 */
	@Getter
	private transient Rec session = new Rec();
	@Nullable
	private transient String name;
	private transient int remaining;
	private transient long lastXp;
	private transient long lastKill;

	/**
	 * Call each game tick
	 *
	 * @param taskName null without a task
	 * @param xp       Slayer XP
	 * @return whether a record changed
	 */
	boolean update(@Nullable String taskName, int left, long xp, long now)
	{
		boolean changed = false;
		if (name != null && !name.equals(taskName))
		{
			if (remaining <= LAST_KILLS && xp > lastXp)
			{
				kill(remaining, xp, now);
				records.get(name).finished++;
				changed = true;
			}
			name = null;
		}
		if (taskName == null)
		{
			return changed;
		}
		if (name == null || left > remaining)
		{
			if (name != null && remaining <= LAST_KILLS && xp > lastXp)
			{
				// The same task again, handed out in the same tick
				kill(remaining, xp, now);
				records.get(name).finished++;
				changed = true;
			}
			name = taskName;
			remaining = left;
			lastXp = xp;
			lastKill = 0;
			session = new Rec();
			return changed;
		}
		if (left < remaining)
		{
			kill(remaining - left, xp, now);
			remaining = left;
			return true;
		}
		return changed;
	}

	private void kill(int kills, long xp, long now)
	{
		final long gained = Math.max(0, xp - lastXp);
		final long ms = lastKill == 0 ? 0 : now - lastKill;
		records.computeIfAbsent(name, n -> new Rec()).add(kills, gained, ms);
		session.add(kills, gained, ms);
		lastXp = xp;
		lastKill = now;
	}

	/**
	 * Forget the task in progress, for another account
	 */
	void leave()
	{
		name = null;
	}

	/**
	 * Milliseconds the rest of the task takes at the player's usual speed, or 0 when not known
	 */
	long timeLeft(String taskName, int left)
	{
		final Rec rec = session.timedKills >= 5 ? session : records.get(taskName);
		return rec == null || rec.timedKills < 5 ? 0 : (long) (left * (double) rec.timedMs / rec.timedKills);
	}
}
