package com.slayerroute;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class LowStatWarningTest
{
	@Test
	public void warnsOnceWhenDroppingLowThenRepeats()
	{
		final WarningAlarm alarm = new WarningAlarm();
		assertFalse(alarm.update(false, 0, 10));
		assertTrue(alarm.update(true, 1_000, 10));
		assertFalse(alarm.update(true, 5_000, 10));
		assertTrue(alarm.update(true, 11_000, 10));
		assertFalse(alarm.update(true, 12_000, 10));
	}

	@Test
	public void noRepeatWhenSetToZero()
	{
		final WarningAlarm alarm = new WarningAlarm();
		assertTrue(alarm.update(true, 0, 0));
		assertFalse(alarm.update(true, 600_000, 0));
	}

	@Test
	public void warnsAgainAfterRecovering()
	{
		final WarningAlarm alarm = new WarningAlarm();
		assertTrue(alarm.update(true, 0, 0));
		assertFalse(alarm.update(false, 600, 0));
		assertTrue(alarm.update(true, 1_200, 0));
	}

	@Test
	public void soundsAreBundled()
	{
		assertTrue(WarningAlarm.class.getResource("low_health.wav") != null);
		assertTrue(WarningAlarm.class.getResource("low_prayer.wav") != null);
		assertTrue(WarningAlarm.class.getResource("superior.wav") != null);
	}

	@Test
	public void hearsTheSuperiorMessage()
	{
		// As the game sends it, colour code included
		assertTrue(WarningAlarm.isSuperiorMessage("@mes_hl_red@A superior foe has appeared...</col>"));
		assertTrue(WarningAlarm.isSuperiorMessage("A superior foe has appeared..."));
		assertFalse(WarningAlarm.isSuperiorMessage("That is not your superior creature."));
	}
}
