package com.slayerroute;

import com.slayerroute.TaskWatcher.Change;
import java.util.List;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class TaskWatcherTest
{
	private final TaskWatcher watcher = new TaskWatcher();

	private static SlayerTask task(int target, int remaining)
	{
		return new SlayerTask(target, 0, 0, 6, remaining, "Task " + target, null);
	}

	@Test
	public void taskHeldAtLoginIsNotNew()
	{
		assertEquals(Change.NONE, watcher.update(task(1, 50)));
		assertEquals(Change.NONE, watcher.update(task(1, 49)));
	}

	@Test
	public void startAndFinish()
	{
		assertEquals(Change.NONE, watcher.update(null));
		assertEquals(Change.STARTED, watcher.update(task(1, 50)));
		assertEquals(Change.NONE, watcher.update(task(1, 1)));
		assertEquals(Change.FINISHED, watcher.update(null));
		assertEquals(Change.NONE, watcher.update(null));
	}

	@Test
	public void replacedOrRepeatedTaskIsNew()
	{
		watcher.update(task(1, 50));
		assertEquals(Change.STARTED, watcher.update(task(2, 50)));
		watcher.update(task(2, 3));
		assertEquals(Change.STARTED, watcher.update(task(2, 120)));
	}

	@Test
	public void relogDoesNotRepeatTheTask()
	{
		watcher.update(task(1, 50));
		watcher.reset();
		assertEquals(Change.NONE, watcher.update(task(1, 50)));
	}

	@Test
	public void arrival()
	{
		final Route route = new Route("", "", List.of(new WorldPoint(3200, 3200, 0)), null, null);
		assertTrue(route.hasArrived(new WorldPoint(3205, 3195, 0)));
		assertFalse(route.hasArrived(new WorldPoint(3220, 3200, 0)));
		assertFalse(route.hasArrived(new WorldPoint(3200, 3200, 1)));
	}
}
