package com.slayerroute;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;

/**
 * An outfit laid out like the game's worn equipment tab, so all of it fits on screen at once. Items you already wear
 * have a green frame.
 */
class EquipmentView extends JPanel
{
	private static final int SLOT_WIDTH = 38;
	private static final int SLOT_HEIGHT = 34;
	private static final int GAP = 3;
	private static final int PADDING = 4;
	static final int WIDTH = SLOT_WIDTH * 3 + GAP * 2 + PADDING * 2;
	static final int HEIGHT = SLOT_HEIGHT * 5 + GAP * 4 + PADDING * 2;
	/**
	 * Slot, column, row
	 */
	private static final int[][] PLACES = {
		{0, 1, 0},
		{1, 0, 1}, {2, 1, 1}, {13, 2, 1},
		{3, 0, 2}, {4, 1, 2}, {5, 2, 2},
		{7, 1, 3},
		{9, 0, 4}, {10, 1, 4}, {12, 2, 4},
	};

	private final Color accent;

	/**
	 * @param worn    ids of the items the player wears now
	 * @param hovered told the item under the mouse, or null when the mouse leaves it
	 * @param clicked told the item that was clicked
	 */
	EquipmentView(Map<Integer, OwnedItem> gear, Set<Integer> worn, Color accent, ItemManager itemManager,
		Consumer<OwnedItem> hovered, Consumer<OwnedItem> clicked)
	{
		this.accent = accent;
		setLayout(null);
		setOpaque(false);
		final Dimension size = new Dimension(WIDTH, HEIGHT);
		setPreferredSize(size);
		setMinimumSize(size);
		setMaximumSize(size);

		final OwnedItem weapon = gear.get(DpsCalc.WEAPON);
		for (int[] place : PLACES)
		{
			final OwnedItem item = gear.get(place[0]);
			final boolean blocked = place[0] == DpsCalc.SHIELD && item == null && weapon != null && weapon.isTwoHanded();
			final Slot slot = new Slot(item, item != null && worn.contains(item.getId()));
			slot.setBounds(x(place[1]), y(place[2]), SLOT_WIDTH, SLOT_HEIGHT);
			if (item == null)
			{
				slot.setText(blocked ? "2h" : GearPanel.slotName(place[0]));
				slot.setToolTipText(blocked ? "Two-handed weapon" : GearPanel.slotName(place[0]) + ": nothing you own helps here");
			}
			else
			{
				itemManager.getImage(item.getId()).addTo(slot);
				slot.setToolTipText(GearPanel.slotName(place[0]) + ": " + item.getName()
					+ (worn.contains(item.getId()) ? " (wearing it)" : "") + ". Click for the wiki.");
				slot.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
				slot.addMouseListener(new MouseAdapter()
				{
					@Override
					public void mouseClicked(MouseEvent e)
					{
						clicked.accept(item);
					}

					@Override
					public void mouseEntered(MouseEvent e)
					{
						slot.setHover(true);
						hovered.accept(item);
					}

					@Override
					public void mouseExited(MouseEvent e)
					{
						slot.setHover(false);
						hovered.accept(null);
					}
				});
			}
			add(slot);
		}
	}

	private static int x(int column)
	{
		return PADDING + column * (SLOT_WIDTH + GAP);
	}

	private static int y(int row)
	{
		return PADDING + row * (SLOT_HEIGHT + GAP);
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		final Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setPaint(new GradientPaint(0, 0, GearPanel.blend(accent, GearPanel.CARD, 0.45), 0, getHeight(), GearPanel.CARD));
		g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);

		// Lines between the slots, like the ones in the game
		g2.setColor(GearPanel.blend(accent, GearPanel.CARD, 0.6));
		g2.setStroke(new BasicStroke(2));
		final int left = x(0) + SLOT_WIDTH / 2;
		final int middle = x(1) + SLOT_WIDTH / 2;
		final int right = x(2) + SLOT_WIDTH / 2;
		final int half = SLOT_HEIGHT / 2;
		g2.drawLine(middle, y(0) + half, middle, y(4) + half);
		g2.drawLine(left, y(1) + half, right, y(1) + half);
		g2.drawLine(left, y(2) + half, right, y(2) + half);
		g2.drawLine(left, y(2) + half, left, y(4) + half);
		g2.drawLine(right, y(2) + half, right, y(4) + half);
		g2.dispose();
	}

	private static class Slot extends JLabel
	{
		private static final Color FILLED = new Color(58, 54, 50);
		private static final Color EMPTY = new Color(30, 30, 33);

		@Nullable
		private final OwnedItem item;
		private final boolean wearing;
		private boolean hover;

		Slot(@Nullable OwnedItem item, boolean wearing)
		{
			this.item = item;
			this.wearing = wearing;
			setHorizontalAlignment(SwingConstants.CENTER);
			setVerticalAlignment(SwingConstants.CENTER);
			setFont(FontManager.getRunescapeSmallFont());
			setForeground(new Color(95, 95, 100));
		}

		private void setHover(boolean hover)
		{
			this.hover = hover;
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			final Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(item == null ? EMPTY : hover ? GearPanel.HOVER.brighter() : FILLED);
			g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
			g2.setColor(wearing ? GearPanel.GOOD : new Color(85, 80, 74));
			g2.setStroke(new BasicStroke(wearing ? 2 : 1));
			g2.drawRoundRect(wearing ? 1 : 0, wearing ? 1 : 0, getWidth() - (wearing ? 2 : 1), getHeight() - (wearing ? 2 : 1), 8, 8);
			g2.dispose();
			super.paintComponent(g);
		}
	}
}
