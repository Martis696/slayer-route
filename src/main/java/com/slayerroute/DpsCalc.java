package com.slayerroute;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import lombok.Value;

/**
 * Expected damage per second of one outfit against one monster, with the Old School RuneScape Wiki's published
 * formulas (Damage per second/Melee, /Ranged and /Magic, Elemental weakness, and the pages of the items and sets named
 * below). Special attacks, enchanted bolt effects and weapon effects that build up over time are not counted.
 */
final class DpsCalc
{
	static final int HEAD = 0;
	static final int NECK = 2;
	static final int WEAPON = 3;
	static final int SHIELD = 5;
	static final int AMMO = 13;

	private static final double TICK = 0.6;

	private static final int BODY = 4;
	private static final int LEGS = 7;
	private static final int HANDS = 9;

	private DpsCalc()
	{
	}

	// ---------------------------------------------------------------- sets

	private static boolean wears(Map<Integer, OwnedItem> worn, int slot, String part)
	{
		final OwnedItem item = worn.get(slot);
		return item != null && lower(item).contains(part);
	}

	/**
	 * @param helm the helmet that picks the effect, such as "void melee helm"
	 */
	private static boolean isVoid(Map<Integer, OwnedItem> worn, String helm)
	{
		return wears(worn, HEAD, helm) && wears(worn, HANDS, "void knight gloves") && isVoidPiece(worn, BODY, "top")
			&& isVoidPiece(worn, LEGS, "robe");
	}

	private static boolean isVoidPiece(Map<Integer, OwnedItem> worn, int slot, String part)
	{
		return wears(worn, slot, "void") && wears(worn, slot, part);
	}

	private static boolean isElite(Map<Integer, OwnedItem> worn)
	{
		return wears(worn, BODY, "elite void") && wears(worn, LEGS, "elite void");
	}

	private static boolean isCrystalBow(OwnedItem weapon)
	{
		return lower(weapon).contains("crystal bow") || lower(weapon).contains("faerdhinen");
	}

	private static boolean isObsidianWeapon(OwnedItem weapon)
	{
		final String name = lower(weapon);
		return name.startsWith("tzhaar-ket-") || name.startsWith("toktz-xil-ak") || name.startsWith("toktz-xil-ek");
	}

	/**
	 * Percent of normal accuracy the twisted bow has against this much magic
	 */
	static int twistedBowAccuracy(int magic)
	{
		final int m = Math.min(magic, 250);
		final int far = 3 * m / 10 - 100;
		return Math.min(140, 140 + (3 * m - 10) / 100 - far * far / 100);
	}

	/**
	 * Percent of normal damage the twisted bow does against this much magic
	 */
	static int twistedBowDamage(int magic)
	{
		final int m = Math.min(magic, 250);
		final int far = 3 * m / 10 - 140;
		return Math.min(250, 250 + (3 * m - 14) / 100 - far * far / 100);
	}

	/**
	 * The player's real levels and the boosts to assume
	 */
	@Value
	static class Fighter
	{
		int attack;
		int strength;
		int ranged;
		int magic;
		int prayer;
		Boosts boosts;
	}

	@Value
	static class Result
	{
		CombatStyle style;
		double dps;
		int maxHit;
		/**
		 * Chance to hit, 0 to 1
		 */
		double accuracy;
		/**
		 * Game ticks per attack
		 */
		int speed;
		/**
		 * How to attack, such as "Slash, aggressive" or "Fire Surge"
		 */
		String how;
		/**
		 * Worn items by slot, with the arrows, bolts or darts used in the ammo slot
		 */
		Map<Integer, OwnedItem> gear;
	}

	private enum Melee
	{
		STAB, SLASH, CRUSH
	}

	// ---------------------------------------------------------------- melee

	/**
	 * Attack types a weapon category can use, from the Wiki's weapon types
	 */
	static List<Melee> meleeTypes(@Nullable OwnedItem weapon)
	{
		if (weapon == null)
		{
			return List.of(Melee.CRUSH);
		}
		final String category = weapon.getCategory() == null ? "" : weapon.getCategory().toLowerCase(Locale.ENGLISH);
		switch (category)
		{
			case "whip":
			case "salamander":
				return List.of(Melee.SLASH);
			case "slash sword":
			case "claw":
			case "polearm":
				return List.of(Melee.SLASH, Melee.STAB);
			case "stab sword":
				return List.of(Melee.STAB, Melee.SLASH);
			case "blunt":
			case "bludgeon":
			case "bulwark":
			case "flail":
			case "staff":
			case "polestaff":
			case "unarmed":
				return List.of(Melee.CRUSH);
			case "spiked":
			case "partisan":
			case "pickaxe":
				return List.of(Melee.CRUSH, Melee.STAB);
			case "axe":
			case "2h sword":
			case "scythe":
				return List.of(Melee.SLASH, Melee.CRUSH);
			case "spear":
			case "banner":
			case "bladed staff":
			case "multi-melee":
				return List.of(Melee.STAB, Melee.SLASH, Melee.CRUSH);
			default:
				// Unknown weapon: its best attack type only
				final int stab = weapon.getAstab();
				final int slash = weapon.getAslash();
				final int crush = weapon.getAcrush();
				return List.of(stab >= slash && stab >= crush ? Melee.STAB : slash >= crush ? Melee.SLASH : Melee.CRUSH);
		}
	}

