package com.slayerroute;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.api.MenuAction;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

class SlayerRouteOverlay extends OverlayPanel
{
	private final SlayerRoutePlugin plugin;
	private final SlayerRouteConfig config;

	@Inject
	private SlayerRouteOverlay(SlayerRoutePlugin plugin, SlayerRouteConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY, "Stop", "Slayer route", e -> plugin.stop());
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		final Route route = plugin.getRoute();
		if (route == null || !config.showOverlay())
		{
			return null;
		}

		panelComponent.setPreferredSize(new Dimension(180, 0));
		panelComponent.getChildren().add(TitleComponent.builder().text(route.getTitle()).build());
		line("Go to: " + route.getDestination(), Color.WHITE);
		if (route.getUsual() != null)
		{
			line("Usual way: " + route.getUsual(), Color.LIGHT_GRAY);
		}
		if (route.getWarning() != null)
		{
			line(route.getWarning(), Color.ORANGE);
		}
		return super.render(graphics);
	}

	private void line(String text, Color color)
	{
		panelComponent.getChildren().add(LineComponent.builder().left(text).leftColor(color).build());
	}
}
