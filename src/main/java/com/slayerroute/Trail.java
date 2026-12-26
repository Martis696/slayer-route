package com.slayerroute;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * Turns the hand-written "usual way" to a place into the stops of a trail, each with an item to show for it.
 */
final class Trail
{
	static final int WALK = 3105;
	private static final int TELEPORT = 563;
	private static final Map<String, Integer> ICONS = new LinkedHashMap<>();

	static
	{
		ICONS.put("varrock teleport", 8007);
		ICONS.put("lumbridge teleport", 8008);
		ICONS.put("falador teleport", 8009);
		ICONS.put("camelot teleport", 8010);
		ICONS.put("ardougne teleport", 8011);
		ICONS.put("house teleport", 8013);
		ICONS.put("fairy ring", 772);
		ICONS.put("glory", 1712);
		ICONS.put("games necklace", 3853);
		ICONS.put("ring of dueling", 2552);
		ICONS.put("digsite pendant", 11194);
		ICONS.put("slayer ring", 11866);
		ICONS.put("xeric's talisman", 13393);
		ICONS.put("ectophial", 4251);
		ICONS.put("ring of wealth", 11980);
		ICONS.put("rada's blessing", 22947);
		ICONS.put("teleport crystal", 6099);
		ICONS.put("skull sceptre", 9013);
		ICONS.put("drakan's medallion", 22400);
		ICONS.put("necklace of passage", 21146);
		ICONS.put("quest point cape", 9813);
		ICONS.put("desert amulet", 13136);
		ICONS.put("walk", WALK);
		ICONS.put("teleport", TELEPORT);
		ICONS.put("pendant of ates", TELEPORT);
	}

	private Trail()
	{
	}

	static List<String> steps(@Nullable String usual)
	{
		final List<String> steps = new ArrayList<>();
		if (usual != null)
		{
			for (String step : usual.split(", then "))
			{
				steps.add(Character.toUpperCase(step.charAt(0)) + step.substring(1));
			}
		}
		return steps;
	}

	/**
	 * The item for the first way that a step names
	 */
	static int icon(String step)
	{
		final String text = step.toLowerCase(Locale.ENGLISH);
		int best = WALK;
		int first = Integer.MAX_VALUE;
		for (Map.Entry<String, Integer> e : ICONS.entrySet())
		{
			final int at = text.indexOf(e.getKey());
			if (at >= 0 && at < first)
			{
				first = at;
				best = e.getValue();
			}
		}
		return best;
	}
}
