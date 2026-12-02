package client;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * [추가] 채팅 메시지를 화면에 그리는 클래스
 * 메시지 목록을 따로 저장해 두고, 테마나 보기 방식이 바뀌면 다시 그림.
 *
 * 보기 방식 두 가지:
 * - 말풍선(기본): 내 메시지는 오른쪽 강조색, 상대 메시지는 왼쪽에 프로필과 이름
 * - 목록형: 닉네임과 시간, 내용을 한 줄씩 (디스코드 스타일)
 */
public class ChatView extends JScrollPane {
	private static final long serialVersionUID = 1L;
	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

	/** 메시지 종류: 일반 채팅, 귓속말, 안내(입장/퇴장 등) */
	public enum Type {
		CHAT, WHISPER, SYSTEM
	}

	/** 화면에 표시한 메시지 한 개 */
	public static class Message {
		final Type type;
		final String sender; // 보낸 사람
		final String target; // 귓속말 받는 사람
		final String text;
		final boolean mine; // 내가 보낸 메시지인지
		final LocalTime time;
		final int msgId; // [추가] 서버가 붙인 메시지 번호 (0이면 번호 없음: 귓속말, 안내)
		int unread; // [추가] 아직 안 읽은 사람 수
		BufferedImage image; // [추가] 사진 메시지면 사진 (아니면 null)
		boolean isImage; // [추가] 사진 메시지인지 (사진을 열지 못했어도 true)

		Message(Type type, String sender, String target, String text, boolean mine) {
			this(type, sender, target, text, mine, 0, 0);
		}

		Message(Type type, String sender, String target, String text, boolean mine, int msgId, int unread) {
			this.type = type;
			this.sender = sender;
			this.target = target;
			this.text = text;
			this.mine = mine;
			this.time = LocalTime.now();
			this.msgId = msgId;
			this.unread = unread;
		}

		String timeText() {
			return time.format(TIME_FORMAT);
		}
	}

	private final List<Message> messages = new ArrayList<>();
	private boolean bubbleMode = true; // true: 말풍선, false: 목록형

	private JTextPane pane; // 목록형 화면
	private BubbleList bubbleList; // 말풍선 화면
	private boolean stickToBottom = true; // 사용자가 맨 아래를 보고 있는지
	private int lastScrollValue = 0;

	public ChatView() {
		pane = new JTextPane();
		pane.setEditable(false);
		pane.setMargin(new Insets(12, 18, 12, 18));
		bubbleList = new BubbleList();
		setViewportView(bubbleList);
		setBorder(BorderFactory.createEmptyBorder());
		getVerticalScrollBar().setUnitIncrement(16);
		setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_NEVER);
		applyColors();

