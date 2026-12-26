package com.slayerroute;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import lombok.Value;

/**
 * Potions, food and a cannon worth bringing to a task.
 */
final class Supplies
{
	private static final List<String> FOOD = List.of("anglerfish", "dark crab", "manta ray", "sea turtle", "shark", "cooked karambwan",
		"tuna potato", "monkfish", "curry", "potato with cheese", "bass", "swordfish", "lobster");

	@Value
	static class Supply
	{
		String name;
		/**
		 * What the player owns that does the job, or null
		 */
		@Nullable
		String owned;
		String why;
	}

	/**
	 * An item to show for a supply on the list
	 */
	static int icon(String name)
	{
		switch (name)
		{
			case "Super combat potion":
				return 12695;
			case "Ranging potion":
				return 2444;
			case "Magic boost":
				return 3040;
			case "Prayer potion":
				return 2434;
			case "Antifire potion":
				return 2452;
			case "Anti-venom":
				return 12913;
			case "Antipoison":
				return 2446;
			case "Food":
				return 385;
			case "Dwarf multicannon":
				return 6;
			default:
				return 0;
		}
	}

	private Supplies()
	{
	}

	/**
	 * @param style       how the best outfit fights, or null when not known
	 * @param cannonPlace a place for this task that allows a cannon, or null
	 * @param ownedNames  names of everything the player has
	 */
	static List<Supply> of(GearData.Profile profile, @Nullable CombatStyle style, @Nullable String cannonPlace, Collection<String> ownedNames)
	{
		final List<Supply> list = new ArrayList<>();
		if (style == CombatStyle.MELEE)
		{
			list.add(supply("Super combat potion", "Hits harder and more often", ownedNames, "divine super combat", "super combat", "super strength",
				"combat potion", "strength potion"));
		}
		else if (style == CombatStyle.RANGED)
		{
			list.add(supply("Ranging potion", "Hits harder and more often", ownedNames, "divine ranging", "divine bastion", "bastion potion",
				"ranging potion"));
		}
		else if (style == CombatStyle.MAGIC)
		{
			list.add(supply("Magic boost", "Hits harder and more often", ownedNames, "saturated heart", "imbued heart", "forgotten brew",
				"ancient brew", "divine magic", "divine battlemage", "battlemage potion", "magic potion"));
		}
		if (!profile.getPrayers().isEmpty())
		{
			list.add(supply("Prayer potion", "Keeps your protection prayer up", ownedNames, "prayer potion", "super restore", "sanfew serum",
				"moonlight moth"));
		}
		if (profile.isDragonfire())
		{
			list.add(supply("Antifire potion", "Stops dragonfire together with a dragonfire shield", ownedNames, "extended super antifire",
				"super antifire", "extended antifire", "antifire potion"));
		}
		if (profile.isVenom())
		{
			list.add(supply("Anti-venom", "It can poison you with venom", ownedNames, "anti-venom", "antidote++", "antidote+", "superantipoison",
				"antipoison"));
		}
		else if (profile.isPoison())
		{
			list.add(supply("Antipoison", "It can poison you", ownedNames, "anti-venom", "antidote++", "antidote+", "superantipoison", "antipoison",
				"sanfew serum"));
		}
		if (profile.getMaxHit() > 0)
		{
			list.add(supply("Food", "It hits up to " + profile.getMaxHit(), ownedNames, FOOD.toArray(new String[0])));
		}
		if (cannonPlace != null)
		{
			list.add(supply("Dwarf multicannon", "Allowed at " + cannonPlace, ownedNames, "cannon base"));
		}
		return list;
	}

	/**
	 * @param names lower-case starts of item names, the best first
	 */
	private static Supply supply(String name, String why, Collection<String> owned, String... names)
	{
		for (String wanted : names)
		{
			for (String have : owned)
			{
				final String lower = have.toLowerCase(Locale.ENGLISH);
				if (lower.startsWith(wanted))
				{
					// "Prayer potion(3)" is a Prayer potion
					final String plain = have.replaceAll("\\s*\\(\\d\\)$", "");
					return new Supply(name, wanted.equals("cannon base") ? name : plain, why);
				}
			}
		}
		return new Supply(name, null, why);
	}
}
