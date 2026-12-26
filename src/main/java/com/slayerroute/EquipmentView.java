package com.slayerroute;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.swing.JPanel;
import net.runelite.client.game.ItemManager;

/**
 * An outfit in two rows of round slots, so all of it fits on screen at once. Items you already wear have a green ring.
 */
class EquipmentView extends JPanel
{
	private static final int LARGEST_SLOT = 36;
	private static final int SMALLEST_GAP = 2;
	private static final int ROW_GAP = 5;
	static final int HEIGHT = LARGEST_SLOT * 2 + ROW_GAP;
	private static final int[] BOTTOM = {2, 1, 9, 10, 12};

	private final List<Look.Round> top = new ArrayList<>();
	private final List<Look.Round> bottom = new ArrayList<>();

	/**
	 * @param worn    ids of the items the player wears now
	 * @param hovered told the item under the mouse, or null when the mouse leaves it
	 * @param clicked told the item that was clicked
	 */
	EquipmentView(Map<Integer, OwnedItem> gear, Set<Integer> worn, ItemManager itemManager, Consumer<OwnedItem> hovered,
		Consumer<OwnedItem> clicked)
	{
		setLayout(null);
		setOpaque(false);
		setPreferredSize(new Dimension(0, HEIGHT));

		final OwnedItem weapon = gear.get(DpsCalc.WEAPON);
		final boolean noShield = gear.get(DpsCalc.SHIELD) == null && weapon != null && weapon.isTwoHanded();
		final boolean ammo = gear.get(DpsCalc.AMMO) != null;
		addSlot(top, DpsCalc.WEAPON, gear, worn, itemManager, hovered, clicked, null);
		if (ammo)
		{
			addSlot(top, DpsCalc.AMMO, gear, worn, itemManager, hovered, clicked, null);
		}
		// Ammunition takes the shield's spot with a two-handed weapon, so there are five in a row
		if (!ammo || !noShield)
		{
			addSlot(top, DpsCalc.SHIELD, gear, worn, itemManager, hovered, clicked, noShield ? "2h" : null);
		}
		addSlot(top, 0, gear, worn, itemManager, hovered, clicked, null);
		addSlot(top, 4, gear, worn, itemManager, hovered, clicked, null);
		addSlot(top, 7, gear, worn, itemManager, hovered, clicked, null);
		for (int slot : BOTTOM)
		{
			addSlot(bottom, slot, gear, worn, itemManager, hovered, clicked, null);
		}
	}

	private void addSlot(List<Look.Round> row, int place, Map<Integer, OwnedItem> gear, Set<Integer> worn, ItemManager itemManager,
		Consumer<OwnedItem> hovered, Consumer<OwnedItem> clicked, @Nullable String blocked)
	{
		final OwnedItem item = gear.get(place);
		final boolean wearing = item != null && worn.contains(item.getId());
		final Look.Round slot = new Look.Round(LARGEST_SLOT, wearing, false);
		if (item == null)
		{
			slot.setText(blocked != null ? blocked : GearPanel.slotName(place));
			slot.setToolTipText(blocked != null ? "Two-handed weapon" : GearPanel.slotName(place) + ": nothing you own helps here");
		}
		else
		{
			itemManager.getImage(item.getId()).addTo(slot);
			slot.setToolTipText(GearPanel.slotName(place) + ": " + item.getName() + (wearing ? " (wearing it)" : "") + ". Click for the wiki.");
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
		row.add(slot);
		add(slot);
	}

	@Override
	public void doLayout()
	{
		layOut(top, 0);
		layOut(bottom, LARGEST_SLOT + ROW_GAP);
	}

	private void layOut(List<Look.Round> row, int y)
	{
		final int count = row.size();
		final int size = Math.min(LARGEST_SLOT, (getWidth() - SMALLEST_GAP * (count - 1)) / count);
		for (int i = 0; i < count; i++)
		{
			final int x = (getWidth() - size) * i / (count - 1);
			row.get(i).setBounds(x, y + (LARGEST_SLOT - size) / 2, size, size);
		}
	}
}
