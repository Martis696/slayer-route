package com.slayerroute;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import lombok.Value;

/**
 * Finds the items to buy that add the most damage per second to the player's best outfit.
 */
final class UpgradeFinder
{
	/**
	 * How many of the promising items get a full search for the outfit around them
	 */
	private static final int FULL_CHECKS = 45;
	/**
	 * Smaller gains than this share are not worth showing
	 */
	private static final double SMALLEST = 0.002;

	/**
	 * An item on the Grand Exchange
	 */
	@Value
	static class Offer
	{
		OwnedItem item;
		long price;
	}

	/**
	 * A monster to compare against
	 */
	@Value
	static class Target
	{
		GearData.Profile profile;
		String name;
		Map<Integer, Predicate<OwnedItem>> locked;
	}

	@Value
	static class Upgrade
	{
		OwnedItem item;
		long price;
		/**
		 * Extra damage per second as a share, 0.05 for 5%. The average when there are several monsters.
		 */
		double gain;

		/**
		 * Percent of damage for each million
		 */
		double value()
		{
			return gain * 100 / Math.max(price / 1_000_000.0, 0.01);
		}
	}

	private UpgradeFinder()
	{
	}

	/**
	 * @return upgrades that help, the biggest first
	 */
	static List<Upgrade> find(Collection<OwnedItem> owned, Collection<Offer> offers, Map<String, Integer> levels, DpsCalc.Fighter fighter,
		List<Target> targets)
	{
		final Set<Integer> have = new HashSet<>();
		final Set<String> haveNames = new HashSet<>();
		for (OwnedItem item : owned)
		{
			have.add(item.getId());
			haveNames.add(DpsCalc.lower(item));
		}

		final List<Map<CombatStyle, DpsCalc.Result>> before = new ArrayList<>();
		for (Target target : targets)
		{
			before.add(GearFinder.find(owned, levels, fighter, target.getProfile(), target.getName(), target.getLocked()));
		}

		// First a rough look: each item in place of the one worn in its slot
		final Map<Offer, Double> rough = new HashMap<>();
		final Set<String> seen = new HashSet<>();
		final List<Offer> sorted = new ArrayList<>(offers);
		sorted.sort(Comparator.comparingLong(Offer::getPrice));
		for (Offer offer : sorted)
		{
			final OwnedItem item = offer.getItem();
			if (offer.getPrice() <= 0 || have.contains(item.getId()) || haveNames.contains(DpsCalc.lower(item)) || item.getSlot() == DpsCalc.AMMO
				|| !GearFinder.canWear(item, levels) || GearFinder.isUnusable(item) || !seen.add(DpsCalc.lower(item)))
			{
				continue;
			}
			double sum = 0;
			for (int i = 0; i < targets.size(); i++)
			{
				sum += roughGain(item, owned, before.get(i), fighter, targets.get(i));
			}
			if (sum > 0)
			{
				rough.put(offer, sum);
			}
		}

		// The biggest gains and the best value both deserve the full check
		final Set<Offer> chosen = new HashSet<>();
		rough.entrySet().stream()
			.sorted(Map.Entry.<Offer, Double>comparingByValue().reversed())
			.limit(FULL_CHECKS / 2).forEach(e -> chosen.add(e.getKey()));
		rough.entrySet().stream()
			.sorted(Comparator.comparingDouble((Map.Entry<Offer, Double> e) -> -e.getValue() / Math.max(e.getKey().getPrice(), 10_000)))
			.limit(FULL_CHECKS / 2).forEach(e -> chosen.add(e.getKey()));

		final List<Upgrade> upgrades = new ArrayList<>();
		for (Offer offer : chosen)
		{
			final List<OwnedItem> with = new ArrayList<>(owned);
			with.add(offer.getItem());
			double sum = 0;
			int counted = 0;
			for (int i = 0; i < targets.size(); i++)
			{
				final double old = top(before.get(i));
				if (old <= 0)
				{
					continue;
				}
				final Target target = targets.get(i);
				sum += top(GearFinder.find(with, levels, fighter, target.getProfile(), target.getName(), target.getLocked())) / old - 1;
				counted++;
			}
			final double gain = counted == 0 ? 0 : sum / counted;
			if (gain >= SMALLEST)
			{
				upgrades.add(new Upgrade(offer.getItem(), offer.getPrice(), gain));
			}
		}
		upgrades.sort(Comparator.comparingDouble(Upgrade::getGain).reversed().thenComparingLong(Upgrade::getPrice));
		return upgrades;
	}

	private static double top(Map<CombatStyle, DpsCalc.Result> results)
	{
		return results.values().stream().mapToDouble(DpsCalc.Result::getDps).max().orElse(0);
	}

	private static double roughGain(OwnedItem item, Collection<OwnedItem> owned, Map<CombatStyle, DpsCalc.Result> before, DpsCalc.Fighter fighter,
		Target target)
	{
		final Predicate<OwnedItem> lock = target.getLocked().get(item.getSlot());
		if (lock != null && !lock.test(item))
		{
			return 0;
		}
		final double old = top(before);
		double best = 0;
		for (DpsCalc.Result result : before.values())
		{
			final OwnedItem weapon = result.getGear().get(DpsCalc.WEAPON);
			if (item.getSlot() == DpsCalc.SHIELD && weapon != null && weapon.isTwoHanded())
			{
				continue;
			}
			final Map<Integer, OwnedItem> worn = new HashMap<>(result.getGear());
			worn.put(item.getSlot(), item);
			if (item.getSlot() == DpsCalc.WEAPON && item.isTwoHanded())
			{
				worn.remove(DpsCalc.SHIELD);
			}
			for (CombatStyle style : CombatStyle.values())
			{
				if (!target.getProfile().getImmune().contains(style.name().toLowerCase(Locale.ENGLISH)))
				{
					best = Math.max(best, dps(style, worn, owned, fighter, target));
				}
			}
		}
		return old <= 0 ? 0 : Math.max(0, best / old - 1);
	}

	private static double dps(CombatStyle style, Map<Integer, OwnedItem> worn, Collection<OwnedItem> owned, DpsCalc.Fighter fighter, Target target)
	{
		final DpsCalc.Result r;
		switch (style)
		{
			case MELEE:
				r = DpsCalc.melee(worn, fighter, target.getProfile(), target.getName());
				break;
			case RANGED:
				r = DpsCalc.ranged(worn, owned, null, fighter, target.getProfile(), target.getName());
				break;
			default:
				r = DpsCalc.magic(worn, fighter, target.getProfile(), target.getName());
				break;
		}
		return r == null ? 0 : r.getDps();
	}
}
