package client;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.Icon;

/**
 * [추가] 아이디 첫 글자가 들어간 동그란 프로필 아이콘
 * 색은 닉네임 색과 같음
 */
public class AvatarIcon implements Icon {
	private final String id;
	private final int size;

	public AvatarIcon(String id, int size) {
		this.id = id == null ? "" : id;
		this.size = size;
	}

	@Override
	public void paintIcon(Component c, Graphics g, int x, int y) {
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

		g2.setColor(ChatTheme.nickColor(id));
		g2.fillOval(x, y, size, size);

		String initial = id.isEmpty() ? "?" : id.substring(0, 1).toUpperCase();
		Font base = c != null ? c.getFont() : new Font(Font.DIALOG, Font.PLAIN, 12);
		g2.setFont(base.deriveFont(Font.BOLD, size * 0.45f));
		FontMetrics fm = g2.getFontMetrics();
		g2.setColor(ChatTheme.isDark() ? new Color(0x2C2C2A) : Color.WHITE);
		int tx = x + (size - fm.stringWidth(initial)) / 2;
		int ty = y + (size - fm.getHeight()) / 2 + fm.getAscent();
		g2.drawString(initial, tx, ty);
		g2.dispose();
	}

	@Override
	public int getIconWidth() {
		return size;
	}

	@Override
	public int getIconHeight() {
		return size;
	}
}
