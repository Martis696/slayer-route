package com.slayerroute;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;
import javax.inject.Inject;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/**
 * Outlines the best gear for the task, and its must-bring items, in the open bank.
 */
class BankOverlay extends WidgetItemOverlay
{
	private final GearAdvisor advisor;
	private final ItemManager itemManager;

	@Inject
	private BankOverlay(GearAdvisor advisor, ItemManager itemManager)
	{
		this.advisor = advisor;
		this.itemManager = itemManager;
		showOnBank();
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem widgetItem)
	{
		if (advisor.getBankMarks().isEmpty() || widgetItem.getQuantity() <= 0)
		{
			return;
		}
		final Color color = advisor.getBankMarks().get(itemManager.canonicalize(itemId));
		if (color == null)
		{
			return;
		}
		final Rectangle box = widgetItem.getCanvasBounds();
		final Composite composite = graphics.getComposite();
		final Stroke stroke = graphics.getStroke();
		graphics.setColor(color.brighter());
		graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.22f));
		graphics.fillRoundRect(box.x - 1, box.y - 1, box.width + 1, box.height + 1, 6, 6);
		graphics.setComposite(composite);
		graphics.setStroke(new BasicStroke(2));
		graphics.drawRoundRect(box.x - 1, box.y - 1, box.width + 1, box.height + 1, 6, 6);
		graphics.setStroke(stroke);
	}
}
