package com.slayerroute;

import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import lombok.Value;

/**
 * Everything the panel shows. Made on the client thread, shown on the Swing thread.
 */
@Value
class Advice
{
	/**
	 * Null when there is no task and none is looked up
	 */
	@Nullable
	String taskName;
	/**
	 * Null when the task is not in the data
	 */
	@Nullable
	GearData.TaskInfo info;
	/**
	 * Whether this is a looked-up task, not the current one
	 */
	boolean preview;
	/**
	 * Kills left on the current task, 0 when looking one up
	 */
	int remaining;
	int variant;
	List<GearData.Required> have;
	List<GearData.Required> missing;
	/**
	 * When the bank was last seen, in epoch milliseconds, or 0 when never
	 */
	long bankSaved;
	boolean bestGearActive;
	/**
	 * Whether the player has a task the panel could go back to
	 */
	boolean hasTask;
	/**
	 * Best outfit from owned items for each style that has a usable weapon
	 */
	@Nullable
	Map<CombatStyle, DpsCalc.Result> gear;
	/**
	 * Whether the gear search is still running
	 */
	boolean gearLoading;
	Boosts boosts;
	/**
	 * Ids of the items the player wears now
	 */
	Set<Integer> worn;
	/**
	 * Potions, food and a cannon for this monster, by the style they are for
	 */
	Map<CombatStyle, List<Supplies.Supply>> supplies;
}
