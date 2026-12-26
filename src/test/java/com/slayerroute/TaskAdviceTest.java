package com.slayerroute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public class TaskAdviceTest
{
	private final TaskAdvice advice = TaskAdvice.load(new Gson());

	@Test
	public void coversEveryMortimerTaskOnce()
	{
		final Set<String> all = new HashSet<>();
		int count = 0;
		for (TaskAdvice.MortimerPick pick : TaskAdvice.MortimerPick.values())
		{
			count += advice.mortimer(pick).size();
			all.addAll(advice.mortimer(pick));
		}
		assertEquals(29, count);
		assertEquals(29, all.size());
		assertTrue(advice.mortimer(TaskAdvice.MortimerPick.BEST).contains("Smoke devils"));
		assertTrue(advice.mortimer(TaskAdvice.MortimerPick.BLOCK).contains("Hydras"));
	}

	@Test
	public void knowsTheWikisAdvice()
	{
		assertEquals(TaskAdvice.Verdict.BLOCK, advice.find("Abyssal demons").getXp());
		assertEquals(TaskAdvice.Verdict.DO, advice.find("Abyssal demons").getMoney());
		assertEquals(TaskAdvice.Verdict.DO, advice.find("Smoke Devils").getXp());
		assertNotNull(advice.find("Kalphites"));
	}
}