	static boolean isMeleeWeapon(OwnedItem weapon)
	{
		final String category = weapon.getCategory();
		if (category != null)
		{
			switch (category.toLowerCase(Locale.ENGLISH))
			{
				case "bow":
				case "crossbow":
				case "thrown":
				case "chinchompas":
				case "powered staff":
				case "blaster":
				case "gun":
					return false;
				default:
					return true;
			}
		}
		return weapon.getArange() <= 0 && (weapon.getStr() > 0 || Math.max(weapon.getAstab(), Math.max(weapon.getAslash(), weapon.getAcrush())) > 0);
	}

	@Nullable
	static Result melee(Map<Integer, OwnedItem> worn, Fighter fighter, GearData.Profile target, String targetName)
	{
		final OwnedItem weapon = worn.get(WEAPON);
		if (weapon != null && !isMeleeWeapon(weapon))
		{
			return null;
		}
		if (leafOnly(targetName) && (weapon == null || !lower(weapon).contains("leaf-bladed")))
		{
			return null;
		}
		if (target.isHalberdOnly() && (weapon == null || !"polearm".equalsIgnoreCase(weapon.getCategory())))
		{
			return null;
		}
		if ((target.isVampyre() || flailOnly(targetName)) && (weapon == null || !isVampyreWeapon(weapon)))
		{
			return null;
		}
		int stab = 0;
		int slash = 0;
		int crush = 0;
		int strength = 0;
		for (Map.Entry<Integer, OwnedItem> e : worn.entrySet())
		{
			if (e.getKey() == AMMO)
			{
				continue;
			}
			stab += e.getValue().getAstab();
			slash += e.getValue().getAslash();
			crush += e.getValue().getAcrush();
			strength += e.getValue().getStr();
		}

		final boolean potions = fighter.getBoosts() != Boosts.NONE;
		final boolean prayers = fighter.getBoosts() == Boosts.POTIONS_AND_PRAYERS;
		final int attackLevel = fighter.getAttack() + (potions ? 5 + fighter.getAttack() * 15 / 100 : 0);
		final int strengthLevel = fighter.getStrength() + (potions ? 5 + fighter.getStrength() * 15 / 100 : 0);
		double prayerAttack = 1;
		double prayerStrength = 1;
		if (prayers && fighter.getPrayer() >= 70)
		{
			prayerAttack = 1.2;
			prayerStrength = 1.23;
		}
		else if (prayers && fighter.getPrayer() >= 34)
		{
			prayerAttack = 1.15;
			prayerStrength = 1.15;
		}

		// Salve amulet against undead, otherwise a Slayer helmet or black mask on task; they don't stack
		double gear = 1;
		final OwnedItem neck = worn.get(NECK);
		final OwnedItem head = worn.get(HEAD);
		if (target.isUndead() && neck != null && isSalveE(neck))
		{
			gear = 1.2;
		}
		else if (target.isUndead() && neck != null && isSalve(neck))
		{
			gear = 7.0 / 6;
		}
		else if (head != null && isSlayerHead(head))
		{
			gear = 7.0 / 6;
		}

		double specialAccuracy = 1;
		double specialDamage = 1;
		if (weapon != null)
		{
			final String name = lower(weapon);
			if (target.isDragon() && name.contains("dragon hunter lance"))
			{
				specialAccuracy = 1.2;
				specialDamage = 1.2;
			}
			else if (target.isDemon() && (name.contains("arclight") || name.contains("emberlight")))
			{
				specialAccuracy = 1.7;
				specialDamage = 1.7;
			}
			else if (target.isDemon() && (name.contains("silverlight") || name.contains("darklight")))
			{
				specialDamage = 1.6;
			}
			else if (target.isKalphite() && name.contains("keris"))
			{
				specialDamage = 4.0 / 3;
				specialAccuracy = name.contains("breaching") ? 4.0 / 3 : 1;
			}
			else if (name.contains("leaf-bladed battleaxe") && isLeafTarget(targetName))
			{
				specialDamage = 1.175;
			}
		}

		final boolean voidSet = isVoid(worn, "void melee helm");
		double crushOnly = 1;
		crushOnly += wears(worn, HEAD, "inquisitor's") ? 0.005 : 0;
		crushOnly += wears(worn, BODY, "inquisitor's") ? 0.01 : 0;
		crushOnly += wears(worn, LEGS, "inquisitor's") ? 0.01 : 0;
		if (weapon != null && isObsidianWeapon(weapon))
		{
			if (wears(worn, HEAD, "obsidian helmet") && wears(worn, BODY, "obsidian platebody") && wears(worn, LEGS, "obsidian platelegs"))
			{
				specialAccuracy *= 1.1;
				specialDamage *= 1.1;
			}
			if (neck != null && lower(neck).contains("berserker necklace"))
			{
				specialDamage *= 1.2;
			}
		}
		final boolean scythe = weapon != null && lower(weapon).contains("scythe of vitur");
		final boolean fang = weapon != null && lower(weapon).contains("osmumten's fang");
		final int extraHit = weapon != null && lower(weapon).contains("colossal blade") ? 2 * Math.min(target.getSize(), 5) : 0;

		final int speed = weapon == null || weapon.getSpeed() <= 0 ? 4 : weapon.getSpeed();
		Result best = null;
		for (Melee type : meleeTypes(weapon))
		{
			final int bonus = type == Melee.STAB ? stab : type == Melee.SLASH ? slash : crush;
			final int defence = target.getDefence().getOrDefault(type.name().toLowerCase(Locale.ENGLISH), 0);
			for (boolean aggressive : new boolean[]{false, true})
			{
				int effectiveAttack = (int) Math.floor(attackLevel * prayerAttack) + (aggressive ? 0 : 3) + 8;
				int effectiveStrength = (int) Math.floor(strengthLevel * prayerStrength) + (aggressive ? 3 : 0) + 8;
				if (voidSet)
				{
					effectiveAttack = effectiveAttack * 11 / 10;
					effectiveStrength = effectiveStrength * 11 / 10;
				}
				final double crush1 = type == Melee.CRUSH ? crushOnly : 1;
				int maxHit = (effectiveStrength * (strength + 64) + 320) / 640 + extraHit;
				maxHit = (int) Math.floor(maxHit * gear);
				maxHit = (int) Math.floor(maxHit * specialDamage * crush1);
				long attackRoll = (long) Math.floor((long) effectiveAttack * (bonus + 64) * gear);
				attackRoll = (long) Math.floor(attackRoll * specialAccuracy * crush1);
				final long defenceRoll = (long) (target.getDefenceLevel() + 9) * (defence + 64);
				double accuracy = hitChance(attackRoll, defenceRoll);
				double dps = dps(accuracy, maxHit, speed);
				if (fang)
				{
					// Hits between 15% and 85% of the max, and stabs roll accuracy twice
					accuracy = type == Melee.STAB ? fangHitChance(attackRoll, defenceRoll) : accuracy;
					dps = accuracy * maxHit / 2.0 / (speed * TICK);
					maxHit -= maxHit * 15 / 100;
				}
				else if (scythe)
				{
					// Bigger monsters are hit two or three times, each for half of the one before
					int hit = maxHit;
					for (int i = 1; i < Math.min(target.getSize(), 3); i++)
					{
						hit /= 2;
						dps += dps(accuracy, hit, speed);
						maxHit += hit;
					}
				}
				if (best == null || dps > best.getDps())
				{
					best = new Result(CombatStyle.MELEE, dps, maxHit, accuracy, speed,
						capital(type.name()) + ", " + (aggressive ? "aggressive" : "accurate"), new LinkedHashMap<>(worn));
				}
			}
		}
		return best;
	}