		// 사용자가 직접 스크롤했을 때만 "맨 아래 보는 중" 여부를 갱신
		getVerticalScrollBar().addAdjustmentListener(e -> {
			if (e.getValue() != lastScrollValue) {
				lastScrollValue = e.getValue();
				stickToBottom = isScrolledToBottom();
			}
		});
		// 창 크기가 바뀌어도 맨 아래를 보고 있었다면 계속 맨 아래 유지
		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				if (stickToBottom) {
					SwingUtilities.invokeLater(() -> {
						JScrollBar b = getVerticalScrollBar();
						b.setValue(b.getMaximum());
					});
				}
			}
		});
	}

	// ===================== 바깥에서 쓰는 메서드 =====================

	/** 일반 채팅 메시지 */
	public void addChat(String sender, String text, boolean mine) {
		add(new Message(Type.CHAT, sender, "", text, mine));
	}

	/** [추가] 번호가 붙은 채팅 메시지 (읽음 표시용) */
	public void addChat(String sender, String text, boolean mine, int msgId, int unread) {
		add(new Message(Type.CHAT, sender, "", text, mine, msgId, unread));
	}

	/** [추가] 사진 메시지. 사진을 열지 못했으면 image가 null → 글자로 안내 */
	public void addImage(String sender, String fileName, BufferedImage image, boolean mine, int msgId, int unread) {
		String text = image != null ? "[사진] " + fileName : "[사진을 열 수 없음] " + fileName;
		Message m = new Message(Type.CHAT, sender, "", text, mine, msgId, unread);
		m.image = image;
		m.isImage = true;
		add(m);
	}

	/** [추가] 사진 메시지 개수 (테스트용) */
	public int getImageCount() {
		int n = 0;
		for (Message m : messages) {
			if (m.image != null) {
				n++;
			}
		}
		return n;
	}

	/** [추가] 안 읽은 사람 수 갱신 (말풍선 옆 숫자만 바꿈, 다시 그리지 않음) */
	public void setUnread(int msgId, int count) {
		for (int i = messages.size() - 1; i >= 0; i--) {
			Message m = messages.get(i);
			if (m.msgId == msgId) {
				m.unread = count;
				bubbleList.updateUnread(m);
				return;
			}
		}
	}

	/** [추가] 안 읽은 사람 수 (테스트용) */
	public int getUnread(int msgId) {
		for (Message m : messages) {
			if (m.msgId == msgId) {
				return m.unread;
			}
		}
		return -1;
	}

	/** 귓속말. sentByMe가 true면 "나 → target", 아니면 "sender → 나" */
	public void addWhisper(String sender, String target, String text, boolean sentByMe) {
		add(new Message(Type.WHISPER, sender, target, text, sentByMe));
	}

	/** 안내 메시지 (가운데, 흐린 글씨) */
	public void addSystem(String text) {
		add(new Message(Type.SYSTEM, "", "", text, false));
	}

	/** 채팅창 비우기 (방을 옮길 때) */
	public void clear() {
		messages.clear();
		rerender();
	}

	/** 말풍선 ↔ 목록형 전환 */
	public void setBubbleMode(boolean bubble) {
		bubbleMode = bubble;
		setViewportView(bubble ? bubbleList : pane);
		applyColors();
		rerender();
	}

	public boolean isBubbleMode() {
		return bubbleMode;
	}

	/** 지금까지의 메시지를 글자로 (테스트, 복사용). 보기 방식과 관계없이 같은 형식 */
	public String getPlainText() {
		StringBuilder sb = new StringBuilder();
		for (Message m : messages) {
			switch (m.type) {
			case CHAT:
				sb.append(m.sender).append(m.mine ? " (나)" : "").append("  ").append(m.timeText()).append('\n');
				sb.append(m.text).append('\n');
				break;
			case WHISPER:
				sb.append("귓속말  ").append(whisperLabel(m)).append("  ").append(m.timeText()).append('\n');
				sb.append(m.text).append('\n');
				break;
			default:
				sb.append(m.text).append('\n');
			}
		}
		return sb.toString();
	}

	/** 맨 아래까지 스크롤되어 있는지 (테스트용) */
	public boolean isScrolledToBottom() {
		JScrollBar b = getVerticalScrollBar();
		return b.getValue() + b.getModel().getExtent() >= b.getMaximum() - 2;
	}

	// ===================== 내부 처리 =====================

	private void add(Message m) {
		messages.add(m);
		if (bubbleMode) {
			bubbleList.addMessage(m, messages.size() >= 2 ? messages.get(messages.size() - 2) : null);
		} else {
			renderText(m);
		}
		scrollToBottom();
	}

	/** 테마가 바뀌면 Swing이 자동으로 호출함 → 새 색으로 다시 그림 */
	@Override
	public void updateUI() {
		super.updateUI();
		if (pane != null) {
			setBorder(BorderFactory.createEmptyBorder());
			// 화면에 안 보이는 쪽도 새 테마 적용
			SwingUtilities.updateComponentTreeUI(bubbleMode ? pane : bubbleList);
			applyColors();
			rerender();
		}
	}

	private void applyColors() {
		Color bg = ChatTheme.content();
		pane.setBackground(bg);
		bubbleList.setBackground(bg);
		getViewport().setBackground(bg);
	}

	private void rerender() {
		if (bubbleMode) {
			bubbleList.clearRows();
			Message prev = null;
			for (Message m : messages) {
				bubbleList.addMessage(m, prev);
				prev = m;
			}
			bubbleList.revalidate();
			bubbleList.repaint();
		} else {
			StyledDocument doc = pane.getStyledDocument();
			try {
				doc.remove(0, doc.getLength());
			} catch (BadLocationException e) {
				// 무시
			}
			for (Message m : messages) {
				renderText(m);
			}
		}
		scrollToBottom();
	}

	private void scrollToBottom() {
		stickToBottom = true;
		if (!bubbleMode) {
			pane.setCaretPosition(pane.getDocument().getLength());
			return;
		}
		bubbleList.revalidate();
		validate(); // 새 말풍선 크기를 바로 계산
		JScrollBar b = getVerticalScrollBar();
		b.setValue(b.getMaximum());
		// 레이아웃이 한 번 더 바뀌는 경우를 대비해 한 번 더
		SwingUtilities.invokeLater(() -> b.setValue(b.getMaximum()));
	}

	private static String whisperLabel(Message m) {
		return m.mine ? "나 → " + m.target : m.sender + " → 나";
	}

	// ===================== 목록형 그리기 =====================
	private void renderText(Message m) {
		StyledDocument doc = pane.getStyledDocument();
		Font base = pane.getFont();
		try {
			int start = doc.getLength();
			switch (m.type) {
			case CHAT: {
				insert(doc, m.sender + (m.mine ? " (나)" : ""), style(ChatTheme.nickColor(m.sender), base.getSize(), true, false));
				insert(doc, "  " + m.timeText() + "\n", style(ChatTheme.muted(), base.getSize() - 2, false, false));
				paragraph(doc, start, doc.getLength() - start, StyleConstants.ALIGN_LEFT, 10);
				int body = doc.getLength();
				if (m.image != null) { // [추가] 사진은 작은 미리보기로
					SimpleAttributeSet icon = new SimpleAttributeSet();
					StyleConstants.setIcon(icon, new ImageIcon(ImageBubble.scaledCopy(m.image, 160)));
					insert(doc, " ", icon);
					insert(doc, "\n", style(ChatTheme.text(), base.getSize(), false, false));
				} else {
					insert(doc, m.text + "\n", style(ChatTheme.text(), base.getSize() + 1, false, false));
				}
				paragraph(doc, body, doc.getLength() - body, StyleConstants.ALIGN_LEFT, 2);
				break;
			}
			case WHISPER: {
				insert(doc, "귓속말  " + whisperLabel(m), style(ChatTheme.whisper(), base.getSize(), true, false));
				insert(doc, "  " + m.timeText() + "\n", style(ChatTheme.muted(), base.getSize() - 2, false, false));
				paragraph(doc, start, doc.getLength() - start, StyleConstants.ALIGN_LEFT, 10);
				int body = doc.getLength();
				insert(doc, m.text + "\n", style(ChatTheme.whisper(), base.getSize() + 1, false, true));
				paragraph(doc, body, doc.getLength() - body, StyleConstants.ALIGN_LEFT, 2);
				break;
			}
			case SYSTEM:
			default: {
				insert(doc, m.text + "\n", style(ChatTheme.muted(), base.getSize() - 1, false, false));
				paragraph(doc, start, doc.getLength() - start, StyleConstants.ALIGN_CENTER, 10);
				break;
			}
			}
		} catch (BadLocationException e) {
			// 무시
		}
	}

	private static void insert(StyledDocument doc, String s, SimpleAttributeSet a) throws BadLocationException {
		doc.insertString(doc.getLength(), s, a);
	}

	private static SimpleAttributeSet style(Color color, int size, boolean bold, boolean italic) {
		SimpleAttributeSet a = new SimpleAttributeSet();
		StyleConstants.setForeground(a, color);
		StyleConstants.setFontSize(a, size);
		StyleConstants.setBold(a, bold);
		StyleConstants.setItalic(a, italic);
		return a;
	}

	private static void paragraph(StyledDocument doc, int start, int length, int align, float spaceAbove) {
		SimpleAttributeSet p = new SimpleAttributeSet();
		StyleConstants.setAlignment(p, align);
		StyleConstants.setSpaceAbove(p, spaceAbove);
		doc.setParagraphAttributes(start, length, p, false);
	}

	// ===================== 말풍선 그리기 =====================

	/**
	 * 말풍선들을 위에서 아래로 쌓는 패널.
	 * 가로 폭은 채팅창 폭을 따라가고(Scrollable), 세로는 메시지 양만큼 늘어남.
	 */
	private static class BubbleList extends JPanel implements Scrollable {
		private static final long serialVersionUID = 1L;
		private static final int AVATAR = 34;

		private int lastWidth = -1;
		private final Map<Integer, JLabel> unreadLabels = new HashMap<>(); // [추가] 메시지 번호 → 안 읽은 수 라벨

		BubbleList() {
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setBorder(BorderFactory.createEmptyBorder(12, 16, 16, 16));
			// 창 폭이 바뀌면 말풍선 줄바꿈과 높이를 다시 계산
			addComponentListener(new ComponentAdapter() {
				@Override
				public void componentResized(ComponentEvent e) {
					if (getWidth() != lastWidth) {
						lastWidth = getWidth();
						invalidateTree(BubbleList.this);
						revalidate();
						repaint();
					}
				}
			});
		}

		private static void invalidateTree(Container c) {
			for (Component child : c.getComponents()) {
				child.invalidate();
				if (child instanceof Container) {
					invalidateTree((Container) child);
				}
			}
		}

		/** 메시지 한 개를 한 줄(row)로 만들어 추가. prev는 바로 앞 메시지(연속 메시지 묶기용) */
		void addMessage(Message m, Message prev) {
			// 같은 사람이 연달아 보낸 일반 메시지면 프로필과 이름을 생략 (카톡처럼)
			boolean continued = m.type == Type.CHAT && prev != null && prev.type == Type.CHAT
					&& prev.sender.equals(m.sender) && prev.mine == m.mine;
			add(Box.createVerticalStrut(continued ? 3 : 10));
			switch (m.type) {
			case SYSTEM:
				add(systemRow(m));
				break;
			case WHISPER:
				add(m.mine ? myRow(m, true) : otherRow(m, false, true));
				break;
			case CHAT:
			default:
				add(m.mine ? myRow(m, false) : otherRow(m, continued, false));
				break;
			}
		}

		// 가운데 알약 모양 안내
		private JComponent systemRow(Message m) {
			Row row = new Row();
			JLabel pill = new PillLabel(m.text);
			row.add(Box.createHorizontalGlue());
			row.add(pill);
			row.add(Box.createHorizontalGlue());
			return row;
		}

		// 내 메시지: 오른쪽 정렬, [시간][말풍선]
		private JComponent myRow(Message m, boolean whisper) {
			Row row = new Row();
			row.add(Box.createHorizontalGlue());

			Column col = new Column(Component.RIGHT_ALIGNMENT);
			if (whisper) {
				col.add(caption("귓속말  " + whisperLabel(m), ChatTheme.whisper(), Component.RIGHT_ALIGNMENT));
				col.add(Box.createVerticalStrut(3));
			}
			Line line = new Line(Component.RIGHT_ALIGNMENT);
			line.add(metaColumn(m, Component.RIGHT_ALIGNMENT)); // [수정] 시간 → 안 읽은 수 + 시간
			line.add(Box.createHorizontalStrut(6));
			line.add(contentBubble(m, whisper ? Bubble.WHISPER : Bubble.MINE));
			col.add(line);
			row.add(col);
			return row;
		}

		// 상대 메시지: 왼쪽 정렬, [프로필][이름 / 말풍선 시간]
		private JComponent otherRow(Message m, boolean continued, boolean whisper) {
			Row row = new Row();
			JLabel avatar = new JLabel(continued ? null : new AvatarIcon(m.sender, AVATAR));
			Dimension a = new Dimension(AVATAR, continued ? 1 : AVATAR);
			avatar.setPreferredSize(a);
			avatar.setMinimumSize(a);
			avatar.setMaximumSize(a);
			avatar.setAlignmentY(Component.TOP_ALIGNMENT);
			row.add(avatar);
			row.add(Box.createHorizontalStrut(8));

			Column col = new Column(Component.LEFT_ALIGNMENT);
			col.setAlignmentY(Component.TOP_ALIGNMENT);
			if (!continued) {
				String name = whisper ? "귓속말  " + whisperLabel(m) : m.sender;
				Color color = whisper ? ChatTheme.whisper() : ChatTheme.nickColor(m.sender);
				col.add(caption(name, color, Component.LEFT_ALIGNMENT));
				col.add(Box.createVerticalStrut(3));
			}
			Line line = new Line(Component.LEFT_ALIGNMENT);
			line.add(contentBubble(m, whisper ? Bubble.WHISPER : Bubble.OTHER));
			line.add(Box.createHorizontalStrut(6));
			line.add(metaColumn(m, Component.LEFT_ALIGNMENT)); // [수정] 시간 → 안 읽은 수 + 시간
			col.add(line);
			row.add(col);
			row.add(Box.createHorizontalGlue());
			return row;
		}

		private static JLabel caption(String text, Color color, float alignX) {
			JLabel l = new JLabel(text);
			l.setForeground(color);
			l.setFont(l.getFont().deriveFont(Font.BOLD, l.getFont().getSize2D() - 1f));
			l.setAlignmentX(alignX);
			return l;
		}

		// [추가] 사진 메시지는 사진 말풍선, 나머지는 글자 말풍선
		private JComponent contentBubble(Message m, int kind) {
			if (m.image != null) {
				return new ImageBubble(m.image, m.text.substring("[사진] ".length()), this);
			}
			return new Bubble(m.text, kind, this);
		}

		// [추가] 말풍선 옆 [안 읽은 수 / 시간] 묶음 (카톡처럼 숫자는 시간 위, 모두 읽으면 숫자가 사라짐)
		private JComponent metaColumn(Message m, float alignX) {
			if (m.msgId <= 0) {
				return timeLabel(m); // 번호 없는 메시지(귓속말 등)는 시간만
			}
			Column col = new Column(alignX);
			col.setAlignmentY(Component.BOTTOM_ALIGNMENT);
			JLabel unread = new JLabel(unreadText(m));
			unread.setForeground(ChatTheme.accent());
			unread.setFont(unread.getFont().deriveFont(Font.BOLD, unread.getFont().getSize2D() - 2f));
			unread.setAlignmentX(alignX);
			unreadLabels.put(m.msgId, unread);
			JLabel time = timeLabel(m);
			time.setAlignmentX(alignX);
			col.add(unread);
			col.add(time);
			return col;
		}

		private static String unreadText(Message m) {
			return m.unread > 0 ? String.valueOf(m.unread) : " ";
		}

		// [추가] 숫자 라벨만 바꿈
		void updateUnread(Message m) {
			JLabel l = unreadLabels.get(m.msgId);
			if (l != null) {
				l.setText(unreadText(m));
				l.repaint();
			}
		}

		// [추가] 모든 줄을 지울 때 숫자 라벨 목록도 비움
		void clearRows() {
			unreadLabels.clear();
			removeAll();
		}

		private static JLabel timeLabel(Message m) {
			JLabel t = new JLabel(m.timeText());
			t.setForeground(ChatTheme.muted());
			t.setFont(t.getFont().deriveFont(t.getFont().getSize2D() - 2f));
			t.setAlignmentY(Component.BOTTOM_ALIGNMENT);
			return t;
		}

		/** 말풍선이 차지할 수 있는 최대 폭: 채팅창 폭의 65% (창이 좁으면 75%) */
		int maxBubbleWidth() {
			Insets in = getInsets();
			int w = getWidth() - in.left - in.right;
			if (w <= 0) {
				w = 500;
			}
			return Math.max(120, (int) (w * (w < 450 ? 0.75 : 0.65)));
		}

		// --- Scrollable: 가로는 채팅창 폭에 맞추고, 세로만 스크롤 ---
		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) {
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) {
			return r.height - 32;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return false;
		}

	}

	/** 가로 한 줄 (높이는 내용만큼, 폭은 꽉 차게) */
	private static class Row extends JPanel {
		private static final long serialVersionUID = 1L;

		Row() {
			setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
			setOpaque(false);
			setAlignmentX(Component.LEFT_ALIGNMENT);
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	/** 세로 묶음 (이름 + 말풍선 줄) — 내용 크기 그대로 */
	private static class Column extends JPanel {
		private static final long serialVersionUID = 1L;

		Column(float alignX) {
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setOpaque(false);
			setAlignmentX(alignX);
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}
	}

	/** 가로 묶음 (말풍선 + 시간) — 내용 크기 그대로, 아래쪽 정렬 */
	private static class Line extends JPanel {
		private static final long serialVersionUID = 1L;

		Line(float alignX) {
			setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
			setOpaque(false);
			setAlignmentX(alignX);
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}
	}

	/** 둥근 말풍선. 안의 글자는 최대 폭을 넘으면 자동 줄바꿈 */
	private static class Bubble extends JPanel {
		private static final long serialVersionUID = 1L;
		static final int MINE = 0, OTHER = 1, WHISPER = 2;
		private static final int PAD_X = 12, PAD_Y = 8, ARC = 18;

		private final JTextArea textArea;
		private final int kind;
		private final BubbleList owner;

		Bubble(String text, int kind, BubbleList owner) {
			this.kind = kind;
			this.owner = owner;
			setLayout(null);
			setOpaque(false);
			setAlignmentY(Component.BOTTOM_ALIGNMENT);

			// 테마가 바뀌어도(updateUI) 테두리 여백이 다시 생기지 않도록 고정
			textArea = new JTextArea(text) {
				private static final long serialVersionUID = 1L;

				@Override
				public void updateUI() {
					super.updateUI();
					setBorder(null);
					setOpaque(false);
				}
			};
			textArea.setLineWrap(true);
			textArea.setWrapStyleWord(false); // 한글은 글자 단위로 줄바꿈하는 편이 자연스러움
			textArea.setEditable(false);
			textArea.setFocusable(false);
			textArea.setOpaque(false);
			textArea.setBorder(null);
			textArea.setFont(textArea.getFont().deriveFont(textArea.getFont().getSize2D() + 1f));
			textArea.setForeground(textColor());
			textArea.setBackground(new Color(0, 0, 0, 0));
			add(textArea);
		}

		private Color bubbleColor() {
			boolean dark = ChatTheme.isDark();
			switch (kind) {
			case MINE:
				return ChatTheme.accent();
			case WHISPER:
				return dark ? new Color(0x3C3489) : new Color(0xEEEDFE);
			default:
				return dark ? new Color(0x45484D) : new Color(0xEFEFF3);
			}
		}

		private Color textColor() {
			switch (kind) {
			case MINE:
				return Color.WHITE;
			case WHISPER:
				return ChatTheme.isDark() ? new Color(0xEEEDFE) : new Color(0x26215C);
			default:
				return ChatTheme.text();
			}
		}

		/** 글자 영역 크기 계산: 한 줄로 들어가면 그 폭, 넘치면 최대 폭에서 줄바꿈 */
		private Dimension textSize() {
			int maxText = owner.maxBubbleWidth() - PAD_X * 2;
			int w = Math.max(8, Math.min(maxText, singleLineWidth()));
			textArea.setSize(w, Short.MAX_VALUE);
			int h = textArea.getPreferredSize().height;
			return new Dimension(w, h);
		}

		private int cachedWidth = -1;
		private Font cachedFont;

		/** 줄바꿈 없이 썼을 때 필요한 폭 (같은 글꼴의 줄바꿈 없는 JTextArea로 정확히 계산) */
		private int singleLineWidth() {
			Font f = textArea.getFont();
			if (cachedWidth < 0 || !f.equals(cachedFont)) {
				JTextArea probe = new JTextArea(textArea.getText());
				probe.setFont(f);
				probe.setBorder(null);
				cachedWidth = probe.getPreferredSize().width + 2;
				cachedFont = f;
			}
			return cachedWidth;
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension t = textSize();
			return new Dimension(t.width + PAD_X * 2, t.height + PAD_Y * 2);
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}

		@Override
		public Dimension getMinimumSize() {
			return getPreferredSize();
		}

		@Override
		public void doLayout() {
			Dimension t = textSize();
			textArea.setBounds(PAD_X, PAD_Y, t.width, t.height);
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(bubbleColor());
			g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
			if (kind == WHISPER) {
				g2.setColor(ChatTheme.whisper());
				g2.setStroke(new BasicStroke(1f));
				g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
			}
			g2.dispose();
		}
	}

	/** [추가] 사진 말풍선: 최대 240px로 줄여 둥근 모서리로 보여주고, 누르면 큰 창으로 */
	private static class ImageBubble extends JComponent {
		private static final long serialVersionUID = 1L;
		private static final int MAX = 240, ARC = 16;

		private final BufferedImage image;
		private final String fileName;
		private final BubbleList owner;
		private Image cached; // 지금 크기로 줄여 둔 사진 (매번 줄이지 않도록)
		private Dimension cachedSize;

		ImageBubble(BufferedImage image, String fileName, BubbleList owner) {
			this.image = image;
			this.fileName = fileName;
			this.owner = owner;
			setAlignmentY(Component.BOTTOM_ALIGNMENT);
			setToolTipText(fileName + "  (누르면 크게 보기)");
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseClicked(MouseEvent e) {
					showLarge();
				}
			});
		}

		/** 사진 비율을 유지하면서 MAX(또는 말풍선 최대 폭) 안에 들어가는 크기 */
		private Dimension fitSize() {
			int max = Math.min(MAX, owner.maxBubbleWidth());
			double s = Math.min(1.0, Math.min((double) max / image.getWidth(), (double) max / image.getHeight()));
			return new Dimension(Math.max(1, (int) Math.round(image.getWidth() * s)),
					Math.max(1, (int) Math.round(image.getHeight() * s)));
		}

		/** 큰 사진을 부드럽게 줄인 복사본 (목록형 미리보기에서도 사용) */
		static Image scaledCopy(BufferedImage img, int max) {
			double s = Math.min(1.0, Math.min((double) max / img.getWidth(), (double) max / img.getHeight()));
			int w = Math.max(1, (int) Math.round(img.getWidth() * s));
			int h = Math.max(1, (int) Math.round(img.getHeight() * s));
			return img.getScaledInstance(w, h, Image.SCALE_SMOOTH);
		}

		@Override
		public Dimension getPreferredSize() {
			return fitSize();
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}

		@Override
		public Dimension getMinimumSize() {
			return getPreferredSize();
		}

		@Override
		protected void paintComponent(Graphics g) {
			Dimension d = fitSize();
			if (cached == null || !d.equals(cachedSize)) {
				cached = image.getScaledInstance(d.width, d.height, Image.SCALE_SMOOTH);
				cachedSize = d;
			}
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			RoundRectangle2D shape = new RoundRectangle2D.Float(0, 0, d.width - 1, d.height - 1, ARC, ARC);
			g2.setClip(shape);
			g2.drawImage(cached, 0, 0, d.width, d.height, null);
			g2.setClip(null);
			g2.setColor(ChatTheme.isDark() ? new Color(255, 255, 255, 40) : new Color(0, 0, 0, 30));
			g2.draw(shape);
			g2.dispose();
		}

		/** 화면의 80% 안에 들어가게 큰 창으로 보여줌 */
		private void showLarge() {
			Window parent = SwingUtilities.getWindowAncestor(this);
			JDialog dialog = new JDialog(parent, fileName, Dialog.ModalityType.MODELESS);
			Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
			int max = (int) Math.min(screen.width * 0.8, screen.height * 0.8);
			dialog.add(new JLabel(new ImageIcon(scaledCopy(image, Math.max(max, 1)))));
			dialog.pack();
			dialog.setLocationRelativeTo(parent);
			dialog.setVisible(true);
		}
	}

	/** 가운데 안내용 알약 모양 라벨 */
	private static class PillLabel extends JLabel {
		private static final long serialVersionUID = 1L;

		PillLabel(String text) {
			super(text, SwingConstants.CENTER);
			setForeground(ChatTheme.muted());
			setFont(getFont().deriveFont(getFont().getSize2D() - 1f));
			setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
			setAlignmentY(Component.CENTER_ALIGNMENT);
		}

		@Override
		public Dimension getMaximumSize() {
			return getPreferredSize();
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			Color c = ChatTheme.isDark() ? new Color(255, 255, 255, 18) : new Color(0, 0, 0, 12);
			g2.setColor(c);
			g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
			g2.dispose();
			super.paintComponent(g);
		}
	}
}
