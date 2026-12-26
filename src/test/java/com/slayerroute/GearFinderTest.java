package com.slayerroute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.junit.Test;

public class GearFinderTest
{
	private static final DpsCalc.Fighter MAXED = new DpsCalc.Fighter(99, 99, 99, 99, 99, Boosts.NONE);
	private static final Map<String, Integer> LEVELS = Map.of("ATTACK", 99, "STRENGTH", 99, "DEFENCE", 99, "RANGED", 99, "MAGIC", 99);

	static OwnedItem item(int id, String name, int slot, int slash, int str)
	{
		return OwnedItem.builder().id(id).name(name).slot(slot).aslash(slash).str(str)
			.category(slot == DpsCalc.WEAPON ? "Slash Sword" : null).speed(4).build();
	}

	@Test
	public void picksStrongerItemsAndWeapon()
	{
		final OwnedItem scim = item(1, "Rune scimitar", DpsCalc.WEAPON, 45, 44);
		final OwnedItem amulet = item(2, "Amulet of strength", DpsCalc.NECK, 0, 10);
		final OwnedItem torture = item(3, "Amulet of torture", DpsCalc.NECK, 15, 10);
		final OwnedItem helm = item(4, "Slayer helmet", DpsCalc.HEAD, 0, 0);
		final OwnedItem neitiznot = item(5, "Helm of neitiznot", DpsCalc.HEAD, 0, 3);
		final Map<CombatStyle, DpsCalc.Result> r = GearFinder.find(List.of(scim, DpsCalcTest.WHIP, amulet, torture, helm, neitiznot),
			LEVELS, MAXED, DpsCalcTest.target(100), "Test", Map.of());
		final DpsCalc.Result melee = r.get(CombatStyle.MELEE);
		assertEquals(4151, melee.getGear().get(DpsCalc.WEAPON).getId());
		assertEquals(3, melee.getGear().get(DpsCalc.NECK).getId());
		// On task, the slayer helmet beats a few strength points
		assertEquals(4, melee.getGear().get(DpsCalc.HEAD).getId());
		assertFalse(r.containsKey(CombatStyle.RANGED));
	}

	@Test
	public void respectsRequirementsAndMustWear()
	{
		final OwnedItem whip = OwnedItem.builder().id(4151).name("Abyssal whip").slot(DpsCalc.WEAPON).aslash(82).str(82).speed(4)
			.category("Whip").requirements(Map.of("ATTACK", 70)).build();
		final OwnedItem scim = item(1, "Rune scimitar", DpsCalc.WEAPON, 45, 44);
		final OwnedItem earmuffs = item(6, "Earmuffs", DpsCalc.HEAD, 0, 0);
		final OwnedItem neitiznot = item(5, "Helm of neitiznot", DpsCalc.HEAD, 0, 3);
		final Predicate<OwnedItem> mustEarmuffs = i -> i.getId() == 6;
		final DpsCalc.Result melee = GearFinder.find(List.of(whip, scim, earmuffs, neitiznot), Map.of("ATTACK", 60), MAXED,
			DpsCalcTest.target(1), "Test", Map.of(DpsCalc.HEAD, mustEarmuffs)).get(CombatStyle.MELEE);
		assertEquals(1, melee.getGear().get(DpsCalc.WEAPON).getId());
		assertEquals(6, melee.getGear().get(DpsCalc.HEAD).getId());
	}

	@Test
	public void twoHandedWeaponsDropTheShield()
	{
		final OwnedItem godsword = OwnedItem.builder().id(11802).name("Armadyl godsword").slot(DpsCalc.WEAPON).twoHanded(true)
			.aslash(132).str(132).speed(6).category("2h Sword").build();
		final OwnedItem defender = item(12954, "Dragon defender", DpsCalc.SHIELD, 24, 6);
		final DpsCalc.Result melee = GearFinder.find(List.of(godsword, defender), LEVELS, MAXED, DpsCalcTest.target(1), "Test", Map.of())
			.get(CombatStyle.MELEE);
		assertEquals(11802, melee.getGear().get(DpsCalc.WEAPON).getId());
		assertFalse(melee.getGear().containsKey(DpsCalc.SHIELD));
	}

