package com.slayerroute;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;
import lombok.Value;

/**
 * A place for the current task, with what the player still needs to enter it.
 */
@Value
class Choice
{
	Places.Place place;
	/**
	 * Quests and levels the player lacks
	 */
	List<String> missing;

	boolean isOpen()
	{
		return missing.isEmpty();
	}

	static List<Choice> of(List<Places.Place> places, Function<Places.Place, List<String>> missing)
	{
		final List<Choice> choices = new ArrayList<>();
		for (Places.Place place : places)
		{
			choices.add(new Choice(place, missing.apply(place)));
		}
		return choices;
	}

	/**
	 * The place the player picked, or else the best one they can enter.
	 *
	 * @param pickedKey       key of the picked place, or null
	 * @param allowWilderness whether Wilderness places may be suggested when there is a safer one
	 * @return null when no place is known, or the only ones are ruled out
	 */
	@Nullable
	static Choice best(List<Choice> choices, @Nullable String pickedKey, boolean allowWilderness)
	{
		for (Choice choice : choices)
		{
			if (choice.place.getKey().equals(pickedKey))
			{
				return choice;
			}
		}

		// When every place is in the Wilderness the task can only be done there
		final boolean onlyWilderness = choices.stream().allMatch(c -> c.place.isWilderness());
		Choice locked = null;
		for (Choice choice : choices)
		{
			if (choice.place.isWilderness() && !allowWilderness && !onlyWilderness)
			{
				continue;
			}
			if (choice.isOpen())
			{
				return choice;
			}
			if (locked == null)
			{
				locked = choice;
			}
		}
		return locked;
	}
}