	// ---------------------------------------------------------------- ranged

	static boolean isRangedWeapon(OwnedItem weapon)
	{
		final String category = weapon.getCategory() == null ? "" : weapon.getCategory().toLowerCase(Locale.ENGLISH);
		return category.equals("bow") || category.equals("crossbow") || category.equals("thrown") || lower(weapon).contains("blowpipe");
	}

	/**
	 * Bows that need no arrows
	 */
	static boolean isAmmoless(OwnedItem weapon)
	{
		final String name = lower(weapon);
		return name.contains("crystal bow") || name.contains("faerdhinen") || name.contains("corrupted bow")
			|| name.contains("craw's bow") || name.contains("webweaver bow") || name.contains("venator bow");
	}

	private static final List<String> ARROWS = List.of("bronze", "iron", "steel", "mithril", "adamant", "rune", "amethyst", "dragon");

	/**
	 * Arrow tier from 1 (bronze) to 8 (dragon), 0 when it is not a normal arrow
	 */
	static int arrowTier(OwnedItem ammo)
	{
		final String name = lower(ammo);
		if (!name.contains("arrow") || name.contains("ogre") || name.contains("brutal"))
		{
			return 0;
		}
		if (name.startsWith("broad"))
		{
			// Broad arrows need 55 Slayer and fit bows from the willow bow up
			return 4;
		}
		for (int i = 0; i < ARROWS.size(); i++)
		{
			if (name.startsWith(ARROWS.get(i)))
			{
				return i + 1;
			}
		}
		return 0;
	}

