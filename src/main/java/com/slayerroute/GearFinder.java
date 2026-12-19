package com.slayerroute;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/**
 * Finds the outfit with the most damage per second for each combat style from the items a player owns. It tries
 * every usable weapon and then improves one slot at a time until no single change helps.
 */
final class GearFinder
{
	/**
	 * Every worn slot except the weapon; the ammo slot is filled by the damage calculation for ranged weapons
	 */
	private static final int[] SLOTS = {0, 1, 2, 4, 5, 7, 9, 10, 12};
	private static final int MAX_WEAPONS = 25;
	private static final int PASSES = 3;

	private GearFinder()
	{
	}

	/**
	 * @param owned    every item the player has, once each
	 * @param levels   real skill levels by upper-case skill name, for wear requirements
	 * @param locked   for a slot, which items must be worn there (from the task's must-bring list), when owned
	 * @return the best outfit for each style that has a usable weapon
	 */
	static Map<CombatStyle, DpsCalc.Result> find(Collection<OwnedItem> owned, Map<String, Integer> levels, DpsCalc.Fighter fighter,
		GearData.Profile target, String targetName, Map<Integer, Predicate<OwnedItem>> locked)
	{
		final List<OwnedItem> usable = new ArrayList<>();
		for (OwnedItem item : owned)
		{
			if (canWear(item, levels) && !isUnusable(item))
			{
				usable.add(item);
			}
		}

		// Arrows, bolts and darts, so the ranged calculation doesn't look through every item each time
		final List<OwnedItem> ammo = new ArrayList<>();
		for (OwnedItem item : usable)
		{
			if (item.getSlot() == DpsCalc.AMMO || DpsCalc.lower(item).contains("dart"))
			{
				ammo.add(item);
			}
		}

		final Map<CombatStyle, DpsCalc.Result> results = new EnumMap<>(CombatStyle.class);
		for (CombatStyle style : CombatStyle.values())
		{
			final DpsCalc.Result best = best(style, usable, ammo, fighter, target, targetName, locked);
			if (best != null && best.getDps() > 0)
			{
				results.put(style, best);
			}
		}
		return results;
	}

	@Nullable
	private static DpsCalc.Result best(CombatStyle style, List<OwnedItem> usable, List<OwnedItem> ammo, DpsCalc.Fighter fighter, GearData.Profile target,
		String targetName, Map<Integer, Predicate<OwnedItem>> locked)
	{
		final Map<Integer, List<OwnedItem>> bySlot = new HashMap<>();
		for (OwnedItem item : usable)
		{
			if (item.getSlot() != DpsCalc.WEAPON && item.getSlot() != DpsCalc.AMMO)
			{
				bySlot.computeIfAbsent(item.getSlot(), s -> new ArrayList<>()).add(item);
			}
		}
		boolean shieldLocked = false;
		for (Map.Entry<Integer, Predicate<OwnedItem>> lock : locked.entrySet())
		{
			final List<OwnedItem> candidates = bySlot.getOrDefault(lock.getKey(), List.of());
			final List<OwnedItem> allowed = new ArrayList<>();
			candidates.stream().filter(lock.getValue()).forEach(allowed::add);
			if (!allowed.isEmpty())
			{
				bySlot.put(lock.getKey(), allowed);
				shieldLocked |= lock.getKey() == DpsCalc.SHIELD;
			}
		}

		// Weapons for this style, the most promising first, so the limit drops only weak ones
		final List<OwnedItem> weapons = new ArrayList<>();
		for (OwnedItem item : usable)
		{
			// A must-wear shield, such as an anti-dragon shield, rules out two-handed weapons
			if (item.getSlot() == DpsCalc.WEAPON && fits(style, item) && !(shieldLocked && item.isTwoHanded()))
			{
				weapons.add(item);
			}
		}
		weapons.sort(Comparator.comparingDouble((OwnedItem w) -> -alone(style, w, ammo, fighter, target, targetName)));

		DpsCalc.Result best = null;
		for (OwnedItem weapon : weapons.subList(0, Math.min(MAX_WEAPONS, weapons.size())))
		{
			final Map<Integer, OwnedItem> worn = new LinkedHashMap<>();
			worn.put(DpsCalc.WEAPON, weapon);
			// Start each slot from the item with the most of this style's stats, so few passes are needed
			for (int slot : SLOTS)
			{
				if (slot == DpsCalc.SHIELD && weapon.isTwoHanded())
				{
					continue;
				}
				bySlot.getOrDefault(slot, List.of()).stream()
					.max(Comparator.comparingDouble(i -> simple(style, i)))
					.ifPresent(i -> worn.put(slot, i));
			}
			DpsCalc.Result current = calc(style, worn, ammo, fighter, target, targetName);
			if (current == null)
			{
				continue;
			}
			for (int pass = 0; pass < PASSES; pass++)
			{
				boolean improved = false;
				for (int slot : SLOTS)
				{
					if (slot == DpsCalc.SHIELD && weapon.isTwoHanded())
					{
						continue;
					}
					final OwnedItem before = worn.get(slot);
					OwnedItem chosen = before;
					DpsCalc.Result chosenResult = current;
					for (OwnedItem candidate : bySlot.getOrDefault(slot, List.of()))
					{
						if (candidate == before)
						{
							continue;
						}
						worn.put(slot, candidate);
						final DpsCalc.Result r = calc(style, worn, ammo, fighter, target, targetName);
						if (r != null && better(r, chosenResult, candidate, chosen))
						{
							chosen = candidate;
							chosenResult = r;
						}
					}
					if (chosen == null)
					{
						worn.remove(slot);
					}
					else
					{
						worn.put(slot, chosen);
					}
					if (chosen != before)
					{
						improved = true;
						current = chosenResult;
					}
				}
				if (!improved)
				{
					break;
				}
			}
			if (best == null || current.getDps() > best.getDps() + 1e-9)
			{
				best = current;
			}
		}
		return best;
	}

