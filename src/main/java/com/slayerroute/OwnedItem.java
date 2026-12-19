package com.slayerroute;

import java.util.Map;
import javax.annotation.Nullable;
import lombok.Builder;
import lombok.Value;

/**
 * An item the player has, with what the damage calculation needs.
 */
@Value
@Builder
class OwnedItem
{
	int id;
	String name;
	int slot;
	boolean twoHanded;
	int astab;
	int aslash;
	int acrush;
	int amagic;
	int arange;
	int str;
	int rstr;
	/**
	 * Magic damage bonus in percent
	 */
	float mdmg;
	int prayer;
	int defence;
	/**
	 * Attack speed in game ticks, for weapons
	 */
	int speed;
	/**
	 * The wiki's weapon category, such as "Whip" or "Bow"; null when not known
	 */
	@Nullable
	String category;
	/**
	 * Skill name to level needed to wear it
	 */
	@Builder.Default
	Map<String, Integer> requirements = Map.of();

	boolean is(String... parts)
	{
		for (String part : parts)
		{
			if (name.contains(part))
			{
				return true;
			}
		}
		return false;
	}
}
