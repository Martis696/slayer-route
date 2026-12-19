package com.slayerroute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class DpsCalcTest
{
	private static final DpsCalc.Fighter MAXED = new DpsCalc.Fighter(99, 99, 99, 99, 99, Boosts.NONE);
	private static final DpsCalc.Fighter BOOSTED = new DpsCalc.Fighter(99, 99, 99, 99, 99, Boosts.POTIONS_AND_PRAYERS);

	static GearData.Profile target(int defence)
	{
		final GearData.Profile p = new GearData.Profile();
		TestAccess.set(p, "defenceLevel", defence);
		TestAccess.set(p, "magicLevel", 1);
		TestAccess.set(p, "defence", Map.of("stab", 0, "slash", 0, "crush", 0, "magic", 0, "ranged", 0));
		return p;
	}

	static final OwnedItem WHIP = OwnedItem.builder().id(4151).name("Abyssal whip").slot(DpsCalc.WEAPON)
		.aslash(82).str(82).speed(4).category("Whip").build();
	static final OwnedItem MSB = OwnedItem.builder().id(861).name("Magic shortbow").slot(DpsCalc.WEAPON)
		.twoHanded(true).arange(69).speed(4).category("Bow").build();
	static final OwnedItem RUNE_ARROW = OwnedItem.builder().id(892).name("Rune arrow").slot(DpsCalc.AMMO).rstr(49).build();
	static final OwnedItem DRAGON_ARROW = OwnedItem.builder().id(11212).name("Dragon arrow").slot(DpsCalc.AMMO).rstr(60).build();
	static final OwnedItem TRIDENT = OwnedItem.builder().id(11905).name("Trident of the seas").slot(DpsCalc.WEAPON)
		.amagic(15).speed(4).category("Powered Staff").build();

	@Test
	public void whipMaxHits()
	{
		final Map<Integer, OwnedItem> worn = Map.of(DpsCalc.WEAPON, WHIP);
		final DpsCalc.Result plain = DpsCalc.melee(worn, MAXED, target(1), "Test");
		assertEquals(25, plain.getMaxHit());
		assertEquals(36, DpsCalc.melee(worn, BOOSTED, target(1), "Test").getMaxHit());
		assertEquals(4, plain.getSpeed());
	}

	@Test
	public void slayerHelmetAddsASixthOnMelee()
	{
		final OwnedItem helm = OwnedItem.builder().id(11864).name("Slayer helmet").slot(DpsCalc.HEAD).build();
		final Map<Integer, OwnedItem> worn = Map.of(DpsCalc.WEAPON, WHIP, DpsCalc.HEAD, helm);
		// floor(25 * 7/6) = 29
		assertEquals(29, DpsCalc.melee(worn, MAXED, target(1), "Test").getMaxHit());
	}

	@Test
	public void bowUsesBestArrowItCanFire()
	{
		final Map<Integer, OwnedItem> worn = Map.of(DpsCalc.WEAPON, MSB);
		final DpsCalc.Result r = DpsCalc.ranged(worn, List.of(MSB, RUNE_ARROW, DRAGON_ARROW), null, MAXED, target(1), "Test");
		assertNotNull(r);
		assertEquals(19, r.getMaxHit());
		assertEquals(892, r.getGear().get(DpsCalc.AMMO).getId());
		assertNull(DpsCalc.ranged(worn, List.of(MSB), null, MAXED, target(1), "Test"));
	}

	@Test
	public void tridentMaxHit()
	{
		final DpsCalc.Result r = DpsCalc.magic(Map.of(DpsCalc.WEAPON, TRIDENT), MAXED, target(1), "Test");
		assertEquals(28, r.getMaxHit());
	}

	@Test
	public void standardSpellsPickHighestAndUseWeakness()
	{
		final OwnedItem staff = OwnedItem.builder().id(1381).name("Staff of air").slot(DpsCalc.WEAPON).amagic(10).category("Staff").build();
		final GearData.Profile weak = target(1);
		TestAccess.set(weak, "element", "fire");
		TestAccess.set(weak, "weakness", 50);
		final DpsCalc.Result r = DpsCalc.magic(Map.of(DpsCalc.WEAPON, staff), MAXED, weak, "Test");
		// Fire Surge 24 + floor(24 * 50%) = 36
		assertEquals("Fire Surge", r.getHow());
		assertEquals(36, r.getMaxHit());
	}

	@Test
	public void kuraskOnlyTakesLeafBladedBroadAndMagicDart()
	{
		assertNull(DpsCalc.melee(Map.of(DpsCalc.WEAPON, WHIP), MAXED, target(1), "Kurask"));
		final OwnedItem leaf = OwnedItem.builder().id(4158).name("Leaf-bladed spear").slot(DpsCalc.WEAPON).astab(47).aslash(42).acrush(36)
			.str(50).speed(5).category("Spear").build();
		assertNotNull(DpsCalc.melee(Map.of(DpsCalc.WEAPON, leaf), MAXED, target(1), "Kurask"));
		assertNull(DpsCalc.ranged(Map.of(DpsCalc.WEAPON, MSB), List.of(RUNE_ARROW), null, MAXED, target(1), "Kurask"));
		final OwnedItem broad = OwnedItem.builder().id(4160).name("Broad arrows").slot(DpsCalc.AMMO).rstr(28).build();
		assertEquals(4160, DpsCalc.ranged(Map.of(DpsCalc.WEAPON, MSB), List.of(RUNE_ARROW, broad), null, MAXED, target(1), "Kurask")
			.getGear().get(DpsCalc.AMMO).getId());
		assertNull(DpsCalc.magic(Map.of(DpsCalc.WEAPON, TRIDENT), MAXED, target(1), "Turoth"));
		final OwnedItem slayerStaff = OwnedItem.builder().id(4170).name("Slayer's staff").slot(DpsCalc.WEAPON).amagic(12).category("Staff").build();
		final DpsCalc.Result dart = DpsCalc.magic(Map.of(DpsCalc.WEAPON, slayerStaff), MAXED, target(1), "Kurask");
		assertEquals("Magic Dart", dart.getHow());
		// 10 + floor(99 / 10)
		assertEquals(19, dart.getMaxHit());
	}

	@Test
	public void hitChance()
	{
		assertEquals(1 - 102 / (2.0 * 201), DpsCalc.hitChance(200, 100), 1e-9);
		assertEquals(100 / (2.0 * 201), DpsCalc.hitChance(100, 200), 1e-9);
	}

	@Test
	public void weaponsCanOnlyUseTheirAttackStyle()
	{
		assertNull(DpsCalc.melee(Map.of(DpsCalc.WEAPON, MSB), MAXED, target(1), "Test"));
		assertNull(DpsCalc.ranged(Map.of(DpsCalc.WEAPON, WHIP), List.of(), null, MAXED, target(1), "Test"));
		assertNull(DpsCalc.magic(Map.of(DpsCalc.WEAPON, WHIP), MAXED, target(1), "Test"));
		final Map<Integer, OwnedItem> none = new HashMap<>();
		assertEquals(1, DpsCalc.melee(none, MAXED, target(1), "Test").getMaxHit() > 0 ? 1 : 0);
	}
}
