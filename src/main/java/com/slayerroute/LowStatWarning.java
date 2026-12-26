package com.slayerroute;

import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.client.Notifier;
import net.runelite.client.audio.AudioPlayer;
import net.runelite.client.eventbus.Subscribe;

/**
 * Plays a soft sound when health or prayer gets low or a superior appears, so someone who looked away has time to react. Registered on the
 * event bus by {@link SlayerRoutePlugin} while the plugin is on.
 */
@Slf4j
@Singleton
class LowStatWarning
{
	static final String HEALTH_SOUND = "low_health.wav";
	static final String PRAYER_SOUND = "low_prayer.wav";
	static final String SUPERIOR_SOUND = "superior.wav";

	@Inject
	private Client client;

	@Inject
	private SlayerRouteConfig config;

	@Inject
	private TaskReader taskReader;

	@Inject
	private AudioPlayer audioPlayer;

	@Inject
	private Notifier notifier;

	@Inject
	private ScheduledExecutorService executor;

	// Only touched on the client thread
	private final WarningAlarm health = new WarningAlarm();
	private final WarningAlarm prayer = new WarningAlarm();

	void reset()
	{
		health.reset();
		prayer.reset();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() != GameState.LOGGED_IN)
		{
			reset();
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		// Only messages from the game itself, so nobody can set it off by typing the text
		final boolean fromGame = event.getType() == ChatMessageType.GAMEMESSAGE || event.getType() == ChatMessageType.SPAM;
		if (fromGame && config.superiorSound() && WarningAlarm.isSuperiorMessage(event.getMessage()))
		{
			warn(SUPERIOR_SOUND, "A superior has appeared!");
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (config.warningOnlyOnTask() && taskReader.read() == null)
		{
			reset();
			return;
		}

		final long now = System.currentTimeMillis();
		final int repeat = config.warningRepeat();

		final int hp = client.getBoostedSkillLevel(Skill.HITPOINTS);
		final int maxHp = client.getRealSkillLevel(Skill.HITPOINTS);
		// At 0 the player is dying and the warning is too late to help
		final boolean lowHealth = config.lowHealthWarning() && hp > 0 && hp * 100 < maxHp * config.lowHealthPercent();
		final boolean playHealth = health.update(lowHealth, now, repeat);

		final int points = client.getBoostedSkillLevel(Skill.PRAYER);
		final boolean lowPrayer = config.lowPrayerWarning() && points < config.lowPrayerPoints() && isPraying();
		final boolean playPrayer = prayer.update(lowPrayer, now, repeat);

		// Health is the more urgent of the two, and one sound at a time is easier to tell apart
		if (playHealth)
		{
			warn(HEALTH_SOUND, "Your health is low: " + hp + " / " + maxHp);
		}
		else if (playPrayer)
		{
			warn(PRAYER_SOUND, "Your prayer is low: " + points + " points left");
		}
	}

	private boolean isPraying()
	{
		for (Prayer p : Prayer.values())
		{
			if (client.isPrayerActive(p))
			{
				return true;
			}
		}
		return false;
	}

	private void warn(String sound, String message)
	{
		final int volume = config.warningVolume();
		if (volume > 0)
		{
			// Decibels from a 0 to 100 slider
			final float gain = (float) (20 * Math.log10(volume / 100.0));
			executor.execute(() ->
			{
				try
				{
					audioPlayer.play(LowStatWarning.class, sound, gain);
				}
				catch (Exception e)
				{
					log.warn("Couldn't play the warning sound", e);
				}
			});
		}
		notifier.notify(config.warningNotification(), message);
	}
}