	/**
	 * The best arrow tier a bow can fire
	 */
	static int bowTier(OwnedItem bow)
	{
		final String name = lower(bow);
		if (name.contains("twisted bow") || name.contains("dark bow") || name.contains("scorching bow"))
		{
			return 8;
		}
		if (name.startsWith("magic"))
		{
			return 7;
		}
		if (name.startsWith("yew") || name.contains("3rd age bow"))
		{
			return 6;
		}
		if (name.startsWith("maple"))
		{
			return 5;
		}
		if (name.startsWith("willow"))
		{
			return 4;
		}
		if (name.startsWith("oak"))
		{
			return 3;
		}
		if (name.startsWith("shortbow") || name.startsWith("longbow"))
		{
			return 2;
		}
		return 6;
	}

	/**
	 * Bolt tier from 1 (bronze) to 7 (dragon), 0 when it is not a bolt a crossbow fires
	 */
	static int boltTier(OwnedItem ammo)
	{
		final String name = lower(ammo);
		if (!name.contains("bolts") || name.contains("rack") || name.contains("kebbit") || name.contains("antler") || name.startsWith("bone"))
		{
			return 0;
		}
		if (name.contains("dragon bolts") || name.startsWith("amethyst"))
		{
			return 7;
		}
		if (name.startsWith("runite") || name.startsWith("dragonstone") || name.startsWith("onyx") || name.startsWith("broad"))
		{
			return 6;
		}
		if (name.startsWith("adamant") || name.startsWith("ruby") || name.startsWith("diamond"))
		{
			return 5;
		}
		if (name.startsWith("mithril") || name.startsWith("sapphire") || name.startsWith("emerald"))
		{
			return 4;
		}
		if (name.startsWith("steel") || name.startsWith("topaz") || name.startsWith("pearl"))
		{
			return 3;
		}
		if (name.startsWith("iron") || name.startsWith("jade") || name.startsWith("silver"))
		{
			return 2;
		}
		return 1;
	}

	/**
	 * The best bolt tier a crossbow can fire
	 */
	static int crossbowTier(OwnedItem crossbow)
	{
		final String name = lower(crossbow);
		if (name.startsWith("dragon") || name.startsWith("armadyl") || name.startsWith("zaryte"))
		{
			return 7;
		}
		if (name.startsWith("rune"))
		{
			return 6;
		}
		if (name.startsWith("adamant"))
		{
			return 5;
		}
		if (name.startsWith("mithril"))
		{
			return 4;
		}
		if (name.startsWith("steel"))
		{
			return 3;
		}
		if (name.startsWith("iron") || name.startsWith("blurite"))
		{
			return 2;
		}
		if (name.startsWith("bronze") || name.startsWith("crossbow"))
		{
			return 1;
		}
		return 6;
	}

	/**
	 * The names of the only ammunition an unusual weapon fires, null for a normal bow or crossbow
	 */
	@Nullable
	private static String onlyAmmo(OwnedItem weapon)
	{
		final String name = lower(weapon);
		if (name.contains("ballista"))
		{
			return ".* javelin.*";
		}
		if (name.startsWith("karil's crossbow"))
		{
			return "bolt rack.*";
		}
		if (name.startsWith("hunters' sunlight crossbow"))
		{
			return "(sunlight|moonlight) antler bolts.*";
		}
		if (name.startsWith("hunters' crossbow") || name.startsWith("hunter's crossbow"))
		{
			return "(long )?kebbit bolts.*";
		}
		if (name.startsWith("dorgeshuun crossbow"))
		{
			return "bone bolts.*";
		}
		// Ogre bows and the atlatl work in their own way, so they are never suggested
		return name.contains("ogre bow") || name.contains("atlatl") ? "(?!)" : null;
	}

	/**
	 * The arrows, bolts or darts the weapon uses, the best by ranged strength; null when it needs none. A
	 * {@code forced} item is used when it fits.
	 *
	 * @return null and sets nothing when the weapon needs ammunition the player doesn't have
	 */
	@Nullable
	static OwnedItem ammoFor(OwnedItem weapon, Collection<OwnedItem> owned, @Nullable OwnedItem forced)
	{
		final String category = weapon.getCategory() == null ? "" : weapon.getCategory().toLowerCase(Locale.ENGLISH);
		final String special = onlyAmmo(weapon);
		OwnedItem best = null;
		for (OwnedItem item : owned)
		{
			final boolean fits;
			if (special != null)
			{
				fits = item.getSlot() == AMMO && lower(item).matches(special);
			}
			else if (lower(weapon).contains("blowpipe"))
			{
				fits = lower(item).contains("dart") && !lower(item).contains("blowpipe") && item.getSlot() == WEAPON;
			}
			else if (category.equals("bow"))
			{
				final int tier = arrowTier(item);
				fits = item.getSlot() == AMMO && tier > 0 && tier <= bowTier(weapon);
			}
			else if (category.equals("crossbow"))
			{
				final int tier = boltTier(item);
				fits = item.getSlot() == AMMO && tier > 0 && tier <= crossbowTier(weapon);
			}
			else
			{
				fits = false;
			}
			if (!fits)
			{
				continue;
			}
			if (forced != null && item.getId() == forced.getId())
			{
				return item;
			}
			if (best == null || item.getRstr() > best.getRstr() || item.getRstr() == best.getRstr() && item.getId() < best.getId())
			{
				best = item;
			}
		}
		return best;
	}

