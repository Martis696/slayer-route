package com.slayerroute;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.QuadCurve2D;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * The hunter's journal look of the side panel: its colours and the parts it is drawn with.
 */
final class Look
{
	static final Color PAPER = ColorScheme.DARK_GRAY_COLOR;
	static final Color BOX = new Color(31, 30, 29);
	static final Color BOX_HEAD = new Color(43, 39, 33);
	static final Color RIM = new Color(66, 57, 42);
	static final Color STITCH = new Color(96, 81, 58);
	static final Color INK = new Color(201, 189, 163);
	static final Color MUTED = new Color(150, 139, 111);
	static final Color TITLE = new Color(240, 223, 184);
	static final Color ACCENT = new Color(255, 152, 31);
	static final Color GOOD = new Color(95, 196, 99);
	static final Color BAD = new Color(240, 102, 90);
	static final Color WARN = new Color(224, 160, 74);
	static final Color BLUE = new Color(89, 182, 207);
	private static final Color RUST = new Color(200, 69, 31);
	private static final Color DARK_RUST = new Color(151, 36, 15);
	/**
	 * Width for text between the panel's margins, even while the scroll bar shows
	 */
	static final int WIDTH = 203;

	private Look()
	{
	}

	private static Graphics2D smooth(Graphics g)
	{
		final Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		return g2;
	}

	/**
	 * The name on top of a page, as large as fits on one line
	 */
	static JLabel title(String name)
	{
		final JLabel label = new JLabel(name);
		final Font normal = FontManager.getRunescapeBoldFont();
		final Font large = normal.deriveFont(32f);
		final FontMetrics metrics = label.getFontMetrics(large);
		label.setFont(metrics.stringWidth(name) <= WIDTH ? large : normal);
		label.setForeground(TITLE);
		label.setToolTipText(name);
		return GearPanel.left(label);
	}

	static JLabel bold(String text, Color color)
	{
		final JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setForeground(color);
		return GearPanel.left(label);
	}

