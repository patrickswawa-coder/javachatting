package client;

import java.awt.Color;
import java.awt.Font;
import java.awt.Insets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * [추가] 채팅 메시지를 화면에 그리는 클래스
 * 메시지 목록을 따로 저장해 두고, 테마가 바뀌면 새 색으로 다시 그림.
 * (나중에 말풍선 디자인으로 바꿀 때는 이 클래스의 그리는 부분만 바꾸면 됨)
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

		Message(Type type, String sender, String target, String text, boolean mine) {
			this.type = type;
			this.sender = sender;
			this.target = target;
			this.text = text;
			this.mine = mine;
			this.time = LocalTime.now();
		}
	}

	private final List<Message> messages = new ArrayList<>();
	private JTextPane pane;

	public ChatView() {
		pane = new JTextPane();
		pane.setEditable(false);
		pane.setMargin(new Insets(12, 18, 12, 18));
		setViewportView(pane);
		setBorder(BorderFactory.createEmptyBorder());
		getVerticalScrollBar().setUnitIncrement(16);
		applyColors();
	}

	/** 일반 채팅 메시지 */
	public void addChat(String sender, String text, boolean mine) {
		add(new Message(Type.CHAT, sender, "", text, mine));
	}

	/** 귓속말. sentByMe가 true면 "나 → target", 아니면 "sender → 나" */
	public void addWhisper(String sender, String target, String text, boolean sentByMe) {
		add(new Message(Type.WHISPER, sender, target, text, sentByMe));
	}

	/** 안내 메시지 (가운데 정렬, 흐린 글씨) */
	public void addSystem(String text) {
		add(new Message(Type.SYSTEM, "", "", text, false));
	}

	/** 채팅창 비우기 (방을 나갈 때) */
	public void clear() {
		messages.clear();
		rerender();
	}

	/** 지금 채팅창에 보이는 글자 전체 (테스트용) */
	public String getPlainText() {
		try {
			return pane.getDocument().getText(0, pane.getDocument().getLength());
		} catch (BadLocationException e) {
			return "";
		}
	}

	public JTextPane getTextPane() {
		return pane;
	}

	private void add(Message m) {
		messages.add(m);
		render(m);
		pane.setCaretPosition(pane.getDocument().getLength()); // 맨 아래로 자동 스크롤
	}

	/** 테마가 바뀌면 Swing이 자동으로 호출함 → 새 색으로 다시 그림 */
	@Override
	public void updateUI() {
		super.updateUI();
		if (pane != null) {
			setBorder(BorderFactory.createEmptyBorder());
			applyColors();
			rerender();
		}
	}

	private void applyColors() {
		Color bg = ChatTheme.content();
		pane.setBackground(bg);
		getViewport().setBackground(bg);
	}

	private void rerender() {
		StyledDocument doc = pane.getStyledDocument();
		try {
			doc.remove(0, doc.getLength());
		} catch (BadLocationException e) {
			// 무시
		}
		for (Message m : messages) {
			render(m);
		}
		pane.setCaretPosition(doc.getLength());
	}

	// ===== 메시지 한 개 그리기 =====
	private void render(Message m) {
		StyledDocument doc = pane.getStyledDocument();
		Font base = pane.getFont();
		String time = m.time.format(TIME_FORMAT);

		try {
			int start = doc.getLength();
			switch (m.type) {
			case CHAT: {
				// 첫 줄: 닉네임(색) + 시간(흐리게)
				insert(doc, m.sender + (m.mine ? " (나)" : ""), style(ChatTheme.nickColor(m.sender), base.getSize(), true, false));
				insert(doc, "  " + time + "\n", style(ChatTheme.muted(), base.getSize() - 2, false, false));
				paragraph(doc, start, doc.getLength() - start, StyleConstants.ALIGN_LEFT, 10);
				// 둘째 줄: 내용
				int body = doc.getLength();
				insert(doc, m.text + "\n", style(ChatTheme.text(), base.getSize() + 1, false, false));
				paragraph(doc, body, doc.getLength() - body, StyleConstants.ALIGN_LEFT, 2);
				break;
			}
			case WHISPER: {
				String who = m.mine ? "나 → " + m.target : m.sender + " → 나";
				insert(doc, "귓속말  " + who, style(ChatTheme.whisper(), base.getSize(), true, false));
				insert(doc, "  " + time + "\n", style(ChatTheme.muted(), base.getSize() - 2, false, false));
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
}
