package com.slayerroute;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import lombok.Getter;
import net.runelite.api.coords.WorldPoint;

/**
 * Where each slayer task can be done, read from places.json. Places are in order of preference.
 */
class Places
{
	@Getter
	static class Place
	{
		private String key;
		private String name;
		private int[][] points;
		/**
		 * True when the points are kill spots, false when they are only the way in
		 */
		private boolean inside;
		private boolean wilderness;
		private int area;
		@Nullable
		private String combat;
		@Nullable
		private String cannon;
		@Nullable
		private String note;
		@Nullable
		private String usual;
		private List<String> finished = List.of();
		private List<String> started = List.of();
		private Map<String, Integer> skills = Map.of();

		List<WorldPoint> getWorldPoints()
		{
			final List<WorldPoint> result = new ArrayList<>();
			for (int[] point : points)
			{
				result.add(new WorldPoint(point[0], point[1], point[2]));
			}
			return result;
		}
	}

	@Getter
	static class TaskPlaces
	{
		private int id;
		private String name;
		private List<Place> places;
	}

	@Getter
	private List<TaskPlaces> tasks;
	/**
	 * Krystilia's tasks, which only count in the Wilderness
	 */
	@Getter
	private List<TaskPlaces> wilderness;
	/**
	 * Entrances of the areas Konar can assign
	 */
	@Getter
	private List<Place> areas;
	/**
	 * By lower-case boss name without "the", the main place first
	 */
	@Getter
	private Map<String, List<Place>> bosses;
	/**
	 * Places for tasks that have none in {@link #tasks}, by lower-case name
	 */
	@Getter
	private Map<String, List<Place>> named;
	/**
	 * The same for Krystilia's tasks
	 */
	@Getter
	private Map<String, List<Place>> wildernessNamed;

	static Places load(Gson gson)
	{
		try (InputStream in = Places.class.getResourceAsStream("places.json");
			InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			return gson.fromJson(reader, Places.class);
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}
	}

	/**
	 * Every place that counts for the task, best first. Empty when none is known.
	 */
	List<Place> forTask(SlayerTask task)
	{
		if (task.getTargetId() == SlayerTask.BOSS_TARGET)
		{
			final String boss = task.getName().toLowerCase(Locale.ENGLISH).replaceFirst("^the ", "");
			return bosses.getOrDefault(boss, List.of());
		}

		if (task.getMasterId() == SlayerMaster.KRYSTILIA.getId())
		{
			return orNamed(find(wilderness, task.getTargetId()), wildernessNamed, task);
		}

		final List<Place> places = orNamed(find(tasks, task.getTargetId()), named, task);
		if (task.getAreaId() <= 0)
		{
			return places;
		}

		// Konar chose the area, so kills anywhere else do not count
		for (List<Place> candidates : List.of(places, areas))
		{
			for (Place place : candidates)
			{
				if (place.getArea() == task.getAreaId())
				{
					return List.of(place);
				}
			}
		}
		return List.of();
	}

	private static List<Place> orNamed(List<Place> places, Map<String, List<Place>> byName, SlayerTask task)
	{
		return places.isEmpty() ? byName.getOrDefault(task.getName().toLowerCase(Locale.ENGLISH), List.of()) : places;
	}

	private static List<Place> find(List<TaskPlaces> list, int id)
	{
		return list.stream()
			.filter(t -> t.getId() == id)
			.findFirst()
			.map(TaskPlaces::getPlaces)
			.orElse(List.of());
	}
}
