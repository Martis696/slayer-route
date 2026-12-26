package com.slayerroute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import org.junit.Test;

public class TaskStatsTest
{
	private static final long MIN = 60_000;

	@Test
	public void countsKillsXpAndTime()
	{
		final TaskStats stats = new TaskStats();
		stats.update("Gargoyles", 100, 1000, 0);
		// The first kill starts the clock, so its own time isn't known
		assertTrue(stats.update("Gargoyles", 99, 1105, MIN));
		for (int i = 1; i <= 10; i++)
		{
			stats.update("Gargoyles", 99 - i, 1105 + 105 * i, MIN + i * MIN);
		}
		final TaskStats.Rec rec = stats.getRecords().get("Gargoyles");
		assertEquals(11, rec.getKills());
		assertEquals(11 * 105, rec.getXp());
		assertEquals(60, rec.killsPerHour(), 1e-6);
		assertEquals(6300, rec.xpPerHour(), 1e-6);
		assertEquals(89 * MIN, stats.timeLeft("Gargoyles", 89));
	}

	@Test
	public void breaksDoNotCount()
	{
		final TaskStats stats = new TaskStats();
		stats.update("Ankou", 50, 0, 0);
		stats.update("Ankou", 49, 65, MIN);
		stats.update("Ankou", 48, 130, 2 * MIN);
		stats.update("Ankou", 47, 195, 62 * MIN);
		assertEquals(3, stats.getRecords().get("Ankou").getKills());
		assertEquals(60, stats.getRecords().get("Ankou").killsPerHour(), 1e-6);
	}

	@Test
	public void finishedAndSkippedTasksDiffer()
	{
		final TaskStats stats = new TaskStats();
		stats.update("Ankou", 2, 100, 0);
		stats.update("Ankou", 1, 165, 1000);
		assertTrue(stats.update(null, 0, 230, 2000));
		assertEquals(1, stats.getRecords().get("Ankou").getFinished());
		assertEquals(2, stats.getRecords().get("Ankou").getKills());

		stats.update("Trolls", 120, 230, 3000);
		stats.update("Dust devils", 150, 230, 4000);
		assertNull(stats.getRecords().get("Trolls"));
	}

	@Test
	public void survivesSaving()
	{
		final TaskStats stats = new TaskStats();
		stats.update("Ankou", 5, 0, 0);
		stats.update("Ankou", 4, 65, 1000);
		stats.update("Ankou", 3, 130, 2000);
		final TaskStats read = new Gson().fromJson(new Gson().toJson(stats), TaskStats.class);
		assertEquals(2, read.getRecords().get("Ankou").getKills());
		read.update("Ankou", 3, 130, 5000);
		read.update("Ankou", 2, 195, 6000);
		assertEquals(3, read.getRecords().get("Ankou").getKills());
	}
}