	static boolean needsAmmo(OwnedItem weapon)
	{
		final String category = weapon.getCategory() == null ? "" : weapon.getCategory().toLowerCase(Locale.ENGLISH);
		return lower(weapon).contains("blowpipe") || category.equals("crossbow") || category.equals("bow") && !isAmmoless(weapon);
	}

	@Nullable
	static Result ranged(Map<Integer, OwnedItem> worn, Collection<OwnedItem> owned, @Nullable OwnedItem forcedAmmo, Fighter fighter,
		GearData.Profile target, String targetName)
	{
		final OwnedItem weapon = worn.get(WEAPON);
		if (weapon == null || !isRangedWeapon(weapon) || target.isVampyre() || flailOnly(targetName))
		{
			return null;
		}
		final boolean broadOnly = leafOnly(targetName);
		if (broadOnly && (!needsAmmo(weapon) || lower(weapon).contains("blowpipe")))
		{
			// Kurask and turoth only take damage from broad arrows and bolts
			return null;
		}
		final Collection<OwnedItem> ammoChoices = broadOnly ? filterBroad(owned) : owned;
		final OwnedItem ammo = needsAmmo(weapon) ? ammoFor(weapon, ammoChoices, forcedAmmo) : null;
		if (needsAmmo(weapon) && ammo == null)
		{
			return null;
		}
		int attack = 0;
		int strength = 0;
		for (Map.Entry<Integer, OwnedItem> e : worn.entrySet())
		{
			if (e.getKey() != AMMO)
			{
				attack += e.getValue().getArange();
				strength += e.getValue().getRstr();
			}
		}
		final boolean blowpipe = lower(weapon).contains("blowpipe");
		if (ammo != null)
		{
			// Darts in a blowpipe add only their ranged strength
			attack += blowpipe ? 0 : ammo.getArange();
			strength += ammo.getRstr();
		}

		final boolean potions = fighter.getBoosts() != Boosts.NONE;
		final boolean prayers = fighter.getBoosts() == Boosts.POTIONS_AND_PRAYERS;
		final int level = fighter.getRanged() + (potions ? 4 + fighter.getRanged() * 10 / 100 : 0);
		double prayerAttack = 1;
		double prayerStrength = 1;
		if (prayers && fighter.getPrayer() >= 74)
		{
			prayerAttack = 1.2;
			prayerStrength = 1.23;
		}
		else if (prayers && fighter.getPrayer() >= 44)
		{
			prayerAttack = 1.15;
			prayerStrength = 1.15;
		}

		double gear = 1;
		final OwnedItem neck = worn.get(NECK);
		final OwnedItem head = worn.get(HEAD);
		if (target.isUndead() && neck != null && isSalveE(neck) && isImbued(neck))
		{
			gear = 1.2;
		}
		else if (target.isUndead() && neck != null && isSalve(neck) && isImbued(neck))
		{
			gear = 7.0 / 6;
		}
		else if (head != null && isSlayerHead(head) && isImbued(head))
		{
			gear = 1.15;
		}
		double specialAccuracy = 1;
		double specialDamage = 1;
		final String weaponName = lower(weapon);
		double baneAccuracy = 0;
		double baneDamage = 0;
		if (target.isDragon() && weaponName.contains("dragon hunter crossbow"))
		{
			baneAccuracy = 0.3;
			baneDamage = 0.25;
		}
		else if (target.isDemon() && weaponName.contains("scorching bow"))
		{
			baneAccuracy = 0.3;
			baneDamage = 0.3;
		}
		if (gear == 1.15)
		{
			// These add to the Slayer helmet's bonus, where a salve amulet multiplies with them
			specialAccuracy = (gear + baneAccuracy) / gear;
			specialDamage = (gear + baneDamage) / gear;
		}
		else
		{
			specialAccuracy = 1 + baneAccuracy;
			specialDamage = 1 + baneDamage;
		}
		if (weaponName.contains("twisted bow"))
		{
			final int magic = Math.max(target.getMagicLevel(), target.getMagicBonus());
			specialAccuracy *= twistedBowAccuracy(magic) / 100.0;
			specialDamage *= twistedBowDamage(magic) / 100.0;
		}
		if (isCrystalBow(weapon))
		{
			final boolean helm = wears(worn, HEAD, "crystal helm");
			final boolean body = wears(worn, BODY, "crystal body");
			final boolean legs = wears(worn, LEGS, "crystal legs");
			specialAccuracy *= 1 + (helm ? 0.05 : 0) + (body ? 0.15 : 0) + (legs ? 0.10 : 0);
			specialDamage *= 1 + (helm ? 0.025 : 0) + (body ? 0.075 : 0) + (legs ? 0.05 : 0);
		}
		final boolean voidSet = isVoid(worn, "void ranger helm");
		final double voidDamage = !voidSet ? 1 : isElite(worn) ? 1.125 : 1.1;
		// Charged Tonalztics of Ralos throw two, each for up to 75% of the max hit
		final boolean ralos = weaponName.contains("tonalztics of ralos");

		final String category = weapon.getCategory() == null ? "" : weapon.getCategory().toLowerCase(Locale.ENGLISH);
		final String armour = category.equals("crossbow") ? "heavy" : category.equals("bow") ? "standard" : "light";
		final int defence = target.getArmour().getOrDefault(armour, target.getDefence().getOrDefault("ranged", 0));
		final int weaponSpeed = weapon.getSpeed() <= 0 ? 5 : weapon.getSpeed();

		Result best = null;
		for (boolean rapid : new boolean[]{false, true})
		{
			int effective = (int) Math.floor(level * prayerAttack) + (rapid ? 0 : 3) + 8;
			int effectiveStrength = (int) Math.floor(level * prayerStrength) + (rapid ? 0 : 3) + 8;
			effective = voidSet ? effective * 11 / 10 : effective;
			effectiveStrength = (int) Math.floor(effectiveStrength * voidDamage);
			int maxHit = (int) Math.floor(0.5 + effectiveStrength * (strength + 64) / 640.0);
			// Rounded once, so an additive bonus such as 1.15 + 0.25 isn't cut twice
			maxHit = (int) Math.floor(maxHit * gear * specialDamage + 1e-9);
			long attackRoll = (long) Math.floor((long) effective * (attack + 64) * gear);
			attackRoll = (long) Math.floor(attackRoll * specialAccuracy);
			final long defenceRoll = (long) (target.getDefenceLevel() + 9) * (defence + 64);
			final double accuracy = hitChance(attackRoll, defenceRoll);
			final int speed = rapid ? weaponSpeed - 1 : weaponSpeed;
			double dps = dps(accuracy, maxHit, speed);
			if (ralos)
			{
				final int each = maxHit * 3 / 4;
				dps = 2 * dps(accuracy, each, speed);
				maxHit = 2 * each;
			}
			if (best == null || dps > best.getDps())
			{
				final Map<Integer, OwnedItem> gearUsed = new LinkedHashMap<>(worn);
				gearUsed.remove(AMMO);
				if (ammo != null)
				{
					gearUsed.put(AMMO, ammo);
				}
				best = new Result(CombatStyle.RANGED, dps, maxHit, accuracy, speed, rapid ? "Rapid" : "Accurate", gearUsed);
			}
		}
		return best;
	}

