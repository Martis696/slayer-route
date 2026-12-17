package com.slayerroute;

import javax.annotation.Nullable;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum MasterChoice
{
	LAST_USED("Last used", null),
	TURAEL(SlayerMaster.TURAEL),
	SPRIA(SlayerMaster.SPRIA),
	MAZCHNA(SlayerMaster.MAZCHNA),
	VANNAKA(SlayerMaster.VANNAKA),
	CHAELDAR(SlayerMaster.CHAELDAR),
	KONAR(SlayerMaster.KONAR),
	NIEVE(SlayerMaster.NIEVE),
	DURADEL(SlayerMaster.DURADEL),
	KRYSTILIA(SlayerMaster.KRYSTILIA),
	MORTIMER(SlayerMaster.MORTIMER);

	private final String label;
	@Nullable
	private final SlayerMaster master;

	MasterChoice(SlayerMaster master)
	{
		this(master.getDisplayName(), master);
	}

	/**
	 * @param lastUsedId the SLAYER_MASTER varbit
	 */
	@Nullable
	SlayerMaster resolve(int lastUsedId)
	{
		return this == LAST_USED ? SlayerMaster.byId(lastUsedId) : master;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
