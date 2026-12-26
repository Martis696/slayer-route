package com.slayerroute;

import com.google.gson.Gson;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class GearDataTest
{
	private final GearData data = GearData.load(new Gson());

	private GearData.Variant variant(String task, String name)
	{
		return data.find(task).getVariants().stream().filter(v -> v.getName().equals(name)).findFirst().orElseThrow();
	}

	@Test
	public void namesFromTheGameAreFound()
	{
		assertEquals("Aviansie", data.find("Aviansies").getName());
		assertEquals("The Alchemical Hydra", data.find("Alchemical Hydra").getName());
		assertEquals("Mutated Zygomites", data.find("mutated zygomites").getName());
		assertNull(data.find("Not a task"));
	}

	@Test
	public void everyTaskIsUsable()
	{
		assertTrue(data.getTasks().size() > 140);
		for (GearData.TaskInfo task : data.getTasks())
		{
			assertNotNull(task.getName());
			assertFalse(task.getName(), task.getVariants().isEmpty());
			for (GearData.Profile p : List.<GearData.Profile>of(task))
			{
				assertTrue(task.getName(), p.getDefence().keySet().containsAll(Set.of("stab", "slash", "crush", "magic", "ranged")));
			}
			for (GearData.Variant v : task.getVariants())
			{
				assertTrue(v.getName(), v.getId() > 0);
				assertTrue(v.getName(), v.getDefence().keySet().containsAll(Set.of("stab", "slash", "crush", "magic", "ranged")));
				v.getPrayers().forEach(p -> assertTrue(v.getName() + " " + p, List.of("melee", "ranged", "magic").contains(p)));
			}
			task.getRequired().forEach(r ->
			{
				assertTrue(task.getName(), !r.getIds().isEmpty() || !r.getNames().isEmpty());
				assertTrue(task.getName(), r.getIcon() > 0);
			});
		}
	}

	@Test
	public void prayersForKnownMonsters()
	{
		// Hand-reviewed rules: magical melee is stopped by Protect from Melee, zygomites by Protect from Missiles
		assertEquals(List.of("melee"), data.find("Bloodveld").getPrayers());
		assertEquals(List.of("ranged"), data.find("Mutated Zygomites").getPrayers());
		assertEquals(List.of("magic"), data.find("Aberrant spectres").getPrayers());
		assertEquals(List.of("melee"), data.find("Hellhounds").getPrayers());
		assertEquals(List.of("melee"), data.find("Black demons").getPrayers());
		assertEquals("Black demon", data.find("Black demons").getVariants().get(0).getName());
		assertEquals(List.of("ranged"), variant("Dagannoth", "Dagannoth Supreme").getPrayers());
		assertEquals(List.of("magic"), variant("Dagannoth", "Dagannoth Prime").getPrayers());
		assertEquals(List.of("melee"), variant("Dagannoth", "Dagannoth Rex").getPrayers());
		assertEquals(Set.of("melee", "ranged", "magic"), Set.copyOf(variant("Hellhounds", "Cerberus").getPrayers()));
		assertNotNull("Cerberus has the Wiki strategy note", variant("Hellhounds", "Cerberus").getNote());
		assertFalse(data.find("Hellhounds").isMixed());
	}

	@Test
	public void bossesAreMarkedAndListedLast()
	{
		assertTrue(variant("Hellhounds", "Cerberus").isBoss());
		assertTrue(variant("Black dragons", "King Black Dragon").isBoss());
		assertTrue(variant("Abyssal demons", "Abyssal Sire").isBoss());
		assertFalse(variant("Kalphite", "Kalphite Guardian").isBoss());
		assertFalse(variant("Hellhounds", "Hellhound").isBoss());
		assertFalse("the Wiki files it under bosses, but it is the task's own monster", variant("Black demons", "Black demon").isBoss());
		assertTrue(data.find("The Alchemical Hydra").getVariants().get(0).isBoss());
		for (GearData.TaskInfo task : data.getTasks())
		{
			assertNotNull(task.getName() + " has a reviewed prayer note", task.getNote());
			boolean seenBoss = false;
			for (GearData.Variant v : task.getVariants())
			{
				assertFalse(task.getName() + " lists a monster after a boss", seenBoss && !v.isBoss());
				seenBoss |= v.isBoss();
			}
		}
	}

	@Test
	public void weakness()
	{
		assertEquals("crush", data.find("Gargoyles").weakestMelee());
		assertTrue(data.find("Black dragons").isDragonfire());
		assertEquals("rock hammer", data.find("Gargoyles").getRequired().get(0).getName());
	}

	@Test
	public void searchFindsTasksAndBosses()
	{
		final List<String> cer = data.search("cerb", 8).stream().map(GearData.Match::label).collect(Collectors.toList());
		assertEquals("Cerberus is a task of its own", List.of("Cerberus"), cer);
		// Supreme counts for both the Dagannoth task and the Dagannoth Kings boss task
		assertEquals(List.of("Dagannoth Supreme (Dagannoth)", "Dagannoth Supreme (Dagannoth Kings)"),
			data.search("supreme", 8).stream().map(GearData.Match::label).collect(Collectors.toList()));
		final GearData.Match first = data.search("hell", 8).get(0);
		assertEquals("Hellhounds", first.getTask().getName());
		assertEquals(-1, first.getVariant());
		assertEquals("The Alchemical Hydra", data.search("alchemical", 8).get(0).getTask().getName());
		assertTrue(data.search("   ", 8).isEmpty());
		assertEquals(8, data.search("e", 8).size());
	}

	@Test
	public void mustHaves()
	{
		final GearData.TaskInfo zygomites = data.find("Mutated Zygomites");
		final Map<Integer, String> names = Map.of(7421, "Fungicide spray 10", 1, "Abyssal whip");
		assertTrue(GearData.missing(zygomites.getRequired(), Set.of(7421, 1), names::get).isEmpty());
		assertEquals("fungicide spray", GearData.missing(zygomites.getRequired(), Set.of(1), names::get).get(0).getName());

		final GearData.TaskInfo dragons = data.find("Black dragons");
		final Map<Integer, String> shield = Map.of(1540, "Anti-dragon shield", 11284, "Dragonfire shield");
		assertTrue(GearData.missing(dragons.getRequired(), Set.of(1540), shield::get).isEmpty());
		assertTrue(GearData.missing(dragons.getRequired(), Set.of(11284), shield::get).isEmpty());
		assertEquals(1, GearData.missing(dragons.getRequired(), Set.of(), shield::get).size());
	}

	@Test
	public void knowsWhichMonstersCountForATask()
	{
		final GearData gear = GearData.load(new com.google.gson.Gson());
		assertTrue(gear.isTarget("Dust Devils", "Dust devil"));
		assertTrue(gear.isTarget("Hellhounds", "Cerberus"));
		assertTrue(gear.isTarget("Blue Dragons", "Vorkath"));
		assertTrue(gear.isTarget("Aviansies", "Kree'arra"));
		assertTrue(!gear.isTarget("Hellhounds", "Hill Giant"));
		assertTrue(!gear.isTarget("Elves", "Guard"));
	}
}
