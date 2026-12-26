package com.slayerroute;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Whether a task is worth doing, read from advice.json (based on the Old School RuneScape Wiki's task tables).
 */
class TaskAdvice
{
	enum Verdict
	{
		DO,
		SKIP,
		BLOCK
	}

	/**
	 * How good a pick is when Mortimer offers it, best first
	 */
	@Getter
	@RequiredArgsConstructor
	enum MortimerPick
	{
		BEST("Best picks"),
		OK("Fine"),
		QUICK("Quick tasks to get past a bad offer"),
		AVOID("Avoid"),
		BLOCK("Avoid, or block");

		private final String label;
	}

	@Getter
	static class Entry
	{
		/**
		 * For the fastest Slayer XP
		 */
		@Nullable
		private Verdict xp;
		/**
		 * For money
		 */
		@Nullable
		private Verdict money;
		@Nullable
		private String note;
		@Nullable
		private MortimerPick mortimer;
		@Nullable
		private String mortimerNote;
	}

	private Map<String, Entry> tasks;
	private transient Map<String, Entry> byKey;

	static TaskAdvice load(Gson gson)
	{
		try (InputStream in = TaskAdvice.class.getResourceAsStream("advice.json");
			InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			final TaskAdvice advice = gson.fromJson(reader, TaskAdvice.class);
			advice.byKey = new HashMap<>();
			advice.tasks.forEach((name, entry) -> advice.byKey.put(GearData.key(name), entry));
			return advice;
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	@Nullable
	Entry find(String taskName)
	{
		return byKey.get(GearData.key(taskName));
	}

	/**
	 * Mortimer's tasks of one kind, by name
	 */
	List<String> mortimer(MortimerPick pick)
	{
		return tasks.entrySet().stream()
			.filter(e -> e.getValue().getMortimer() == pick)
			.map(Map.Entry::getKey)
			.sorted()
			.collect(Collectors.toCollection(ArrayList::new));
	}
}
