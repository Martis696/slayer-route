package com.slayerroute;

import javax.annotation.Nullable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.coords.WorldPoint;

/**
 * Ids are the values of the SLAYER_MASTER varbit. A master who replaces another keeps the id and the spot.
 */
@Getter
@RequiredArgsConstructor
enum SlayerMaster
{
	TURAEL(1, "Turael / Aya", new WorldPoint(2931, 3536, 0)),
	SPRIA(9, "Spria", new WorldPoint(3091, 3267, 0)),
	MAZCHNA(2, "Mazchna", new WorldPoint(3511, 3509, 0)),
	VANNAKA(3, "Vannaka", new WorldPoint(3147, 9914, 0)),
	CHAELDAR(4, "Chaeldar", new WorldPoint(2444, 4431, 0)),
	KONAR(8, "Konar", new WorldPoint(1309, 3785, 0)),
	NIEVE(6, "Nieve / Steve", new WorldPoint(2432, 3423, 0)),
	DURADEL(5, "Duradel / Kuradal", new WorldPoint(2869, 2982, 1)),
	KRYSTILIA(7, "Krystilia", new WorldPoint(3109, 3515, 0)),
	MORTIMER(10, "Mortimer", new WorldPoint(2589, 8614, 0));

	private final int id;
	private final String displayName;
	private final WorldPoint location;

	@Nullable
	static SlayerMaster byId(int id)
	{
		for (SlayerMaster master : values())
		{
			if (master.id == id)
			{
				return master;
			}
		}
		return null;
	}
}
