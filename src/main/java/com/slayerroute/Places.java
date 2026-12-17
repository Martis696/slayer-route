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
	@Getter
	private Map<String, Place> bosses;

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
			final Place place = bosses.get(boss);
			return place == null ? List.of() : List.of(place);
		}

		if (task.getMasterId() == SlayerMaster.KRYSTILIA.getId())
		{
			return find(wilderness, task.getTargetId());
		}

		final List<Place> places = find(tasks, task.getTargetId());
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

	private static List<Place> find(List<TaskPlaces> list, int id)
	{
		return list.stream()
			.filter(t -> t.getId() == id)
			.findFirst()
			.map(TaskPlaces::getPlaces)
			.orElse(List.of());
	}
}
