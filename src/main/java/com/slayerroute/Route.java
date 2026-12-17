package com.slayerroute;

import java.util.List;
import javax.annotation.Nullable;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;

/**
 * What is being routed to right now.
 */
@Value
class Route
{
	private static final int ARRIVED_DISTANCE = 8;

	String title;
	String destination;
	List<WorldPoint> points;
	@Nullable
	String usual;
	/**
	 * Requirements or a reason there is no path
	 */
	@Nullable
	String warning;

	boolean hasArrived(WorldPoint player)
	{
		// distanceTo is at its maximum when the planes differ
		return points.stream().anyMatch(point -> point.distanceTo(player) <= ARRIVED_DISTANCE);
	}
}
