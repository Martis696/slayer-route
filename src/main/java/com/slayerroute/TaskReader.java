package com.slayerroute;

import java.util.List;
import javax.annotation.Nullable;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;

/**
 * Reads the current assignment the same way RuneLite's own Slayer plugin does.
 */
class TaskReader
{
	private final Client client;

	private int nameTarget = -1;
	private int nameBoss = -1;
	private String name;

	@Inject
	private TaskReader(Client client)
	{
		this.client = client;
	}

	/**
	 * @return the task, or null when there is none or its name cannot be read
	 */
	@Nullable
	SlayerTask read()
	{
		final int remaining = client.getVarpValue(VarPlayerID.SLAYER_COUNT);
		if (remaining <= 0)
		{
			return null;
		}

		final int target = client.getVarpValue(VarPlayerID.SLAYER_TARGET);
		final int boss = target == SlayerTask.BOSS_TARGET ? client.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID) : 0;
		if (name == null || target != nameTarget || boss != nameBoss)
		{
			name = readName(target, boss);
			nameTarget = target;
			nameBoss = boss;
		}
		if (name == null)
		{
			return null;
		}

		final int area = client.getVarpValue(VarPlayerID.SLAYER_AREA);
		return new SlayerTask(target, boss, area, client.getVarbitValue(VarbitID.SLAYER_MASTER), remaining, name, readArea(area));
	}

	@Nullable
	private String readName(int target, int boss)
	{
		final int row;
		if (target == SlayerTask.BOSS_TARGET)
		{
			final List<Integer> rows = client.getDBRowsByValue(DBTableID.SlayerTaskSublist.ID,
				DBTableID.SlayerTaskSublist.COL_TASK_SUBTABLE_ID, 0, boss);
			if (rows.isEmpty())
			{
				return null;
			}
			row = (Integer) client.getDBTableField(rows.get(0), DBTableID.SlayerTaskSublist.COL_TASK, 0)[0];
		}
		else
		{
			final List<Integer> rows = client.getDBRowsByValue(DBTableID.SlayerTask.ID, DBTableID.SlayerTask.COL_ID, 0, target);
			if (rows.isEmpty())
			{
				return null;
			}
			row = rows.get(0);
		}
		return (String) client.getDBTableField(row, DBTableID.SlayerTask.COL_NAME_UPPERCASE, 0)[0];
	}

	@Nullable
	private String readArea(int area)
	{
		if (area <= 0)
		{
			return null;
		}
		final List<Integer> rows = client.getDBRowsByValue(DBTableID.SlayerArea.ID, DBTableID.SlayerArea.COL_AREA_ID, 0, area);
		return rows.isEmpty() ? null
			: (String) client.getDBTableField(rows.get(0), DBTableID.SlayerArea.COL_AREA_NAME_IN_HELPER, 0)[0];
	}
}
