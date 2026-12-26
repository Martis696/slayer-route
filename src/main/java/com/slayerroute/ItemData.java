package com.slayerroute;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import lombok.Getter;

/**
 * Weapon category and wear requirements per item, read from items.json (derived from the Old School RuneScape Wiki).
 */
class ItemData
{
	@Getter
	static class Entry
	{
		/**
		 * Name
		 */
		private String n;
		/**
		 * Weapon category
		 */
		@Nullable
		private String c;
		/**
		 * Skill to level
		 */
		private Map<String, Integer> r = Map.of();
		/**
		 * Quests needed, as RuneLite's Quest names
		 */
		private List<String> q = List.of();
		/**
		 * Whether it can't be used on slayer monsters, such as gear for Bounty Hunter, the Gauntlet or a league
		 */
		private boolean x;
	}

	private Map<Integer, Entry> items;
	private transient Map<String, Entry> byName;

	static ItemData load(Gson gson)
	{
		try (InputStream in = ItemData.class.getResourceAsStream("items.json");
			InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			final ItemData data = gson.fromJson(reader, ItemData.class);
			data.byName = new HashMap<>();
			data.items.values().stream().filter(e -> !e.isX()).forEach(e -> data.byName.putIfAbsent(base(e.getN()), e));
			return data;
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	Set<Integer> ids()
	{
		return items.keySet();
	}

	/**
	 * By id, or else by name without a version in brackets, since the game has many ids for one item
	 */
	@Nullable
	Entry find(int id, String name)
	{
		final Entry entry = items.get(id);
		return entry != null ? entry : byName.get(base(name));
	}

	static String base(String name)
	{
		// The wiki names versions in brackets, such as "Fire cape (Normal)" or "Rune arrow (Unpoisoned)"
		return name.toLowerCase(Locale.ENGLISH).replaceAll("(\\s*\\([^()]*\\))+\\s*$", "").trim();
	}
}
