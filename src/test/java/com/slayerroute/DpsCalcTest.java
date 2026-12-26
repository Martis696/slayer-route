package com.slayerroute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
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

	private static OwnedItem piece(int id, String name, int slot)
	{
		return OwnedItem.builder().id(id).name(name).slot(slot).build();
	}

	private static Map<Integer, OwnedItem> voidSet(String helm, boolean elite, OwnedItem weapon)
	{
		return Map.of(DpsCalc.WEAPON, weapon, 0, piece(1, helm, 0), 4, piece(2, elite ? "Elite void top" : "Void knight top", 4),
			7, piece(3, elite ? "Elite void robe" : "Void knight robe", 7), 9, piece(4, "Void knight gloves", 9));
	}

	@Test
	public void voidSetsCount()
	{
		// floor((99 + 3 + 8) * 1.1) = 121, (121 * 146 + 320) / 640 = 28
		assertEquals(28, DpsCalc.melee(voidSet("Void melee helm", false, WHIP), MAXED, target(1), "Test").getMaxHit());
		// The wrong helmet gives nothing
		assertEquals(25, DpsCalc.melee(voidSet("Void ranger helm", false, WHIP), MAXED, target(1), "Test").getMaxHit());
		final int normal = DpsCalc.ranged(voidSet("Void ranger helm", false, MSB), List.of(RUNE_ARROW), null, BOOSTED, target(200), "Test").getMaxHit();
		final int elite = DpsCalc.ranged(voidSet("Void ranger helm", true, MSB), List.of(RUNE_ARROW), null, BOOSTED, target(200), "Test").getMaxHit();
		assertTrue(elite >= normal);
		assertTrue(normal > DpsCalc.ranged(Map.of(DpsCalc.WEAPON, MSB), List.of(RUNE_ARROW), null, BOOSTED, target(200), "Test").getMaxHit());
	}

	@Test
	public void twistedBowFollowsTheWikiTable()
	{
		// Wiki: 114.15% and 164.11% at 150 Magic, 140% and 215.11% from 250
		assertEquals(114, DpsCalc.twistedBowAccuracy(150));
		assertEquals(164, DpsCalc.twistedBowDamage(150));
		assertEquals(140, DpsCalc.twistedBowAccuracy(250));
		assertEquals(215, DpsCalc.twistedBowDamage(300), 1);
		assertEquals(40, DpsCalc.twistedBowAccuracy(0), 1);
		assertEquals(54, DpsCalc.twistedBowDamage(0), 1);
	}

	@Test
	public void crystalArmourOnlyHelpsCrystalBows()
	{
		final OwnedItem bowfa = OwnedItem.builder().id(5).name("Bow of faerdhinen (c)").slot(3).twoHanded(true).arange(128).rstr(106).speed(5)
			.category("Bow").build();
		final Map<Integer, OwnedItem> set = Map.of(3, bowfa, 0, piece(1, "Crystal helm", 0), 4, piece(2, "Crystal body", 4), 7, piece(3, "Crystal legs", 7));
		final int plain = DpsCalc.ranged(Map.of(3, bowfa), List.of(), null, MAXED, target(100), "Test").getMaxHit();
		// (99 + 8 or 11) * 170 / 640 is 28 or 29, and the set adds 15%
		assertEquals((int) (plain * 1.15), DpsCalc.ranged(set, List.of(), null, MAXED, target(100), "Test").getMaxHit());
	}

	@Test
	public void scytheHitsBigMonstersThreeTimes()
	{
		final OwnedItem scythe = OwnedItem.builder().id(6).name("Scythe of vitur").slot(3).twoHanded(true).aslash(125).str(75).speed(5)
			.category("Scythe").build();
		final GearData.Profile big = target(1);
		TestAccess.set(big, "size", 3);
		final int one = DpsCalc.melee(Map.of(3, scythe), MAXED, target(1), "Test").getMaxHit();
		assertEquals(one + one / 2 + one / 2 / 2, DpsCalc.melee(Map.of(3, scythe), MAXED, big, "Test").getMaxHit());
	}

	@Test
	public void dragonHunterCrossbowAddsToTheSlayerHelmet()
	{
		final OwnedItem dhcb = OwnedItem.builder().id(7).name("Dragon hunter crossbow").slot(3).arange(95).speed(6).category("Crossbow").build();
		final OwnedItem bolts = OwnedItem.builder().id(8).name("Runite bolts").slot(13).rstr(115).build();
		final GearData.Profile dragon = target(1);
		TestAccess.set(dragon, "dragon", true);
		final int base = DpsCalc.ranged(Map.of(3, dhcb), List.of(bolts), null, MAXED, target(1), "Test").getMaxHit();
		final int both = DpsCalc.ranged(Map.of(3, dhcb, 0, piece(9, "Slayer helmet (i)", 0)), List.of(bolts), null, MAXED, dragon, "Test").getMaxHit();
		assertEquals((int) Math.floor(base * 1.40 + 1e-9), both);
	}

	@Test
	public void fangHitsMoreOften()
	{
		assertTrue(DpsCalc.fangHitChance(10000, 20000) > DpsCalc.hitChance(10000, 20000));
		assertEquals(1 - 102.0 * 203 / (6.0 * 201 * 201), DpsCalc.fangHitChance(200, 100), 1e-9);
	}

	@Test
	public void ayakMaxHit()
	{
		final OwnedItem ayak = OwnedItem.builder().id(10).name("Eye of ayak").slot(3).amagic(30).speed(3).category("Powered Staff").build();
		final DpsCalc.Result r = DpsCalc.magic(Map.of(3, ayak), MAXED, target(1), "Test");
		assertEquals(27, r.getMaxHit());
		assertEquals(3, r.getSpeed());
	}
}
