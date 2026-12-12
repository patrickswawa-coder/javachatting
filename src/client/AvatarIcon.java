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
	private final String status; // [추가] 접속 상태 (null이면 상태 점을 그리지 않음)

	public AvatarIcon(String id, int size) {
		this(id, size, null);
	}

	/** [추가] 오른쪽 아래에 접속 상태 점(초록/노랑/빨강)이 붙은 프로필 */
	public AvatarIcon(String id, int size, String status) {
		this.id = id == null ? "" : id;
		this.size = size;
		this.status = status;
	}

	/** [추가] 접속 상태별 점 색: online 초록, away 노랑, busy 빨강 */
	public static Color statusColor(String status) {
		if ("away".equals(status)) {
			return new Color(0xE8A317);
		}
		if ("busy".equals(status)) {
			return new Color(0xE5484D);
		}
		return ChatTheme.online();
	}

	/** [추가] 접속 상태 이름 (화면 표시용) */
	public static String statusName(String status) {
		if ("away".equals(status)) {
			return "자리비움";
		}
		if ("busy".equals(status)) {
			return "다른 용무 중";
		}
		return "온라인";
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

		// [추가] 상태 점: 배경색 테두리를 둘러서 프로필 원과 구분
		if (status != null) {
			int d = Math.max(8, size * 3 / 8);
			int dx = x + size - d + 1;
			int dy = y + size - d + 1;
			g2.setColor(ChatTheme.sidebar());
			g2.fillOval(dx - 2, dy - 2, d + 4, d + 4);
			g2.setColor(statusColor(status));
			g2.fillOval(dx, dy, d, d);
		}
		g2.dispose();
	}

	/** [추가] 상태 고르기 메뉴에 쓰는 작은 색 점 */
	public static class Dot implements Icon {
		private final String status;

		public Dot(String status) {
			this.status = status;
		}

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(statusColor(status));
			g2.fillOval(x + 1, y + 1, 8, 8);
			g2.dispose();
		}

		@Override
		public int getIconWidth() {
			return 10;
		}

		@Override
		public int getIconHeight() {
			return 10;
		}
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