	// ---------------------------------------------------------------- magic

	@Value
	static class Spell
	{
		String name;
		int level;
		int maxHit;
		String element;
	}

	/**
	 * The standard spellbook's elemental combat spells
	 */
	static final List<Spell> SPELLS = List.of(
		new Spell("Wind Strike", 1, 2, "air"), new Spell("Water Strike", 5, 4, "water"),
		new Spell("Earth Strike", 9, 6, "earth"), new Spell("Fire Strike", 13, 8, "fire"),
		new Spell("Wind Bolt", 17, 9, "air"), new Spell("Water Bolt", 23, 10, "water"),
		new Spell("Earth Bolt", 29, 11, "earth"), new Spell("Fire Bolt", 35, 12, "fire"),
		new Spell("Wind Blast", 41, 13, "air"), new Spell("Water Blast", 47, 14, "water"),
		new Spell("Earth Blast", 53, 15, "earth"), new Spell("Fire Blast", 59, 16, "fire"),
		new Spell("Wind Wave", 62, 17, "air"), new Spell("Water Wave", 65, 18, "water"),
		new Spell("Earth Wave", 70, 19, "earth"), new Spell("Fire Wave", 75, 20, "fire"),
		new Spell("Wind Surge", 81, 21, "air"), new Spell("Water Surge", 85, 22, "water"),
		new Spell("Earth Surge", 90, 23, "earth"), new Spell("Fire Surge", 95, 24, "fire"));

	/**
	 * Base max hit of a staff that casts its own spell at this magic level, or -1 when it isn't one
	 */
	static int poweredMaxHit(OwnedItem weapon, int magic)
	{
		final String name = lower(weapon);
		if (name.contains("tumeken's shadow"))
		{
			return magic / 3 + 1;
		}
		if (name.contains("sanguinesti staff"))
		{
			return magic / 3 - 1;
		}
		if (name.contains("trident of the swamp"))
		{
			return magic / 3 - 2;
		}
		if (name.contains("trident of the seas"))
		{
			return magic / 3 - 5;
		}
		if (name.contains("warped sceptre"))
		{
			return (8 * magic + 96) / 37;
		}
		if (name.contains("eye of ayak"))
		{
			return magic / 3 - 6;
		}
		if (name.contains("accursed sceptre"))
		{
			return magic / 3 - 6;
		}
		if (name.contains("thammaron's sceptre"))
		{
			return magic / 3 - 8;
		}
		return -1;
	}