	/**
	 * A stitched line between two parts of a page
	 */
	static JComponent rule()
	{
		final JComponent rule = new JComponent()
		{
			@Override
			protected void paintComponent(Graphics g)
			{
				final Graphics2D g2 = (Graphics2D) g.create();
				g2.setColor(STITCH);
				g2.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[]{3, 2}, 0));
				g2.drawLine(0, getHeight() / 2, getWidth(), getHeight() / 2);
				g2.dispose();
			}
		};
		rule.setPreferredSize(new Dimension(0, 13));
		return GearPanel.fullWidth(rule);
	}

	/**
	 * Text on the left and a word on the right
	 */
	static JPanel line(JComponent left, JComponent right)
	{
		final JPanel line = new JPanel(new BorderLayout(6, 0));
		line.setOpaque(false);
		line.add(left, BorderLayout.CENTER);
		line.add(right, BorderLayout.EAST);
		return line;
	}

	/**
	 * A thin framed box, with a heading when it has one
	 */
	static JPanel box(JComponent heading, JComponent inside)
	{
		final JPanel box = new JPanel(new BorderLayout());
		box.setBackground(BOX);
		box.setBorder(BorderFactory.createLineBorder(RIM));
		if (heading != null)
		{
			final JPanel head = new JPanel(new BorderLayout());
			head.setBackground(BOX_HEAD);
			head.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, RIM), new EmptyBorder(4, 7, 4, 7)));
			head.add(heading, BorderLayout.CENTER);
			box.add(head, BorderLayout.NORTH);
		}
		box.add(inside, BorderLayout.CENTER);
		return box;
	}

	/**
	 * A main button
	 */
	static JButton action(String text, Runnable action)
	{
		final JButton button = new JButton(text)
		{
			@Override
			protected void paintComponent(Graphics g)
			{
				final Graphics2D g2 = smooth(g);
				final boolean lit = getModel().isRollover() && !getModel().isPressed();
				g2.setColor(new Color(79, 20, 8));
				g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
				g2.setPaint(new GradientPaint(0, 0, lit ? GearPanel.blend(Color.WHITE, RUST, 0.12) : RUST, 0, getHeight(), DARK_RUST));
				g2.fillRoundRect(0, 0, getWidth(), getHeight() - 2, 6, 6);
				g2.dispose();
				super.paintComponent(g);
			}
		};
		GearPanel.style(button, action);
		button.setForeground(new Color(255, 243, 210));
		button.setContentAreaFilled(false);
		button.setOpaque(false);
		return (JButton) GearPanel.fullWidth(button);
	}

	/**
	 * A tab that hangs from the top of the panel like a bookmark
	 */
	static class Ribbon extends JLabel
	{
		private static final int HEIGHT = 38;
		private boolean selected;

		Ribbon(String name)
		{
			super(name, SwingConstants.CENTER);
			setFont(FontManager.getRunescapeBoldFont());
			setPreferredSize(new Dimension(0, HEIGHT));
			// The words sit above the notch
			setBorder(new EmptyBorder(0, 0, 7, 0));
		}

		void setSelected(boolean selected)
		{
			this.selected = selected;
			setForeground(selected ? new Color(255, 243, 210) : INK);
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			final Graphics2D g2 = smooth(g);
			final int bottom = selected ? getHeight() : getHeight() - 4;
			final Polygon shape = new Polygon(new int[]{0, getWidth(), getWidth(), getWidth() / 2, 0}, new int[]{0, 0, bottom, bottom - 7, bottom}, 5);
			g2.setPaint(selected ? new GradientPaint(0, 0, RUST, 0, bottom, DARK_RUST) : new Color(62, 54, 43));
			g2.fillPolygon(shape);
			g2.dispose();
			super.paintComponent(g);
		}
	}

	/**
	 * A round slot with an item in it. Set the item with {@code itemManager.getImage(id).addTo(slot)}.
	 */
	static class Round extends JLabel
	{
		private final Color ring;
		private final boolean faded;
		private boolean hover;

		/**
		 * @param marked green ring, for something the player wears or has
		 * @param faded  for something the player doesn't have
		 */
		Round(int size, boolean marked, boolean faded)
		{
			this.ring = marked ? GOOD : STITCH;
			this.faded = faded;
			setHorizontalAlignment(SwingConstants.CENTER);
			setVerticalAlignment(SwingConstants.CENTER);
			setFont(FontManager.getRunescapeSmallFont());
			setForeground(MUTED);
			final Dimension dimension = new Dimension(size, size);
			setPreferredSize(dimension);
			setMinimumSize(dimension);
			setMaximumSize(dimension);
		}

		void setHover(boolean hover)
		{
			this.hover = hover;
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			final Graphics2D g2 = smooth(g);
			g2.setColor(hover ? GearPanel.HOVER : new Color(27, 26, 25));
			g2.fillOval(1, 1, getWidth() - 3, getHeight() - 3);
			g2.setColor(ring);
			g2.setStroke(new BasicStroke(ring == GOOD ? 2 : 1));
			g2.drawOval(1, 1, getWidth() - 3, getHeight() - 3);
			if (faded)
			{
				g2.setComposite(AlphaComposite.SrcOver.derive(0.4f));
			}
			super.paintComponent(g2);
			g2.dispose();
		}
	}

	/**
	 * A wax seal, for a prayer icon
	 */
	static class Seal extends JLabel
	{
		Seal(int size)
		{
			setHorizontalAlignment(SwingConstants.CENTER);
			setVerticalAlignment(SwingConstants.CENTER);
			final Dimension dimension = new Dimension(size, size);
			setPreferredSize(dimension);
			setMinimumSize(dimension);
			setMaximumSize(dimension);
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			final Graphics2D g2 = smooth(g);
			g2.setPaint(new GradientPaint(0, 0, new Color(205, 58, 44), getWidth(), getHeight(), new Color(125, 20, 12)));
			g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
			g2.setColor(new Color(163, 38, 27));
			g2.setStroke(new BasicStroke(2));
			g2.drawOval(2, 2, getWidth() - 5, getHeight() - 5);
			g2.dispose();
			super.paintComponent(g);
		}
	}

	/**
	 * The dashes between two stops of the trail
	 */
	static JComponent dashes(int middle, boolean bendRight)
	{
		final JComponent dashes = new JComponent()
		{
			@Override
			protected void paintComponent(Graphics g)
			{
				final Graphics2D g2 = smooth(g);
				g2.setColor(ACCENT);
				g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[]{5, 4}, 0));
				g2.draw(new QuadCurve2D.Float(middle, 0, middle + (bendRight ? 12 : -12), getHeight() / 2f, middle, getHeight()));
				g2.dispose();
			}
		};
		dashes.setPreferredSize(new Dimension(0, 22));
		return GearPanel.fullWidth(dashes);
	}

	/**
	 * How much of the task is done
	 */
	static JComponent progress(double part)
	{
		final JComponent bar = new JComponent()
		{
			@Override
			protected void paintComponent(Graphics g)
			{
				g.setColor(new Color(23, 22, 21));
				g.fillRect(0, 0, getWidth(), getHeight());
				g.setColor(RIM);
				g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
				g.setColor(ACCENT);
				g.fillRect(2, 2, (int) Math.round((getWidth() - 4) * Math.max(0, Math.min(1, part))), getHeight() - 4);
			}
		};
		bar.setPreferredSize(new Dimension(0, 8));
		return GearPanel.fullWidth(bar);
	}
}
