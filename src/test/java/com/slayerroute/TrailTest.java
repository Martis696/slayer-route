package com.slayerroute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.Test;

public class TrailTest
{
	@Test
	public void splitsTheUsualWayIntoStops()
	{
		assertEquals(List.of("Falador Teleport", "Walk west"), Trail.steps("Falador Teleport, then walk west"));
		assertEquals(List.of("Fairy ring AIQ"), Trail.steps("Fairy ring AIQ"));
		assertTrue(Trail.steps(null).isEmpty());
	}

	@Test
	public void showsTheFirstWayThatIsNamed()
	{
		assertEquals(8009, Trail.icon("Falador Teleport"));
		assertEquals(Trail.WALK, Trail.icon("Walk west"));
		assertEquals(11866, Trail.icon("Slayer ring to the Slayer Tower, or fairy ring CKS"));
		assertEquals(9813, Trail.icon("Quest point cape, or fairy ring BLR"));
		assertEquals(13136, Trail.icon("Desert amulet 4, or glory to Al Kharid and walk south"));
	}

	/**
	 * A first stop that shows boots although it is a teleport would be a missing icon
	 */
	@Test
	public void everyTripStartsWithAnIconOfItsOwn()
	{
		final JsonObject data = new Gson().fromJson(new InputStreamReader(TrailTest.class.getResourceAsStream("places.json"), StandardCharsets.UTF_8),
			JsonObject.class);
		for (JsonElement task : data.getAsJsonArray("tasks"))
		{
			for (JsonElement place : task.getAsJsonObject().getAsJsonArray("places"))
			{
				final JsonElement usual = place.getAsJsonObject().get("usual");
				if (usual != null)
				{
					assertTrue(usual.getAsString(), Trail.icon(Trail.steps(usual.getAsString()).get(0)) != Trail.WALK);
				}
			}
		}
	}
}
