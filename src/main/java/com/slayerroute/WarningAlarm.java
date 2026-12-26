package com.slayerroute;

/**
 * Whether one stat is low and when its warning last played
 */
class WarningAlarm
{
	private static final String SUPERIOR_MESSAGE = "A superior foe has appeared";

	private boolean low;
	private long lastPlayed;

	/**
	 * @param now           current time in milliseconds
	 * @param repeatSeconds how often to warn again while it stays low, 0 for once
	 * @return whether to play the warning now
	 */
	boolean update(boolean isLow, long now, int repeatSeconds)
	{
		final boolean wasLow = low;
		low = isLow;
		if (!isLow)
		{
			return false;
		}
		if (!wasLow || repeatSeconds > 0 && now - lastPlayed >= repeatSeconds * 1000L)
		{
			lastPlayed = now;
			return true;
		}
		return false;
	}

	/**
	 * Whether a game message says that a superior appeared. The game puts a colour code in front of the text, such as
	 * "@mes_hl_red@".
	 */
	static boolean isSuperiorMessage(String message)
	{
		return message.contains(SUPERIOR_MESSAGE);
	}

	void reset()
	{
		low = false;
		lastPlayed = 0;
	}
}
