package com.slayerroute;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JLabel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.FontManager;

/**
 * A small speaker button that turns one warning sound on or off.
 */
class SoundToggle extends JLabel
{
	private static final Color OFF = new Color(55, 50, 54);
	private static final int SPEAKER = 14;

	private final String name;
	private final Color fill;
	private boolean on = true;

	SoundToggle(String label, String name, Color fill, Runnable toggle)
	{
		super(label);
		this.name = name;
		this.fill = fill;
		setFont(FontManager.getRunescapeSmallFont());
		setBorder(new EmptyBorder(2, 3 + SPEAKER, 2, 4));
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				toggle.run();
			}
		});
		setOn(true);
	}

	void setOn(boolean on)
	{
		this.on = on;
		setForeground(on ? Color.WHITE : new Color(160, 155, 160));
		setToolTipText((name.equals("superior") ? "Superior alarm" : "Low " + name + " sound") + " is " + (on ? "on. Click to turn it off." : "off. Click to turn it on."));
		repaint();
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		final Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setColor(on ? GearPanel.blend(fill, Color.BLACK, 0.75) : OFF);
		g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);

		final int middle = getHeight() / 2;
		g2.setColor(getForeground());
		g2.fillPolygon(new int[]{3, 6, 10, 10, 6, 3}, new int[]{middle - 2, middle - 2, middle - 5, middle + 5, middle + 2, middle + 2}, 6);
		g2.setStroke(new BasicStroke(1.4f));
		if (on)
		{
			g2.drawArc(7, middle - 4, 8, 8, -50, 100);
		}
		else
		{
			g2.setColor(new Color(235, 90, 80));
			g2.drawLine(2, middle + 5, 14, middle - 5);
		}
		g2.dispose();
		super.paintComponent(g);
	}
}
