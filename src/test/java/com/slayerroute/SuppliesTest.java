package com.slayerroute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class SuppliesTest
{
	@Test
	public void listsWhatTheMonsterNeeds()
	{
		final GearData.Profile dragon = DpsCalcTest.target(1);
		TestAccess.set(dragon, "dragonfire", true);
		TestAccess.set(dragon, "prayers", List.of("melee"));
		TestAccess.set(dragon, "maxHit", 50);
		final List<Supplies.Supply> list = Supplies.of(dragon, CombatStyle.RANGED, "Taverley Dungeon",
			List.of("Ranging potion(4)", "Shark", "Super restore(3)", "Cannon base"));
		assertEquals(List.of("Ranging potion", "Prayer potion", "Antifire potion", "Food", "Dwarf multicannon"),
			list.stream().map(Supplies.Supply::getName).collect(Collectors.toList()));
		assertEquals("Ranging potion", list.get(0).getOwned());
		assertEquals("Super restore", list.get(1).getOwned());
		assertNull(list.get(2).getOwned());
		assertEquals("Dwarf multicannon", list.get(4).getOwned());
	}

	@Test
	public void nothingExtraForAnEasyMonster()
	{
		assertEquals(1, Supplies.of(DpsCalcTest.target(1), CombatStyle.MELEE, null, List.of()).size());
	}
}