	@Test
	public void mustWearShieldRulesOutTwoHanders()
	{
		final OwnedItem godsword = OwnedItem.builder().id(11802).name("Armadyl godsword").slot(DpsCalc.WEAPON).twoHanded(true)
			.aslash(132).str(132).speed(6).category("2h Sword").build();
		final OwnedItem scim = item(1, "Rune scimitar", DpsCalc.WEAPON, 45, 44);
		final OwnedItem antifire = item(1540, "Anti-dragon shield", DpsCalc.SHIELD, 0, 0);
		final OwnedItem defender = item(12954, "Dragon defender", DpsCalc.SHIELD, 24, 6);
		final Predicate<OwnedItem> mustAntifire = i -> i.getId() == 1540;
		final DpsCalc.Result melee = GearFinder.find(List.of(godsword, scim, antifire, defender), LEVELS, MAXED, DpsCalcTest.target(1), "Test",
			Map.of(DpsCalc.SHIELD, mustAntifire)).get(CombatStyle.MELEE);
		assertEquals(1, melee.getGear().get(DpsCalc.WEAPON).getId());
		assertEquals(1540, melee.getGear().get(DpsCalc.SHIELD).getId());
	}

	@Test
	public void unchargedItemsAreSkipped()
	{
		assertTrue(GearFinder.isUnusable(OwnedItem.builder().id(1).name("Trident of the seas (uncharged)").slot(3).build()));
		assertTrue(GearFinder.isUnusable(OwnedItem.builder().id(1).name("Dharok's platebody 0").slot(4).build()));
		assertFalse(GearFinder.isUnusable(OwnedItem.builder().id(1).name("Dharok's platebody").slot(4).build()));
	}

	@Test
	public void findsVoidThoughNoSinglePieceHelps()
	{
		final OwnedItem torso = OwnedItem.builder().id(20).name("Fighter torso").slot(4).str(4).build();
		final List<OwnedItem> bank = List.of(DpsCalcTest.WHIP, torso,
			OwnedItem.builder().id(21).name("Void melee helm").slot(0).build(), OwnedItem.builder().id(22).name("Void knight top").slot(4).build(),
			OwnedItem.builder().id(23).name("Void knight robe").slot(7).build(), OwnedItem.builder().id(24).name("Void knight gloves").slot(9).build());
		final DpsCalc.Result melee = GearFinder.find(bank, LEVELS, MAXED, DpsCalcTest.target(100), "Test", Map.of()).get(CombatStyle.MELEE);
		assertEquals(22, melee.getGear().get(4).getId());
		assertEquals(28, melee.getMaxHit());
	}

	@Test
	public void immuneStylesAreLeftOut()
	{
		final GearData.Profile target = DpsCalcTest.target(1);
		TestAccess.set(target, "immune", List.of("melee"));
		assertTrue(GearFinder.find(List.of(DpsCalcTest.WHIP), LEVELS, MAXED, target, "Test", Map.of()).isEmpty());
	}

	@Test
	public void onlyHalberdsReachFlyingMonsters()
	{
		final GearData.Profile target = DpsCalcTest.target(1);
		TestAccess.set(target, "halberdOnly", true);
		final OwnedItem halberd = OwnedItem.builder().id(30).name("Dragon halberd").slot(3).twoHanded(true).aslash(95).str(89).speed(7).category("Polearm").build();
		final DpsCalc.Result melee = GearFinder.find(List.of(DpsCalcTest.WHIP, halberd), LEVELS, MAXED, target, "Aviansie", Map.of()).get(CombatStyle.MELEE);
		assertEquals(30, melee.getGear().get(DpsCalc.WEAPON).getId());
	}

	@Test
	public void unusualCrossbowsUseTheirOwnAmmo()
	{
		final OwnedItem dragonBolts = ammo(40, "Opal dragon bolts (e)", 122);
		final OwnedItem antler = ammo(41, "Moonlight antler bolts", 60);
		final OwnedItem rack = ammo(42, "Bolt rack", 55);
		final OwnedItem javelin = ammo(43, "Rune javelin", 124);
		final OwnedItem kebbit = ammo(44, "Kebbit bolts", 28);
		final List<OwnedItem> all = List.of(dragonBolts, antler, rack, javelin, kebbit);
		assertEquals(antler, DpsCalc.ammoFor(crossbow("Hunters' sunlight crossbow"), all, null));
		assertEquals(rack, DpsCalc.ammoFor(crossbow("Karil's crossbow 75"), all, null));
		assertEquals(javelin, DpsCalc.ammoFor(crossbow("Heavy ballista"), all, null));
		assertEquals(kebbit, DpsCalc.ammoFor(crossbow("Hunters' crossbow"), all, null));
		assertEquals(dragonBolts, DpsCalc.ammoFor(crossbow("Dragon hunter crossbow"), all, null));
		assertEquals(null, DpsCalc.ammoFor(crossbow("Rune crossbow"), all, null));
	}

	private static OwnedItem ammo(int id, String name, int strength)
	{
		return OwnedItem.builder().id(id).name(name).slot(DpsCalc.AMMO).rstr(strength).build();
	}

	private static OwnedItem crossbow(String name)
	{
		return OwnedItem.builder().id(50).name(name).slot(3).arange(80).speed(6).category("Crossbow").build();
	}
}
