package com.slayerroute;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.util.List;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/**
 * Side panel with the places for the current task. Must only be used on the Swing thread.
 */
class SlayerRoutePanel extends PluginPanel
{
	private static final int TEXT_WIDTH = 150;

	private final SlayerRoutePlugin plugin;
	private final JLabel title = new JLabel("No Slayer task");
	private final JPanel places = new JPanel();
	private final JComponent shortestPathNotice;

	@Inject
	private SlayerRoutePanel(SlayerRoutePlugin plugin)
	{
		this.plugin = plugin;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		final JPanel notice = new JPanel();
		notice.setLayout(new BoxLayout(notice, BoxLayout.Y_AXIS));
		notice.setBackground(new Color(90, 25, 25));
		notice.setBorder(new EmptyBorder(6, 8, 6, 8));
		notice.add(text("Shortest Path is not turned on", Color.WHITE));
		notice.add(text("Slayer Route needs it to draw the route. Install Shortest Path from the Plugin Hub and turn it on.", ColorScheme.LIGHT_GRAY_COLOR));
		shortestPathNotice = fullWidth(notice);
		shortestPathNotice.setVisible(false);
		add(shortestPathNotice);
		add(Box.createVerticalStrut(8));

		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		title.setAlignmentX(Component.LEFT_ALIGNMENT);
		add(title);
		add(Box.createVerticalStrut(8));
		add(button("Route to task", plugin::routeToTask));
		add(Box.createVerticalStrut(4));
		add(button("Route to Slayer master", plugin::routeToMaster));
		add(Box.createVerticalStrut(4));
		add(button("Stop", plugin::stop));
		add(Box.createVerticalStrut(10));

		places.setLayout(new BoxLayout(places, BoxLayout.Y_AXIS));
		places.setBackground(ColorScheme.DARK_GRAY_COLOR);
		places.setAlignmentX(Component.LEFT_ALIGNMENT);
		add(places);
	}

	void setShortestPathMissing(boolean missing)
	{
		shortestPathNotice.setVisible(missing);
		revalidate();
		repaint();
	}

	/**
	 * @param chosen the place "Route to task" goes to
	 */
	void show(@Nullable SlayerTask task, List<Choice> choices, @Nullable Choice chosen)
	{
		title.setText(task == null ? "No Slayer task" : task.getRemaining() + " x " + task.getName());
		places.removeAll();
		if (task != null && choices.isEmpty())
		{
			places.add(text("No checked place for this task yet.", ColorScheme.LIGHT_GRAY_COLOR));
		}
		for (Choice choice : choices)
		{
			places.add(card(choice, choice.equals(chosen)));
			places.add(Box.createVerticalStrut(5));
		}
		places.revalidate();
		places.repaint();
	}

	private JComponent card(Choice choice, boolean chosen)
	{
		final Places.Place place = choice.getPlace();
		final JPanel lines = new JPanel();
		lines.setLayout(new BoxLayout(lines, BoxLayout.Y_AXIS));
		lines.setOpaque(false);
		lines.add(text(place.getName(), chosen ? ColorScheme.BRAND_ORANGE : Color.WHITE));
		final String facts = facts(place);
		if (!facts.isEmpty())
		{
			lines.add(text(facts, ColorScheme.LIGHT_GRAY_COLOR));
		}
		if (!choice.isOpen())
		{
			lines.add(text("Needs " + String.join(", ", choice.getMissing()), ColorScheme.PROGRESS_ERROR_COLOR));
		}
		if (place.getNote() != null)
		{
			lines.add(text(place.getNote(), ColorScheme.LIGHT_GRAY_COLOR));
		}

		final JButton go = new JButton("Go");
		go.setToolTipText("Route here, and remember this place for the task");
		go.addActionListener(e -> plugin.pick(place));
		final JPanel side = new JPanel(new BorderLayout());
		side.setOpaque(false);
		side.add(go, BorderLayout.NORTH);

		final JPanel card = new JPanel(new BorderLayout(6, 0));
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(new EmptyBorder(6, 8, 6, 6));
		card.add(lines, BorderLayout.CENTER);
		card.add(side, BorderLayout.EAST);
		return fullWidth(card);
	}

	private static String facts(Places.Place place)
	{
		final StringBuilder facts = new StringBuilder();
		append(facts, place.isWilderness() ? "Wilderness" : null);
		append(facts, place.getCombat());
		append(facts, "yes".equals(place.getCannon()) ? "cannon"
			: "no".equals(place.getCannon()) ? "no cannon" : null);
		append(facts, place.isInside() ? null : "route to entrance");
		return facts.toString();
	}

	private static void append(StringBuilder text, @Nullable String part)
	{
		if (part != null)
		{
			text.append(text.length() == 0 ? "" : ", ").append(part);
		}
	}

	private static JLabel text(String text, Color color)
	{
		final String escaped = text.replace("&", "&amp;").replace("<", "&lt;");
		final JLabel label = new JLabel("<html><body style='width:" + TEXT_WIDTH * 3 / 4 + "px'>" + escaped + "</body></html>");
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		label.setAlignmentX(Component.LEFT_ALIGNMENT);
		return label;
	}

	private static JComponent button(String text, Runnable action)
	{
		final JButton button = new JButton(text);
		button.addActionListener(e -> action.run());
		return fullWidth(button);
	}

	private static JComponent fullWidth(JComponent component)
	{
		component.setAlignmentX(Component.LEFT_ALIGNMENT);
		component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
		return component;
	}
}