	static boolean canAutocast(OwnedItem weapon)
	{
		final String category = weapon.getCategory() == null ? "" : weapon.getCategory().toLowerCase(Locale.ENGLISH);
		return category.equals("staff") || category.equals("bladed staff");
	}

	static boolean isMagicWeapon(OwnedItem weapon)
	{
		return poweredMaxHit(weapon, 99) > 0 || canAutocast(weapon);
	}

	@Nullable
	static Result magic(Map<Integer, OwnedItem> worn, Fighter fighter, GearData.Profile target, String targetName)
	{
		final OwnedItem weapon = worn.get(WEAPON);
		if (weapon == null || !isMagicWeapon(weapon) || target.isVampyre() || flailOnly(targetName))
		{
			return null;
		}
		final boolean dartOnly = leafOnly(targetName);
		if (dartOnly && !canCastMagicDart(weapon))
		{
			// Kurask and turoth only take magic damage from Magic Dart
			return null;
		}
		int attack = 0;
		double damage = 0;
		for (Map.Entry<Integer, OwnedItem> e : worn.entrySet())
		{
			if (e.getKey() != AMMO)
			{
				attack += e.getValue().getAmagic();
				damage += e.getValue().getMdmg();
			}
		}
		final boolean shadow = lower(weapon).contains("tumeken's shadow");
		if (shadow)
		{
			attack *= 3;
			damage *= 3;
		}

		final boolean potions = fighter.getBoosts() != Boosts.NONE;
		final boolean prayers = fighter.getBoosts() == Boosts.POTIONS_AND_PRAYERS;
		final int level = fighter.getMagic() + (potions ? 4 : 0);
		double prayerAccuracy = 1;
		if (prayers && fighter.getPrayer() >= 77)
		{
			prayerAccuracy = 1.25;
			damage += 4;
		}
		else if (prayers && fighter.getPrayer() >= 45)
		{
			// Mystic Might
			prayerAccuracy = 1.15;
			damage += 2;
		}

		double gear = 1;
		final OwnedItem neck = worn.get(NECK);
		final OwnedItem head = worn.get(HEAD);
		if (target.isUndead() && neck != null && isSalveE(neck) && isImbued(neck))
		{
			gear = 1.2;
		}
		else if (target.isUndead() && neck != null && isSalve(neck) && isImbued(neck))
		{
			gear = 1.15;
		}
		else if (head != null && isSlayerHead(head) && isImbued(head))
		{
			gear = 1.15;
		}

		final String weaponName = lower(weapon);
		final boolean voidSet = isVoid(worn, "void mage helm");
		if (voidSet && isElite(worn))
		{
			damage += 5;
		}
		double baneAccuracy = 1;
		double baneDamage = 1;
		if (target.isDragon() && weaponName.contains("dragon hunter wand"))
		{
			baneAccuracy = 1.75;
			baneDamage = 1.4;
		}

		final long defenceRoll = (long) (9 + target.getMagicLevel()) * (target.getDefence().getOrDefault("magic", 0) + 64);
		final int powered = dartOnly ? -1 : poweredMaxHit(weapon, level);
		Result best = null;
		if (dartOnly)
		{
			final boolean slayerStaffE = lower(weapon).contains("slayer's staff (e)");
			final int base = slayerStaffE ? 13 + level / 6 : 10 + level / 10;
			final int effective = effectiveMagic(level, prayerAccuracy, voidSet) + 9;
			int maxHit = (int) Math.floor(base * (1 + damage / 100));
			maxHit = (int) Math.floor(maxHit * gear);
			final long attackRoll = (long) Math.floor((long) effective * (attack + 64) * gear);
			final double accuracy = hitChance(attackRoll, defenceRoll);
			best = new Result(CombatStyle.MAGIC, dps(accuracy, maxHit, 5), maxHit, accuracy, 5, "Magic Dart", new LinkedHashMap<>(worn));
		}
		else if (powered > 0)
		{
			final int effective = effectiveMagic(level, prayerAccuracy, voidSet) + 2 + 9;
			int maxHit = (int) Math.floor(powered * (1 + damage / 100));
			maxHit = (int) Math.floor(maxHit * gear);
			final long attackRoll = (long) Math.floor((long) effective * (attack + 64) * gear);
			final double accuracy = hitChance(attackRoll, defenceRoll);
			final int speed = shadow ? 5 : weaponName.contains("eye of ayak") ? 3 : 4;
			best = new Result(CombatStyle.MAGIC, dps(accuracy, maxHit, speed), maxHit, accuracy, speed, "Built-in spell (accurate)",
				new LinkedHashMap<>(worn));
		}
		else
		{
			final int speed = weaponName.contains("harmonised") ? 4 : 5;
			final boolean smoke = weaponName.contains("smoke battlestaff") || weaponName.contains("mystic smoke staff");
			final double spellDamage = damage + (smoke ? 10 : 0);
			for (Spell spell : SPELLS)
			{
				if (spell.getLevel() > level)
				{
					continue;
				}
				final boolean weak = spell.getElement().equals(target.getElement()) && target.getWeakness() > 0;
				final int effective = effectiveMagic(level, prayerAccuracy, voidSet) + 9;
				int maxHit = (int) Math.floor(spell.getMaxHit() * (1 + spellDamage / 100));
				maxHit = (int) Math.floor(maxHit * gear);
				maxHit = (int) Math.floor(maxHit * baneDamage);
				if (wears(worn, SHIELD, "tome of " + spell.getElement()))
				{
					maxHit = maxHit * 11 / 10;
				}
				long attackRoll = (long) Math.floor((long) effective * (attack + 64) * gear * baneAccuracy * (smoke ? 1.1 : 1));
				if (weak)
				{
					maxHit += spell.getMaxHit() * target.getWeakness() / 100;
					attackRoll = (long) Math.floor(attackRoll * (1 + target.getWeakness() / 100.0));
				}
				final double accuracy = hitChance(attackRoll, defenceRoll);
				final double dps = dps(accuracy, maxHit, speed);
				if (best == null || dps > best.getDps())
				{
					best = new Result(CombatStyle.MAGIC, dps, maxHit, accuracy, speed, spell.getName(), new LinkedHashMap<>(worn));
				}
			}
		}
		if (best != null)
		{
			best.getGear().remove(AMMO);
		}
		return best;
	}

