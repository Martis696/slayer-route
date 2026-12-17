package com.slayerroute;

import javax.annotation.Nullable;
import lombok.Value;

/**
 * The current assignment as the game stores it.
 */
@Value
class SlayerTask
{
	/**
	 * Target id of every boss task, from [proc,helper_slayer_current_assignment]
	 */
	static final int BOSS_TARGET = 98;

	int targetId;
	int bossId;
	int areaId;
	int masterId;
	int remaining;
	String name;
	@Nullable
	String areaName;

	boolean isSameAssignment(SlayerTask other)
	{
		return targetId == other.targetId && bossId == other.bossId && areaId == other.areaId && masterId == other.masterId;
	}
}
