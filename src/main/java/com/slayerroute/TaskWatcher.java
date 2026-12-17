package com.slayerroute;

import javax.annotation.Nullable;
import lombok.Getter;

/**
 * Notices when a task starts or ends by comparing it from tick to tick.
 */
class TaskWatcher
{
	enum Change
	{
		NONE,
		STARTED,
		FINISHED
	}

	@Getter
	@Nullable
	private SlayerTask task;
	private boolean synced;

	Change update(@Nullable SlayerTask current)
	{
		final SlayerTask previous = task;
		task = current;
		if (!synced)
		{
			// The task already held at login is not a new one
			synced = true;
			return Change.NONE;
		}
		if (current == null)
		{
			return previous == null ? Change.NONE : Change.FINISHED;
		}
		// The count only goes up when the same task is assigned again
		if (previous == null || !current.isSameAssignment(previous) || current.getRemaining() > previous.getRemaining())
		{
			return Change.STARTED;
		}
		return Change.NONE;
	}

	void reset()
	{
		task = null;
		synced = false;
	}
}
