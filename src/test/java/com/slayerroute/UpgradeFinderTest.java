package com.slayerroute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.Test;

public class UpgradeFinderTest
{
	private static final Map<String, Integer> LEVELS = Map.of("ATTACK", 80, "STRENGTH", 80, "RANGED", 80, "MAGIC", 80, "PRAYER", 70);
	private static final DpsCalc.Fighter FIGHTER = new DpsCalc.Fighter(80, 80, 80, 80, 70, Boosts.NONE);

	private static UpgradeFinder.Offer offer(OwnedItem item, long price)
	{
		return new UpgradeFinder.Offer(item, price);
	}

	@Test
	public void ranksUsefulItemsOnly()
	{
		final OwnedItem scimitar = GearFinderTest.item(1, "Rune scimitar", DpsCalc.WEAPON, 45, 44);
		final OwnedItem strength = GearFinderTest.item(2, "Amulet of strength", DpsCalc.NECK, 0, 10);
		final OwnedItem fury = GearFinderTest.item(3, "Amulet of fury", DpsCalc.NECK, 10, 8);
		final OwnedItem useless = GearFinderTest.item(4, "Leather boots", 10, 0, 0);
		final OwnedItem tooHigh = OwnedItem.builder().id(5).name("Big sword").slot(3).aslash(200).str(200).speed(4).category("Slash Sword")
			.requirements(Map.of("ATTACK", 90)).build();
		final UpgradeFinder.Target target = new UpgradeFinder.Target(DpsCalcTest.target(100), "Test", Map.of());
		final List<UpgradeFinder.Upgrade> found = UpgradeFinder.find(List.of(scimitar),
			List.of(offer(DpsCalcTest.WHIP, 1_500_000), offer(strength, 5_000), offer(fury, 3_000_000), offer(useless, 100), offer(tooHigh, 10),
				offer(scimitar, 15_000)), LEVELS, FIGHTER, List.of(target));
		final List<Integer> ids = found.stream().map(u -> u.getItem().getId()).collect(Collectors.toList());
		assertEquals(Integer.valueOf(4151), ids.get(0));
		assertTrue(ids.contains(2) && ids.contains(3));
		assertEquals(3, ids.size());
		// The cheap amulet is the best value though the whip is the bigger boost
		assertEquals(2, found.stream().max((a, b) -> Double.compare(a.value(), b.value())).get().getItem().getId());
	}
}
