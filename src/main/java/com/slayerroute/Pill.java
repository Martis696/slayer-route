package com.slayerroute;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JLabel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.FontManager;

/**
 * A small framed label in one colour.
 */
class Pill extends JLabel
{
	private final Color color;

	Pill(String text, Color color)
	{
		super(text);
		this.color = color;
		setFont(FontManager.getRunescapeSmallFont());
		setForeground(color);
		setBorder(new EmptyBorder(2, 5, 2, 5));
		setOpaque(false);
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		final Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setColor(GearPanel.blend(color, Look.BOX, 0.13));
		g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 4, 4);
		g2.setColor(GearPanel.blend(color, Look.BOX, 0.55));
		g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 4, 4);
		g2.dispose();
		super.paintComponent(g);
	}
}
