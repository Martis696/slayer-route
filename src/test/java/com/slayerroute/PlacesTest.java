package com.slayerroute;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class PlacesTest
{
	private static final int GARGOYLES = 46;
	private static final int HELLHOUNDS = 31;

	private final Places places = Places.load(new Gson());

	private static SlayerTask task(int target, int area, SlayerMaster master, String name)
	{
		return new SlayerTask(target, 0, area, master.getId(), 100, name, null);
	}

	private static Choice best(List<Places.Place> list, Set<String> locked, String picked, boolean wilderness)
	{
		return Choice.best(Choice.of(list, p -> locked.contains(p.getKey()) ? List.of("a quest") : List.of()), picked, wilderness);
	}

	@Test
	public void everyPlaceIsUsable()
	{
		final List<Places.Place> all = new ArrayList<>(places.getAreas());
		places.getBosses().values().forEach(all::addAll);
		places.getNamed().values().forEach(all::addAll);
		places.getWildernessNamed().values().forEach(all::addAll);
		places.getTasks().forEach(t -> all.addAll(t.getPlaces()));
		places.getWilderness().forEach(t -> all.addAll(t.getPlaces()));
		assertTrue(all.size() > 500);
		for (Places.Place place : all)
		{
			assertNotNull(place.getKey());
			assertNotNull(place.getName());
			assertFalse(place.getName(), place.getWorldPoints().isEmpty());
			for (WorldPoint point : place.getWorldPoints())
			{
				assertTrue(place.getName(), point.getX() > 1000 && point.getX() < 4200);
				assertTrue(place.getName(), point.getY() > 1200 && point.getY() < 13000);
				assertTrue(place.getName(), point.getPlane() >= 0 && point.getPlane() <= 3);
			}
			place.getFinished().forEach(Quest::valueOf);
			place.getStarted().forEach(Quest::valueOf);
			place.getSkills().keySet().forEach(Skill::valueOf);
		}
	}

	@Test
	public void taskIdsAreUnique()
	{
		for (List<Places.TaskPlaces> list : List.of(places.getTasks(), places.getWilderness()))
		{
			final Set<Integer> ids = new HashSet<>();
			list.forEach(t -> assertTrue(t.getName(), ids.add(t.getId())));
		}
	}

	@Test
	public void gargoylesGoToTheSlayerTower()
	{
		final Choice choice = best(places.forTask(task(GARGOYLES, 0, SlayerMaster.NIEVE, "Gargoyles")), Set.of(), null, false);
		assertEquals("slayer_tower", choice.getPlace().getKey());
		assertTrue(choice.getPlace().isInside());
	}

	@Test
	public void lockedPlaceFallsBackToTheNextOpenOne()
	{
		final List<Places.Place> list = places.forTask(task(HELLHOUNDS, 0, SlayerMaster.NIEVE, "Hellhounds"));
		assertEquals("stronghold_slayer_dungeon", list.get(0).getKey());
		final Choice choice = best(list, Set.of("stronghold_slayer_dungeon"), null, false);
		assertTrue(choice.isOpen());
		assertFalse(choice.getPlace().isWilderness());
	}

	@Test
	public void pickedPlaceWins()
	{
		final List<Places.Place> list = places.forTask(task(HELLHOUNDS, 0, SlayerMaster.NIEVE, "Hellhounds"));
		final String key = list.get(1).getKey();
		assertEquals(key, best(list, Set.of(), key, false).getPlace().getKey());
	}

	@Test
	public void wildernessIsNeverSuggestedUnlessAllowedOrRequired()
	{
		for (Places.TaskPlaces t : places.getTasks())
		{
			final Choice choice = best(t.getPlaces(), Set.of(), null, false);
			if (choice != null && choice.getPlace().isWilderness())
			{
				assertTrue(t.getName(), t.getPlaces().stream().allMatch(Places.Place::isWilderness));
			}
		}
	}

	@Test
	public void krystiliaOnlyUsesTheWilderness()
	{
		for (Places.TaskPlaces t : places.getWilderness())
		{
			places.forTask(task(t.getId(), 0, SlayerMaster.KRYSTILIA, t.getName()))
				.forEach(p -> assertTrue(p.getName(), p.isWilderness()));
		}
	}

	@Test
	public void konarsAreaIsTheOnlyPlace()
	{
		int checked = 0;
		for (Places.TaskPlaces t : places.getTasks())
		{
			for (Places.Place place : t.getPlaces())
			{
				if (place.getArea() > 0)
				{
					final List<Places.Place> found = places.forTask(task(t.getId(), place.getArea(), SlayerMaster.KONAR, t.getName()));
					assertEquals(1, found.size());
					assertEquals(place.getArea(), found.get(0).getArea());
					checked++;
				}
			}
		}
		assertTrue(checked > 100);
	}

	@Test
	public void unknownTasksHaveNoPlace()
	{
		final List<Places.Place> list = places.forTask(task(99999, 0, SlayerMaster.NIEVE, "Unknown"));
		assertTrue(list.isEmpty());
		assertNull(best(list, Set.of(), null, true));
	}

	@Test
	public void bossesAreFoundByName()
	{
		final SlayerTask hydra = new SlayerTask(SlayerTask.BOSS_TARGET, 1, 0, 5, 30, "The Alchemical Hydra", null);
		assertEquals("karuulm_slayer_dungeon", places.forTask(hydra).get(0).getKey());
	}

	@Test
	public void mastersResolve()
	{
		assertEquals(SlayerMaster.NIEVE, MasterChoice.LAST_USED.resolve(6));
		assertNull(MasterChoice.LAST_USED.resolve(0));
		assertEquals(SlayerMaster.DURADEL, MasterChoice.DURADEL.resolve(6));
	}

	@Test
	public void bossesAndLeftoverTasksHaveRoutes()
	{
		for (String boss : List.of("Vorkath", "Zulrah", "The Giant Mole", "Barrows Brothers", "Vardorvis", "The Phantom Muspah"))
		{
			assertFalse(boss, places.forTask(task(SlayerTask.BOSS_TARGET, 0, SlayerMaster.DURADEL, boss)).isEmpty());
		}
		assertEquals("virer_hunting_ground", places.forTask(task(9999, 0, SlayerMaster.MORTIMER, "Venators")).get(0).getKey());
		assertEquals("magic_axe_hut", places.forTask(task(91, 0, SlayerMaster.KRYSTILIA, "Magic axes")).get(0).getKey());
	}
}
