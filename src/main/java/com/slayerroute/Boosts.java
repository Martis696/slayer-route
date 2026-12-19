package com.slayerroute;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum Boosts
{
	NONE("None"),
	POTIONS("Potions"),
	POTIONS_AND_PRAYERS("Potions and prayers");

	private final String label;

	@Override
	public String toString()
	{
		return label;
	}
}
