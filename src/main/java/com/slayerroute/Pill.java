package com.slayerroute;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JLabel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.FontManager;

/**
 * A small label on a rounded coloured background.
 */
class Pill extends JLabel
{
	private final Color fill;

	Pill(String text, Color fill, Color textColor)
	{
		super(text);
		this.fill = fill;
		setFont(FontManager.getRunescapeSmallFont());
		setForeground(textColor);
		setBorder(new EmptyBorder(2, 6, 2, 6));
		setOpaque(false);
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		final Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setColor(fill);
		g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
		g2.dispose();
		super.paintComponent(g);
	}
}