	/**
	 * More damage wins; with the same damage, more defence, then more prayer bonus
	 */
	private static boolean better(DpsCalc.Result r, DpsCalc.Result than, OwnedItem item, @Nullable OwnedItem thanItem)
	{
		if (r.getDps() > than.getDps() + 1e-9)
		{
			return true;
		}
		if (r.getDps() < than.getDps() - 1e-9)
		{
			return false;
		}
		final int defence = thanItem == null ? 0 : thanItem.getDefence();
		if (item.getDefence() != defence)
		{
			return item.getDefence() > defence;
		}
		return item.getPrayer() > (thanItem == null ? 0 : thanItem.getPrayer());
	}

	@Nullable
	private static DpsCalc.Result calc(CombatStyle style, Map<Integer, OwnedItem> worn, List<OwnedItem> usable, DpsCalc.Fighter fighter,
		GearData.Profile target, String targetName)
	{
		switch (style)
		{
			case MELEE:
				return DpsCalc.melee(worn, fighter, target, targetName);
			case RANGED:
				return DpsCalc.ranged(worn, usable, null, fighter, target, targetName);
			default:
				return DpsCalc.magic(worn, fighter, target, targetName);
		}
	}

	private static double alone(CombatStyle style, OwnedItem weapon, List<OwnedItem> usable, DpsCalc.Fighter fighter,
		GearData.Profile target, String targetName)
	{
		final DpsCalc.Result r = calc(style, Map.of(DpsCalc.WEAPON, weapon), usable, fighter, target, targetName);
		return r == null ? -1 : r.getDps();
	}

	private static boolean fits(CombatStyle style, OwnedItem weapon)
	{
		switch (style)
		{
			case MELEE:
				return DpsCalc.isMeleeWeapon(weapon);
			case RANGED:
				return DpsCalc.isRangedWeapon(weapon);
			default:
				return DpsCalc.isMagicWeapon(weapon);
		}
	}

	private static double simple(CombatStyle style, OwnedItem item)
	{
		switch (style)
		{
			case MELEE:
				return item.getStr() * 2 + Math.max(item.getAstab(), Math.max(item.getAslash(), item.getAcrush())) + item.getDefence() / 100.0;
			case RANGED:
				return item.getRstr() * 2 + item.getArange() + item.getDefence() / 100.0;
			default:
				return item.getMdmg() * 3 + item.getAmagic() + item.getDefence() / 100.0;
		}
	}

	static boolean canWear(OwnedItem item, Map<String, Integer> levels)
	{
		for (Map.Entry<String, Integer> need : item.getRequirements().entrySet())
		{
			if (levels.getOrDefault(need.getKey().toUpperCase(Locale.ENGLISH), 1) < need.getValue())
			{
				return false;
			}
		}
		return true;
	}

	/**
	 * Items that can't fight as they are: uncharged, broken or empty
	 */
	static boolean isUnusable(OwnedItem item)
	{
		final String name = DpsCalc.lower(item);
		return name.contains("uncharged") || name.contains("(empty)") || name.contains("(inactive)") || name.contains("broken")
			|| name.endsWith(" 0") || name.contains("(deadman") || name.contains("(beta)");
	}
}