	// ---------------------------------------------------------------- shared

	static double hitChance(long attackRoll, long defenceRoll)
	{
		return attackRoll > defenceRoll
			? 1 - (defenceRoll + 2) / (2.0 * (attackRoll + 1))
			: attackRoll / (2.0 * (defenceRoll + 1));
	}

	private static int effectiveMagic(int level, double prayer, boolean voidSet)
	{
		final int effective = (int) Math.floor(level * prayer);
		return voidSet ? effective * 145 / 100 : effective;
	}

	/**
	 * Osmumten's fang rolls its attack twice against one defence roll
	 */
	static double fangHitChance(long a, long d)
	{
		return a >= d
			? 1 - (d + 2.0) * (2.0 * d + 3) / (6.0 * (a + 1) * (a + 1))
			: a * (4.0 * a + 5) / (6.0 * (a + 1) * (d + 1));
	}

	/**
	 * A successful hit that rolls 0 deals 1, so the average of a hit is maxHit / 2 + 1 / (maxHit + 1)
	 */
	static double dps(double accuracy, int maxHit, int speed)
	{
		if (maxHit <= 0 || speed <= 0)
		{
			return 0;
		}
		return accuracy * (maxHit / 2.0 + 1.0 / (maxHit + 1)) / (speed * TICK);
	}

	/**
	 * Kurask and turoth: only leaf-bladed melee weapons, broad ammunition and Magic Dart hurt them
	 */
	static boolean leafOnly(String targetName)
	{
		final String name = targetName.toLowerCase(Locale.ENGLISH);
		return name.contains("kurask") || name.contains("turoth");
	}

	/**
	 * Venators: the task needs an Ivandis flail or better
	 */
	static boolean flailOnly(String targetName)
	{
		return targetName.toLowerCase(Locale.ENGLISH).contains("venator");
	}

	static boolean isVampyreWeapon(OwnedItem weapon)
	{
		final String name = lower(weapon);
		return name.contains("ivandis flail") || name.contains("blisterwood") || name.contains("hallowed flail");
	}

	static boolean canCastMagicDart(OwnedItem weapon)
	{
		final String name = lower(weapon);
		return name.contains("slayer's staff") || name.contains("staff of the dead") || name.contains("staff of light")
			|| name.contains("staff of balance");
	}

	private static List<OwnedItem> filterBroad(Collection<OwnedItem> owned)
	{
		final List<OwnedItem> broad = new java.util.ArrayList<>();
		for (OwnedItem item : owned)
		{
			if (lower(item).contains("broad"))
			{
				broad.add(item);
			}
		}
		return broad;
	}

	static boolean isSlayerHead(OwnedItem item)
	{
		final String name = lower(item);
		return name.contains("slayer helmet") || name.contains("black mask");
	}

	static boolean isImbued(OwnedItem item)
	{
		return lower(item).contains("(i)") || lower(item).contains("(ei)");
	}

	static boolean isSalve(OwnedItem item)
	{
		return lower(item).startsWith("salve amulet");
	}

	static boolean isSalveE(OwnedItem item)
	{
		final String name = lower(item).replace(" ", "");
		return name.startsWith("salveamulet(e)") || name.startsWith("salveamulet(ei)");
	}

	private static boolean isLeafTarget(String targetName)
	{
		final String name = targetName.toLowerCase(Locale.ENGLISH);
		return name.contains("kurask") || name.contains("turoth");
	}

	static String lower(OwnedItem item)
	{
		return item.getName().toLowerCase(Locale.ENGLISH);
	}

	private static String capital(String name)
	{
		return name.charAt(0) + name.substring(1).toLowerCase(Locale.ENGLISH);
	}
}
