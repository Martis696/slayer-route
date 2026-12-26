package com.slayerroute;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;
import javax.annotation.Nullable;
import lombok.Getter;
import lombok.Value;

/**
 * Prayer, weakness, versions and must-have items per task, read from gear.json (derived from the Old School
 * RuneScape Wiki).
 */
class GearData
{
	/**
	 * How a monster, or a task's monsters together, fight
	 */
	@Getter
	static class Profile
	{
		/**
		 * "melee", "ranged" or "magic", most used first
		 */
		private List<String> prayers = List.of();
		/**
		 * Defence bonus against stab, slash, crush, magic and ranged
		 */
		private Map<String, Integer> defence = Map.of();
		@Nullable
		private String element;
		private boolean dragonfire;
		/**
		 * Whether it uses its attack styles about equally, so no prayer comes first
		 */
		private boolean mixed;
		private int maxHit;
		private int hitpoints;
		/**
		 * Side length in tiles
		 */
		private int size = 1;
		/**
		 * Magic attack bonus, which the twisted bow looks at
		 */
		private int magicBonus;
		private boolean poison;
		private boolean venom;
		/**
		 * Combat styles that do nothing to it: melee, ranged or magic
		 */
		private List<String> immune = List.of();
		/**
		 * Flying or out of reach, so of all melee weapons only halberds hit it
		 */
		private boolean halberdOnly;
		/**
		 * A vampyre that only takes damage from flails and blisterwood weapons
		 */
		private boolean vampyre;
		private int defenceLevel;
		private int magicLevel;
		/**
		 * Ranged defence against light, standard and heavy ammunition
		 */
		private Map<String, Integer> armour = Map.of();
		private boolean undead;
		private boolean demon;
		private boolean dragon;
		private boolean kalphite;
		/**
		 * Elemental weakness in percent, for {@link #element}
		 */
		private int weakness;
		/**
		 * Advice on the prayer, from the Wiki's strategy pages or attack styles; null when there is none
		 */
		@Nullable
		private String note;
		/**
		 * Prayers when fighting in melee range, when they differ from {@link #prayers}
		 */
		private List<String> meleePrayers = List.of();
		@Nullable
		private String meleeNote;

		/**
		 * The melee type it defends worst against: "stab", "slash" or "crush"
		 */
		String weakestMelee()
		{
			String weakest = "slash";
			int lowest = Integer.MAX_VALUE;
			for (String type : List.of("slash", "stab", "crush"))
			{
				final int value = defence.getOrDefault(type, 0);
				if (value < lowest)
				{
					lowest = value;
					weakest = type;
				}
			}
			return weakest;
		}
	}

	@Getter
	static class Variant extends Profile
	{
		private String name;
		/**
		 * An NPC id of this version
		 */
		private int id;
		private boolean boss;
		private List<Integer> levels = List.of();
	}

	@Getter
	static class Required
	{
		private String name;
		private List<Integer> ids = List.of();
		/**
		 * Lower-case parts of item names that count, for items without a fixed list of ids
		 */
		private List<String> names = List.of();
		/**
		 * Item to show as its picture
		 */
		private int icon;

		boolean matches(int id, String itemName)
		{
			if (ids.contains(id))
			{
				return true;
			}
			final String lower = itemName == null ? "" : itemName.toLowerCase(Locale.ENGLISH);
			return names.stream().anyMatch(lower::contains);
		}
	}

	@Getter
	static class TaskInfo extends Profile
	{
		private String name;
		private List<Required> required = List.of();
		private List<Variant> variants = List.of();
	}

	/**
	 * A search result: a task, or one version of a task's monsters
	 */
	@Value
	static class Match
	{
		TaskInfo task;
		/**
		 * -1 for the task itself
		 */
		int variant;

		String label()
		{
			return variant < 0 ? task.getName() : task.getVariants().get(variant).getName() + " (" + task.getName() + ")";
		}
	}

	@Getter
	private List<TaskInfo> tasks;

	static GearData load(Gson gson)
	{
		try (InputStream in = GearData.class.getResourceAsStream("gear.json");
			InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			return gson.fromJson(reader, GearData.class);
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	@Nullable
	TaskInfo find(String taskName)
	{
		final String key = key(taskName);
		return tasks.stream().filter(t -> key(t.getName()).equals(key)).findFirst().orElse(null);
	}

	/**
	 * Tasks whose name, or one of whose versions' names, contains the text. Task names come first.
	 */
	List<Match> search(String text, int limit)
	{
		final String query = text.toLowerCase(Locale.ENGLISH).trim();
		final List<Match> starts = new ArrayList<>();
		final List<Match> contains = new ArrayList<>();
		final List<Match> versions = new ArrayList<>();
		if (query.isEmpty())
		{
			return List.of();
		}
		final java.util.Set<String> taskKeys = tasks.stream().map(t -> key(t.getName())).collect(java.util.stream.Collectors.toSet());
		for (TaskInfo task : tasks)
		{
			final String name = task.getName().toLowerCase(Locale.ENGLISH);
			if (name.startsWith(query) || name.startsWith("the " + query))
			{
				starts.add(new Match(task, -1));
			}
			else if (name.contains(query))
			{
				contains.add(new Match(task, -1));
			}
			for (int i = 0; i < task.getVariants().size(); i++)
			{
				final String variant = task.getVariants().get(i).getName().toLowerCase(Locale.ENGLISH);
				// A version named like its own task or another task (Cerberus) adds nothing
				if (variant.contains(query) && !name.contains(query) && !taskKeys.contains(key(variant)))
				{
					versions.add(new Match(task, i));
				}
			}
		}
		final List<Match> result = new ArrayList<>(starts);
		result.addAll(contains);
		result.addAll(versions);
		return result.size() > limit ? result.subList(0, limit) : result;
	}

	/**
	 * @param names item name for an id
	 * @return the must-have items the player has none of, anywhere
	 */
	static List<Required> missing(List<Required> required, Collection<Integer> ownedIds, IntFunction<String> names)
	{
		final List<Required> missing = new ArrayList<>();
		for (Required need : required)
		{
			if (ownedIds.stream().noneMatch(id -> need.matches(id, names.apply(id))))
			{
				missing.add(need);
			}
		}
		return missing;
	}

	/**
	 * Whether a monster counts for a task, by the names of the task's monsters and bosses
	 */
	boolean isTarget(String task, String monster)
	{
		final TaskInfo info = find(task);
		final String key = key(monster);
		// Elves have guards too, but most guards in the game are not elves
		return key.equals(key(task)) || info != null && !key.equals("guard")
			&& info.getVariants().stream().anyMatch(v -> key(v.getName()).equals(key));
	}

	/**
	 * The game and the wiki spell some tasks differently, such as "Aviansies" and "Aviansie"
	 */
	static String key(String name)
	{
		String key = name.toLowerCase(Locale.ENGLISH).trim().replaceFirst("^the ", "");
		if (key.endsWith("s"))
		{
			key = key.substring(0, key.length() - 1);
		}
		return key;
	}
}
