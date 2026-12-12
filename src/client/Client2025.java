package client;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.AWTEvent;
import java.awt.Taskbar;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Vector;

import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.AbstractBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;

public class Client2025 extends JFrame implements ActionListener, KeyListener {
	private static final long serialVersionUID = 2L;

	// [추가] 아이디 규칙 (서버와 동일): 한글/영문/숫자/_/- 만, 1~12자
	private static final String ID_RULE = "^[가-힣A-Za-z0-9_-]{1,12}$";
	// [추가] 사진 한 장의 최대 크기 (서버와 동일, 5MB)
	private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;

	// Login GUI 변수
	private JFrame loginGUI = new JFrame("로그인"); // 로그인 창 프레임
	private JPanel loginJpanel; // 로그인 패널
	private JTextField serverIP_tf; // 서버 IP 입력 필드
	private JTextField serverPort_tf; // 서버 포트 입력 필드
	private JTextField clientID_tf; // 클라이언트 ID 입력 필드
	private JLabel img_Label; // 이미지 표시 레이블
	private JButton loginBtn; // 로그인 버튼
	private String serverIP; // 서버 IP 주소
	private int serverPort; // 서버 포트 번호
	private String clientID = ""; // 클라이언트 ID (사용자 이름)

	// Main GUI 변수
	private JList<String> clientJlist = new JList<>(); // 전체 접속자 명단, 첫번째는 자기 자신 //11-20
	private JList<String> roomJlist = new JList<>(); // 11-21
	private JList<String> roomMemberJlist = new JList<>(); // [추가] 현재 채팅방 참여자 명단
	private JTextField msg_tf;
	private ChatView chatView = new ChatView(); // [수정] JTextArea → ChatView (말풍선/목록형, 닉네임 색상, 시간, 귓속말/안내 구분)
	private JButton noteBtn = new JButton("쪽지"); // 11-27
	private JButton joinRoomBtn = new JButton("참여");
	private JButton createRoomBtn = new JButton("새 방");
	private JButton sendBtn = new AccentButton("전송"); // [수정] 강조색 버튼
	private JButton exitRoomBtn = new JButton("나가기");
	private JButton clientExitBtn = new JButton("채팅 종료");

	// [추가] 디자인용 화면 요소
	private JButton themeBtn = new JButton(); // 라이트/다크 전환
	private JButton loginThemeBtn = new JButton(); // 로그인 창의 라이트/다크 전환
	private JButton viewModeBtn = new JButton("목록형으로 보기"); // 말풍선 ↔ 목록형 전환
	private JButton saveChatBtn = new JButton("대화 저장"); // [추가] 대화 내용을 txt 파일로 저장
	private JButton imageBtn = new JButton("사진"); // [추가] 사진 보내기
	private JLabel myNameLabel = new JLabel(); // 사이드바 위쪽 내 아이디
	private JLabel roomTitleLabel = new JLabel(); // 채팅창 위쪽 방 이름
	private JLabel roomCountLabel = new JLabel(); // 방 참여자 수
	private JLabel clientCountLabel = new JLabel("접속자"); // 접속자 수
	private JLabel roomListLabel = new JLabel("채팅방"); // 방 개수

	// 클라이언트 관리
	private Vector<String> clientVC = new Vector<>(); // 전체 접속자 ID 목록
	private Vector<String> roomClientVC = new Vector<>(); // 채팅방 이름 목록
	private Vector<String> roomMemberVC = new Vector<>(); // [추가] 현재 채팅방 참여자 목록
	private String myRoomID = ""; // 현재 클라이언트가 참여한 채팅방 ID

	// network 변수
	private Socket socket; // 서버 연결 소켓
	private DataInputStream dis; // 서버로부터 데이터를 읽어오는 스트림
	private DataOutputStream dos; // 서버로 데이터를 보내는 스트림

	// 기타
	private boolean socketEstablished = false; // 소켓 연결 성공 여부 플래그
	private volatile boolean closing = false; // [추가] 스스로 종료하는 중인지 (서버 종료 알림창 중복 방지)

	// [추가] 입력 중 표시
	private JLabel typingLabel = new JLabel(" "); // 입력창 위 "OO님이 입력 중..."
	private Set<String> typingUsers = new LinkedHashSet<>(); // 지금 입력 중인 다른 사람들
	private boolean typingSent = false; // 내가 "입력 중"을 보낸 상태인지
	private Timer typingStopTimer; // 3초 동안 입력이 없으면 "입력 끝"을 보냄
	private boolean typingCheckQueued = false; // 입력창 변경을 모아서 한 번만 확인

	// [추가] 읽음 표시
	private int lastReceivedMsgId = 0; // 지금 방에서 받은 가장 큰 메시지 번호
	private int lastReadSentId = 0; // 서버에 "여기까지 읽음"으로 알린 번호

	// [추가] 이모지
	private JButton emojiBtn = new JButton("😊");
	private static final String[] EMOJIS = { "😀", "😂", "🤣", "😊", "😍", "😘", "😎", "🤔", "😅", "😭", "😡", "😱", "🥳",
			"😴", "🙄", "😇", "👍", "👎", "👏", "🙏", "👋", "💪", "🙌", "👌", "❤", "💔", "🔥", "✨", "🎉", "💯", "⭐", "☕",
			"🍕", "🍺", "⚽", "🎮", "📚", "💻", "⏰", "✅" };
	// 이모지를 그릴 수 없는 컴퓨터를 위한 글자 이모티콘
	private static final String[] EMOTICONS = { "^^", "^_^", "ㅎㅎ", "ㅋㅋ", "ㅠㅠ", "ㅜㅜ", "-_-", "o_O", "(＾▽＾)",
			"(ㅠ_ㅠ)", "(￣▽￣)", "(•̀ᴗ•́)و", "♥", "★", "♪", "☆" };

	// [추가] 접속 상태
	private static final String[] STATUSES = { "online", "away", "busy" };
	private static final int AUTO_AWAY_MINUTES = 5; // 이 시간 동안 키보드/마우스 입력이 없으면 자동으로 '자리비움'
	private Map<String, String> statusMap = new HashMap<>(); // 아이디 → 상태 (없으면 online)
	private String myStatus = "online";
	private boolean autoAway = false; // 자동으로 자리비움이 된 상태인지 (손을 대면 다시 온라인)
	private volatile long lastActivity = System.currentTimeMillis();
	private JButton statusBtn = new JButton();

	// [추가] 대화 검색
	private JPanel searchBar = new JPanel(new BorderLayout(6, 0));
	private JTextField searchField = new JTextField();
	private JLabel searchCountLabel = new JLabel("");
	private JButton searchPrevBtn = new JButton("이전");
	private JButton searchNextBtn = new JButton("다음");
	private JButton searchCloseBtn = new JButton("닫기");

	// [추가] 멘션: 창을 안 보고 있을 때 쌓인 멘션 수 (제목에 표시)
	private int pendingMentions = 0;

	public Client2025() {
		initializeLoginGUI();
		initializeMainGUI();
		addActionListeners(); // 11-13
	}

	// ===================== 로그인 화면 =====================
	// [수정] 좌표 고정(null layout) → BoxLayout으로 세로 정렬, 테마 적용
	void initializeLoginGUI() {
		loginGUI.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		loginGUI.setSize(380, 600);
		loginGUI.setLocationRelativeTo(null);
		loginGUI.setResizable(false);

		loginJpanel = new JPanel();
		loginJpanel.setBorder(new EmptyBorder(24, 32, 20, 32));
		loginJpanel.setLayout(new BoxLayout(loginJpanel, BoxLayout.Y_AXIS));
		loginGUI.setContentPane(loginJpanel);

		ImageIcon im = new ImageIcon("images/다람쥐.jpg");
		img_Label = new JLabel(im);
		img_Label.setAlignmentX(Component.LEFT_ALIGNMENT);
		JPanel imgRow = row(img_Label);
		imgRow.setLayout(new FlowLayout(FlowLayout.CENTER, 0, 0));
		loginJpanel.add(imgRow);
		loginJpanel.add(Box.createVerticalStrut(18));

		JLabel title = new JLabel("Java Chat");
		title.putClientProperty("FlatLaf.styleClass", "h1");
		loginJpanel.add(row(title));
		JLabel subtitle = new JLabel("서버에 접속해서 대화를 시작하세요");
		subtitle.putClientProperty("FlatLaf.styleClass", "small");
		loginJpanel.add(row(subtitle));
		loginJpanel.add(Box.createVerticalStrut(20));

		serverIP_tf = new JTextField("127.0.0.1"); // 기본 IP 주소 설정
		serverPort_tf = new JTextField("12345"); // 기본 포트 번호 설정
		clientID_tf = new JTextField();
		clientID_tf.putClientProperty("JTextField.placeholderText", "한글/영문/숫자 1~12자");

		loginJpanel.add(formField("서버 IP", serverIP_tf));
		loginJpanel.add(formField("서버 포트", serverPort_tf));
		loginJpanel.add(formField("아이디", clientID_tf));
		loginJpanel.add(Box.createVerticalStrut(10));

		loginBtn = new AccentButton("로그인"); // 11-13 [수정] 강조색 버튼
		loginBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
		loginBtn.setPreferredSize(new Dimension(300, 40));
		loginBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
		loginJpanel.add(loginBtn);

		loginJpanel.add(Box.createVerticalGlue());
		loginThemeBtn.putClientProperty("JButton.buttonType", "toolBarButton");
		updateThemeButtonText();
		JPanel bottom = row(loginThemeBtn);
		bottom.setLayout(new FlowLayout(FlowLayout.CENTER, 0, 0));
		loginJpanel.add(bottom);

		loginGUI.getRootPane().setDefaultButton(loginBtn); // [추가] Enter로 로그인 (기본 버튼은 강조색으로 표시됨)
		loginGUI.setVisible(true); // 로그인 창 표시
		clientID_tf.requestFocusInWindow();
	}

	// 라벨 + 입력칸 묶음
	private JPanel formField(String label, JTextField field) {
		JPanel p = new JPanel();
		p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		JLabel l = new JLabel(label);
		l.putClientProperty("FlatLaf.styleClass", "small");
		l.setAlignmentX(Component.LEFT_ALIGNMENT);
		field.setAlignmentX(Component.LEFT_ALIGNMENT);
		field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
		field.setPreferredSize(new Dimension(300, 36));
		p.add(l);
		p.add(Box.createVerticalStrut(4));
		p.add(field);
		p.add(Box.createVerticalStrut(12));
		p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
		return p;
	}

	// 한 줄을 왼쪽 정렬로 차지하는 패널
	private static JPanel row(JComponent c) {
		JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		p.setOpaque(false);
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		p.add(c);
		p.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height + 2));
		return p;
	}

	// ===================== 메인 채팅 화면 =====================
	// [수정] 좌표 고정(null layout) → BorderLayout
	// 왼쪽: 사이드바(내 정보, 채팅방, 접속자) / 가운데: 채팅 / 오른쪽: 방 참여자
	// 창 크기를 바꾸면 채팅 영역이 같이 늘어남
	void initializeMainGUI() {
		// [수정] X 버튼으로 닫아도 서버에 종료를 알리고 끝내도록 직접 처리
		setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
		setSize(940, 620);
		setMinimumSize(new Dimension(760, 480));
		setLocationRelativeTo(null);

		JPanel root = new JPanel(new BorderLayout());
		setContentPane(root);
		root.add(buildSidebar(), BorderLayout.WEST);
		root.add(buildChatPanel(), BorderLayout.CENTER);
		root.add(buildMemberPanel(), BorderLayout.EAST);

		updateRoomHeader();
		setRoomControls(false);
		this.setVisible(false); // 메인 창은 로그인 성공 후 표시
	}

	private JPanel buildSidebar() {
		JPanel side = new SidebarPanel(new BorderLayout());
		side.setPreferredSize(new Dimension(230, 0));
		side.setBorder(new LineBorder(false, false, false, true, new Insets(14, 12, 12, 12)));

		// 위: 내 아이디 + 테마 전환
		JPanel me = new JPanel(new BorderLayout(8, 0));
		me.setOpaque(false);
		myNameLabel.setIconTextGap(10);
		myNameLabel.putClientProperty("FlatLaf.styleClass", "h4");
		// [추가] 이름 아래에 내 접속 상태 버튼 (누르면 상태 고르기)
		JPanel nameBox = new JPanel();
		nameBox.setOpaque(false);
		nameBox.setLayout(new BoxLayout(nameBox, BoxLayout.Y_AXIS));
		myNameLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		statusBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
		statusBtn.putClientProperty("JButton.buttonType", "toolBarButton");
		statusBtn.putClientProperty("FlatLaf.styleClass", "small");
		statusBtn.setFocusable(false);
		statusBtn.setToolTipText("내 접속 상태 바꾸기");
		updateStatusButton();
		nameBox.add(myNameLabel);
		nameBox.add(statusBtn);
		me.add(nameBox, BorderLayout.CENTER);
		themeBtn.putClientProperty("JButton.buttonType", "toolBarButton");
		themeBtn.setFocusable(false);
		me.add(themeBtn, BorderLayout.EAST);
		me.setBorder(new EmptyBorder(0, 2, 12, 0));
		side.add(me, BorderLayout.NORTH);

		// 가운데: 채팅방 목록, 접속자 목록
		JPanel lists = new JPanel(new GridLayout(2, 1, 0, 14));
		lists.setOpaque(false);
		lists.add(listSection(roomListLabel, roomJlist, createRoomBtn, joinRoomBtn));
		lists.add(listSection(clientCountLabel, clientJlist, noteBtn));
		side.add(lists, BorderLayout.CENTER);

		// 아래: 채팅 종료
		clientExitBtn.putClientProperty("JButton.buttonType", "borderless");
		JPanel bottom = new JPanel(new BorderLayout());
		bottom.setOpaque(false);
		bottom.setBorder(new EmptyBorder(10, 0, 0, 0));
		bottom.add(clientExitBtn, BorderLayout.CENTER);
		side.add(bottom, BorderLayout.SOUTH);

		roomJlist.setCellRenderer(new ItemRenderer(ItemRenderer.ROOM));
		clientJlist.setCellRenderer(new ItemRenderer(ItemRenderer.USER));
		return side;
	}

	// 제목 + 작은 버튼들 + 목록
	private JPanel listSection(JLabel title, JList<String> list, JButton... buttons) {
		JPanel section = new JPanel(new BorderLayout(0, 6));
		section.setOpaque(false);

		JPanel header = new JPanel(new BorderLayout());
		header.setOpaque(false);
		title.putClientProperty("FlatLaf.styleClass", "small");
		title.setBorder(new EmptyBorder(0, 4, 0, 0));
		header.add(title, BorderLayout.WEST);
		JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
		btns.setOpaque(false);
		for (JButton b : buttons) {
			b.putClientProperty("JButton.buttonType", "toolBarButton");
			b.putClientProperty("FlatLaf.styleClass", "small");
			b.setFocusable(false);
			btns.add(b);
		}
		header.add(btns, BorderLayout.EAST);
		section.add(header, BorderLayout.NORTH);

		list.setOpaque(false);
		list.setFixedCellHeight(34);
		JScrollPane sp = new JScrollPane(list);
		sp.setOpaque(false);
		sp.getViewport().setOpaque(false);
		sp.setBorder(BorderFactory.createEmptyBorder());
		section.add(sp, BorderLayout.CENTER);
		return section;
	}

	private JPanel buildChatPanel() {
		JPanel chat = new JPanel(new BorderLayout());

		// 위: 방 이름, 참여자 수, 나가기 버튼
		JPanel header = new JPanel(new BorderLayout());
		header.setBorder(new LineBorder(false, false, true, false, new Insets(12, 18, 12, 14)));
		JPanel titles = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		titles.setOpaque(false);
		roomTitleLabel.putClientProperty("FlatLaf.styleClass", "h3");
		roomCountLabel.setBorder(new EmptyBorder(0, 10, 0, 0));
		titles.add(roomTitleLabel);
		titles.add(roomCountLabel);
		header.add(titles, BorderLayout.CENTER);
		exitRoomBtn.setFocusable(false);
		viewModeBtn.putClientProperty("JButton.buttonType", "toolBarButton");
		viewModeBtn.setFocusable(false);
		saveChatBtn.putClientProperty("JButton.buttonType", "toolBarButton"); // [추가] 대화 저장 버튼
		saveChatBtn.setFocusable(false);
		saveChatBtn.setToolTipText("대화 내용을 txt 파일로 저장 (Ctrl+S)");
		JPanel headerBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
		headerBtns.setOpaque(false);
		JButton searchOpenBtn = new JButton("검색"); // [추가]
		searchOpenBtn.putClientProperty("JButton.buttonType", "toolBarButton");
		searchOpenBtn.setFocusable(false);
		searchOpenBtn.setToolTipText("대화 검색 (Ctrl+F)");
		searchOpenBtn.addActionListener(e -> openSearch());
		headerBtns.add(searchOpenBtn);
		headerBtns.add(saveChatBtn);
		headerBtns.add(viewModeBtn);
		headerBtns.add(exitRoomBtn);
		header.add(headerBtns, BorderLayout.EAST);
		// [추가] 헤더 아래에 검색창 (Ctrl+F로 열고 Esc로 닫음)
		JPanel north = new JPanel(new BorderLayout());
		north.add(header, BorderLayout.NORTH);
		north.add(buildSearchBar(), BorderLayout.SOUTH);
		chat.add(north, BorderLayout.NORTH);

		// 가운데: 채팅 내용
		chat.add(chatView, BorderLayout.CENTER);

		// 아래: 입력창 + 전송
		JPanel input = new JPanel(new BorderLayout(8, 0));
		input.setBorder(new LineBorder(true, false, false, false, new Insets(6, 16, 14, 16)));
		// [추가] 입력창 위에 "OO님이 입력 중..." (아무도 없을 때도 자리를 비워 둬서 화면이 흔들리지 않게)
		typingLabel.putClientProperty("FlatLaf.styleClass", "small");
		typingLabel.putClientProperty("FlatLaf.style", "foreground: $Label.disabledForeground");
		typingLabel.setBorder(new EmptyBorder(0, 4, 6, 0));
		input.add(typingLabel, BorderLayout.NORTH);
		msg_tf = new JTextField();
		msg_tf.putClientProperty("JTextField.showClearButton", true);
		msg_tf.setPreferredSize(new Dimension(100, 38));
		input.add(msg_tf, BorderLayout.CENTER);
		sendBtn.setPreferredSize(new Dimension(76, 38));
		// [추가] 전송 버튼 왼쪽에 사진 버튼
		imageBtn.setPreferredSize(new Dimension(64, 38));
		imageBtn.setToolTipText("사진 보내기 (png, jpg, gif, bmp / 5MB 이하)");
		imageBtn.setFocusable(false);
		// [추가] 사진 버튼 왼쪽에 이모지 버튼
		emojiBtn.setFont(ChatTheme.emojiFont(17f));
		emojiBtn.setPreferredSize(new Dimension(44, 38));
		emojiBtn.setToolTipText("이모지");
		emojiBtn.setFocusable(false);
		if (emojiBtn.getFont().canDisplayUpTo(emojiBtn.getText()) != -1) {
			emojiBtn.setText("^^"); // 이모지를 못 그리는 컴퓨터
		}
		JPanel leftBtns = new JPanel(new BorderLayout(6, 0));
		leftBtns.setOpaque(false);
		leftBtns.add(emojiBtn, BorderLayout.WEST);
		leftBtns.add(imageBtn, BorderLayout.CENTER);
		JPanel inputBtns = new JPanel(new BorderLayout(6, 0));
		inputBtns.setOpaque(false);
		inputBtns.add(leftBtns, BorderLayout.WEST);
		inputBtns.add(sendBtn, BorderLayout.CENTER);
		input.add(inputBtns, BorderLayout.EAST);
		chat.add(input, BorderLayout.SOUTH);
		return chat;
	}

	// [추가] 대화 검색창: [검색어][1/3][이전][다음][닫기]
	private JPanel buildSearchBar() {
		searchBar.setBorder(new LineBorder(false, false, true, false, new Insets(8, 18, 8, 14)));
		searchField.putClientProperty("JTextField.placeholderText", "대화 검색  (Enter: 다음, Shift+Enter: 이전, Esc: 닫기)");
		searchField.putClientProperty("JTextField.showClearButton", true);
		searchBar.add(searchField, BorderLayout.CENTER);
		JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		right.setOpaque(false);
		searchCountLabel.putClientProperty("FlatLaf.styleClass", "small");
		searchCountLabel.setBorder(new EmptyBorder(0, 4, 0, 6));
		right.add(searchCountLabel);
		for (JButton b : new JButton[] { searchPrevBtn, searchNextBtn, searchCloseBtn }) {
			b.putClientProperty("JButton.buttonType", "toolBarButton");
			b.setFocusable(false);
			right.add(b);
		}
		searchPrevBtn.setToolTipText("더 예전 결과 (Shift+Enter)");
		searchNextBtn.setToolTipText("더 최근 결과 (Enter)");
		searchBar.add(right, BorderLayout.EAST);
		searchBar.setVisible(false);
		return searchBar;
	}

	private JPanel buildMemberPanel() {
		JPanel panel = new SidebarPanel(new BorderLayout(0, 6));
		panel.setPreferredSize(new Dimension(170, 0));
		panel.setBorder(new LineBorder(false, true, false, false, new Insets(16, 10, 12, 10)));
		JLabel title = new JLabel("방 참여자");
		title.putClientProperty("FlatLaf.styleClass", "small");
		title.setBorder(new EmptyBorder(0, 4, 4, 0));
		panel.add(title, BorderLayout.NORTH);

		roomMemberJlist.setOpaque(false);
		roomMemberJlist.setFixedCellHeight(34);
		roomMemberJlist.setCellRenderer(new ItemRenderer(ItemRenderer.MEMBER));
		roomMemberJlist.setFocusable(false);
		JScrollPane sp = new JScrollPane(roomMemberJlist);
		sp.setOpaque(false);
		sp.getViewport().setOpaque(false);
		sp.setBorder(BorderFactory.createEmptyBorder());
		panel.add(sp, BorderLayout.CENTER);
		return panel;
	}

	// 이벤트 리스너 등록
	void addActionListeners() {
		loginBtn.addActionListener(this); // 로그인 버튼 리스너
		noteBtn.addActionListener(this); // 쪽지 버튼 리스너
		joinRoomBtn.addActionListener(this); // 채팅방 참여 버튼 리스너
		createRoomBtn.addActionListener(this); // 방 만들기 버튼 리스너
		sendBtn.addActionListener(this); // 전송 버튼 리스너
		exitRoomBtn.addActionListener(this); // 채팅방 탈퇴 버튼 리스너
		msg_tf.addKeyListener(this); // 메시지 입력 필드 키보드 리스너 (Enter 처리용)
		clientExitBtn.addActionListener(this); // 채팅 종료 버튼 리스너
		themeBtn.addActionListener(this); // [추가] 테마 전환
		viewModeBtn.addActionListener(this); // [추가] 말풍선 ↔ 목록형
		// [추가] 창이 다시 앞으로 오면, 그동안 온 메시지를 읽음 처리
		this.addWindowFocusListener(new WindowAdapter() {
			@Override
			public void windowGainedFocus(WindowEvent e) {
				sendReadIfActive();
				if (pendingMentions > 0) { // [추가] 창을 보면 멘션 표시 지움
					pendingMentions = 0;
					updateTitle();
				}
			}
		});
		// [추가] 입력 중 표시: 글자를 입력하면 "on", 3초 동안 입력이 없거나 전송/삭제하면 "off"
		typingStopTimer = new Timer(3000, e -> setTyping(false));
		typingStopTimer.setRepeats(false);
		msg_tf.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				onInputChanged();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				onInputChanged();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
			}
		});
		saveChatBtn.addActionListener(this); // [추가] 대화 저장
		imageBtn.addActionListener(this); // [추가] 사진 보내기
		// [추가] Ctrl+S = 대화 저장
		getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
				.put(KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK), "saveChat");
		getRootPane().getActionMap().put("saveChat", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				handleSaveChat();
			}
		});
		loginThemeBtn.addActionListener(this);
		setupFeatureListeners(); // [추가] 이모지, 접속 상태, 대화 검색, 멘션

		// [추가] 창 X 버튼 = 채팅종료 버튼과 똑같이 처리
		this.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				handleClientExitButtonClick();
			}
		});

		// [추가] 채팅방 목록에서 더블클릭하면 바로 참여
		roomJlist.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2 && myRoomID.isEmpty()) {
					handleJoinRoomButtonClick();
				}
			}
		});
	}

	// ===================== [추가] 이모지, 접속 상태, 대화 검색, 멘션 =====================

	private void setupFeatureListeners() {
		// --- 이모지 ---
		emojiBtn.addActionListener(e -> showEmojiPopup());

		// --- 접속 상태 ---
		statusBtn.addActionListener(e -> showStatusPopup());
		// 키보드나 마우스를 쓰면 "마지막 활동 시간"을 기록 (자동 자리비움 판단용)
		Toolkit.getDefaultToolkit().addAWTEventListener(e -> onUserActivity(),
				AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK
						| AWTEvent.MOUSE_WHEEL_EVENT_MASK);
		// 15초마다 확인해서, 오래 입력이 없으면 자리비움
		Timer idleTimer = new Timer(15000, e -> checkIdle());
		idleTimer.start();

		// --- 대화 검색 ---
		getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
				.put(KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK), "openSearch");
		getRootPane().getActionMap().put("openSearch", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				openSearch();
			}
		});
		searchField.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				runSearch();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				runSearch();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
			}
		});
		searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "searchNext");
		searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK),
				"searchPrev");
		searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "searchClose");
		searchField.getActionMap().put("searchNext", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				chatView.nextHit();
				updateSearchCount();
			}
		});
		searchField.getActionMap().put("searchPrev", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				chatView.previousHit();
				updateSearchCount();
			}
		});
		searchField.getActionMap().put("searchClose", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				closeSearch();
			}
		});
		searchPrevBtn.addActionListener(e -> {
			chatView.previousHit();
			updateSearchCount();
		});
		searchNextBtn.addActionListener(e -> {
			chatView.nextHit();
			updateSearchCount();
		});
		searchCloseBtn.addActionListener(e -> closeSearch());

		// --- 멘션 ---
		// 방 참여자 목록에서 더블클릭하면 입력창에 "@아이디 " 넣기
		roomMemberJlist.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2 && !myRoomID.isEmpty()) {
					int i = roomMemberJlist.locationToIndex(e.getPoint());
					if (i >= 0) {
						insertMention(roomMemberVC.get(i));
					}
				}
			}
		});
		// 입력창에서 "@지" 까지 쓰고 Tab을 누르면 방 참여자 아이디로 자동 완성
		msg_tf.setFocusTraversalKeysEnabled(false);
		msg_tf.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0), "completeMention");
		msg_tf.getActionMap().put("completeMention", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				completeMention();
			}
		});
	}

	// ---------- 이모지 ----------

	/** 이모지 버튼 위에 이모지 표를 띄움. 누르면 입력창 커서 위치에 들어감 */
	private void showEmojiPopup() {
		if (myRoomID.isEmpty()) {
			return;
		}
		Font emojiFont = ChatTheme.emojiFont(20f);
		Font chatFont = msg_tf.getFont();
		// 이 컴퓨터에서 그릴 수 있는 이모지만 보여줌 (못 그리면 네모로 깨지므로)
		List<String> usable = new ArrayList<>();
		for (String em : EMOJIS) {
			if (emojiFont.canDisplayUpTo(em) == -1 && chatFont.canDisplayUpTo(em) == -1) {
				usable.add(em);
			}
		}
		JPopupMenu popup = new JPopupMenu();
		JPanel panel = new JPanel(new BorderLayout(0, 6));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		if (!usable.isEmpty()) {
			panel.add(emojiGrid(usable, emojiFont, popup, 8), BorderLayout.CENTER);
		}
		// 글자 이모티콘은 어느 컴퓨터에서나 보임
		List<String> emoticons = new ArrayList<>();
		for (String em : EMOTICONS) {
			if (chatFont.canDisplayUpTo(em) == -1) {
				emoticons.add(em);
			}
		}
		JPanel south = new JPanel(new BorderLayout(0, 4));
		JLabel title = new JLabel("이모티콘");
		title.putClientProperty("FlatLaf.styleClass", "small");
		south.add(title, BorderLayout.NORTH);
		south.add(emojiGrid(emoticons, chatFont, popup, 4), BorderLayout.CENTER);
		panel.add(south, usable.isEmpty() ? BorderLayout.CENTER : BorderLayout.SOUTH);
		popup.add(panel);
		Dimension size = popup.getPreferredSize();
		popup.show(emojiBtn, emojiBtn.getWidth() - size.width, -size.height - 4); // 버튼 오른쪽 끝에 맞춰 위로
	}

	private JPanel emojiGrid(List<String> items, Font font, JPopupMenu popup, int columns) {
		JPanel grid = new JPanel(new GridLayout(0, columns, 2, 2));
		for (String em : items) {
			JButton b = new JButton(em);
			b.putClientProperty("JButton.buttonType", "toolBarButton");
			b.setFont(font);
			b.setFocusable(false);
			b.setMargin(new Insets(2, 4, 2, 4));
			b.addActionListener(e -> {
				msg_tf.replaceSelection(em);
				popup.setVisible(false);
				msg_tf.requestFocus();
			});
			grid.add(b);
		}
		return grid;
	}

	// ---------- 접속 상태 ----------

	/** 상태 버튼을 누르면 온라인 / 자리비움 / 다른 용무 중 메뉴 */
	private void showStatusPopup() {
		JPopupMenu menu = new JPopupMenu();
		for (String st : STATUSES) {
			JMenuItem item = new JMenuItem(AvatarIcon.statusName(st), new AvatarIcon.Dot(st));
			item.setFont(item.getFont().deriveFont(st.equals(myStatus) ? Font.BOLD : Font.PLAIN));
			item.addActionListener(e -> setMyStatus(st, false));
			menu.add(item);
		}
		menu.show(statusBtn, 0, statusBtn.getHeight());
	}

	/** 내 상태를 바꾸고 서버에 알림. auto가 true면 자동 자리비움 */
	private void setMyStatus(String st, boolean auto) {
		autoAway = auto;
		if (st.equals(myStatus)) {
			return;
		}
		myStatus = st;
		statusMap.put(clientID, st);
		updateStatusButton();
		refreshStatusViews();
		if (socketEstablished) {
			sendMsg("Status/" + st);
		}
	}

	private void updateStatusButton() {
		statusBtn.setText(AvatarIcon.statusName(myStatus) + " ▾");
		statusBtn.setIcon(new AvatarIcon.Dot(myStatus));
		if (!clientID.isEmpty()) {
			myNameLabel.setIcon(new AvatarIcon(clientID, 32, myStatus));
		}
	}

	/** 목록들의 상태 점 다시 그리기 */
	private void refreshStatusViews() {
		clientJlist.repaint();
		roomMemberJlist.repaint();
	}

	private String statusOf(String id) {
		String st = statusMap.get(id);
		return st == null ? "online" : st;
	}

	/** 키보드/마우스 입력이 있을 때마다 불림 (아주 자주 불리므로 가볍게) */
	private void onUserActivity() {
		lastActivity = System.currentTimeMillis();
		if (autoAway) { // 자동 자리비움 중이었다면 다시 온라인으로
			autoAway = false;
			SwingUtilities.invokeLater(() -> setMyStatus("online", false));
		}
	}

	/** 오래 입력이 없으면 자동으로 자리비움 (직접 고른 '다른 용무 중'은 그대로 둠) */
	private void checkIdle() {
		long idle = System.currentTimeMillis() - lastActivity;
		if (socketEstablished && "online".equals(myStatus) && idle >= AUTO_AWAY_MINUTES * 60_000L) {
			setMyStatus("away", true);
		}
	}

	// ---------- 대화 검색 ----------

	private void openSearch() {
		if (!isVisible()) {
			return;
		}
		searchBar.setVisible(true);
		searchBar.revalidate();
		searchField.requestFocusInWindow();
		searchField.selectAll();
		runSearch();
	}

	private void closeSearch() {
		searchBar.setVisible(false);
		searchBar.revalidate();
		chatView.clearSearch();
		searchCountLabel.setText("");
		msg_tf.requestFocusInWindow();
	}

	private void runSearch() {
		if (!searchBar.isVisible()) {
			return;
		}
		chatView.search(searchField.getText());
		updateSearchCount();
	}

	private void updateSearchCount() {
		String q = searchField.getText().trim();
		int n = chatView.getHitCount();
		if (q.isEmpty()) {
			searchCountLabel.setText("");
		} else if (n == 0) {
			searchCountLabel.setText("결과 없음");
		} else {
			searchCountLabel.setText(chatView.getHitPosition() + " / " + n);
		}
		searchPrevBtn.setEnabled(n > 1);
		searchNextBtn.setEnabled(n > 1);
	}

	// ---------- 멘션 ----------

	/** 입력창 커서 위치에 "@아이디 " 넣기 */
	private void insertMention(String id) {
		if (id.equals(clientID)) {
			return;
		}
		String text = msg_tf.getText();
		int caret = msg_tf.getCaretPosition();
		boolean needSpace = caret > 0 && !Character.isWhitespace(text.charAt(caret - 1));
		msg_tf.replaceSelection((needSpace ? " " : "") + "@" + id + " ");
		msg_tf.requestFocus();
	}

	/** "@지"까지 쓰고 Tab → 방 참여자 중 "지"로 시작하는 아이디로 완성 (여러 명이면 누를 때마다 다음 사람) */
	private void completeMention() {
		String text = msg_tf.getText();
		int caret = msg_tf.getCaretPosition();
		int at = text.lastIndexOf('@', caret - 1);
		if (at < 0 || (at > 0 && !Character.isWhitespace(text.charAt(at - 1)))) {
			return;
		}
		String typed = text.substring(at + 1, caret);
		if (typed.contains(" ")) {
			return;
		}
		List<String> candidates = new ArrayList<>();
		for (String id : roomMemberVC) {
			if (!id.equals(clientID)) {
				candidates.add(id);
			}
		}
		candidates.add(ChatView.MENTION_ALL);
		// 지금 쓴 글자가 이미 완성된 아이디라면 그 다음 후보로 (Tab 반복)
		String prefix = completionPrefix != null && candidates.contains(typed) && typed.startsWith(completionPrefix)
				? completionPrefix
				: typed;
		List<String> matches = new ArrayList<>();
		for (String id : candidates) {
			if (id.startsWith(prefix)) {
				matches.add(id);
			}
		}
		if (matches.isEmpty()) {
			return;
		}
		int idx = matches.indexOf(typed);
		String pick = matches.get((idx + 1) % matches.size());
		completionPrefix = prefix;
		msg_tf.select(at + 1, caret);
		msg_tf.replaceSelection(pick);
	}

	private String completionPrefix; // Tab 자동 완성 중 처음 쓴 글자

	/** 나를 멘션한 메시지가 왔을 때: 창을 안 보고 있으면 소리 + 작업표시줄 깜빡임 + 제목에 표시 */
	private void notifyMention(String sender) {
		if (isActive()) {
			return;
		}
		Toolkit.getDefaultToolkit().beep();
		pendingMentions++;
		updateTitle();
		try {
			if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.USER_ATTENTION_WINDOW)) {
				Taskbar.getTaskbar().requestWindowUserAttention(this);
			}
		} catch (RuntimeException e) {
			// 지원하지 않는 환경이면 무시
		}
	}

	/** 창 제목: "(@2) Java Chat - 아이디 | 방이름" */
	private void updateTitle() {
		String t = "Java Chat - " + clientID + (myRoomID.isEmpty() ? "" : " | " + myRoomID);
		setTitle(pendingMentions > 0 ? "(@" + pendingMentions + ") " + t : t);
	}

	// 서버 연결 시도
	public void connectToServer() {
		if (!socketEstablished) { // 이미 연결되지 않았을 경우에만 시도
			// [추가] 접속 전에 아이디 규칙부터 확인
			String id = clientID_tf.getText().trim();
			if (!id.matches(ID_RULE)) {
				showErrorMessage("아이디는 한글/영문/숫자/_/- 로 1~12자여야 합니다.", "아이디 오류");
				clientID_tf.requestFocus();
				return;
			}
			try {
				serverIP = serverIP_tf.getText().trim();
				serverPort = Integer.parseInt(serverPort_tf.getText().trim());
				socket = new Socket(serverIP, serverPort); // 서버에 소켓 연결 시도

				dis = new DataInputStream(socket.getInputStream()); // 입력 스트림 생성
				dos = new DataOutputStream(socket.getOutputStream()); // 출력 스트림 생성
				socketEstablished = true; // 연결 성공 플래그 설정

				sendMyClientID(); // 클라이언트 ID 서버로 전송
			} catch (NumberFormatException e) {
				JOptionPane.showMessageDialog(loginGUI, "잘못된 포트 번호입니다.", "오류", JOptionPane.ERROR_MESSAGE);
			} catch (IOException e) {
				JOptionPane.showMessageDialog(loginGUI, "서버에 연결할 수 없습니다. IP와 포트 번호를 확인하세요.", "연결 오류",
						JOptionPane.ERROR_MESSAGE);
			}
		}
	}

	// 클라이언트 ID 서버로 전송 및 중복 ID 처리
	void sendMyClientID() {
		clientID = clientID_tf.getText().trim();
		sendMsg(clientID); // ID를 서버로 전송

		try {
			String msg = dis.readUTF(); // 서버로부터 응답 메시지 수신
			if ("GoodClientID".equals(msg)) {
				InitializeAndRecvMsg(); // 메인 GUI 초기화 및 메시지 수신 스레드 시작
			} else {
				// [수정] 중복/규칙 위반이면 프로그램을 끄지 않고 다시 입력할 수 있게 함
				// 기존: System.exit(0)으로 프로그램이 바로 종료됨
				String reason = "DuplicateClientID".equals(msg) ? "이미 사용중인 ID입니다." : "사용할 수 없는 ID입니다.";
				JOptionPane.showMessageDialog(loginGUI, reason, "로그인 실패", JOptionPane.ERROR_MESSAGE);
				resetConnection();
				clientID_tf.selectAll();
				clientID_tf.requestFocus();
			}
		} catch (IOException e) {
			JOptionPane.showMessageDialog(loginGUI, "서버로부터 응답을 받는 중 오류가 발생했습니다.", "통신 오류", JOptionPane.ERROR_MESSAGE);
			resetConnection();
		}
	}

	// [추가] 로그인 실패 시 연결을 정리하고 다시 시도할 수 있는 상태로 되돌림
	private void resetConnection() {
		closeSocket();
		socketEstablished = false;
	}

	// 메인 GUI 표시 및 메시지 수신 스레드 시작
	void InitializeAndRecvMsg() {
		this.setVisible(true); // 메인 창 표시
		this.loginGUI.setVisible(false); // 로그인 창 숨김

		clientVC.add(clientID); // 접속자 목록에 본인 ID 추가
		refreshClientJList();
		setTitle("Java Chat - " + clientID); // 창 제목 설정
		myNameLabel.setText(clientID);
		myNameLabel.setIcon(new AvatarIcon(clientID, 32, myStatus)); // [수정] 상태 점 포함
		chatView.setMyId(clientID); // [추가] 멘션 확인용
		if (!"online".equals(myStatus)) { // [추가] 로그인 전에 상태를 골라 두었다면 서버에 알림
			sendMsg("Status/" + myStatus);
		}
		chatView.addSystem(clientID + "님, 환영합니다. 왼쪽에서 채팅방을 만들거나 참여해 보세요.");
		chatView.addSystem("팁: @아이디로 부르기(Tab 자동 완성) · Ctrl+F 대화 검색 · 😊 버튼으로 이모지");

		// 서버로부터 메시지를 계속 수신하는 별도 스레드 시작
		new Thread(new Runnable() {
			@Override
			public void run() {
				try {
					while (true) {
						final String msg = dis.readUTF(); // 메시지 수신 대기
						System.out.println("서버로부터 받은 메시지: " + msg);
						if (msg.startsWith("ImageMsg/")) {
							// [추가] 사진: 머리말 뒤에 [길이 + 바이트]가 이어서 옴
							// 이 스레드에서 바로 읽어야 다음 메시지와 섞이지 않음
							int length = dis.readInt();
							if (length <= 0 || length > MAX_IMAGE_BYTES) {
								throw new IOException("사진 크기가 잘못됨: " + length);
							}
							byte[] data = new byte[length];
							dis.readFully(data);
							final BufferedImage image = decodeImage(data); // 화면이 멈추지 않게 여기서 미리 변환
							SwingUtilities.invokeLater(() -> handleImageMsg(msg, image));
							continue;
						}
						// [수정] 화면 처리는 Swing 이벤트 스레드에 맡김
						// - 쪽지/알림창이 떠 있어도 수신 스레드가 멈추지 않음
						// - 채팅창 자동 스크롤이 정상 동작
						SwingUtilities.invokeLater(() -> {
							try {
								parseMsg(msg); // 수신한 메시지 파싱 및 처리
							} catch (RuntimeException e) {
								// [추가] 잘못된 메시지 하나 때문에 프로그램이 멈추지 않도록
								System.out.println("메시지 처리 오류(무시함): " + msg + " / " + e);
							}
						});
					}
				} catch (IOException e) {
					if (!closing) { // [수정] 스스로 종료하는 중이면 서버 종료 알림을 띄우지 않음
						SwingUtilities.invokeLater(() -> handleServerShutdown()); // 통신 오류 발생 시
					}
				}
			}
		}).start();
	}

	// 서버로 메시지 전송
	// [수정] synchronized: 사진을 보내는 중에 다른 메시지가 끼어들지 않도록 (sendImage와 같은 잠금)
	synchronized void sendMsg(String msg) {
		try {
			dos.writeUTF(msg); // 문자열 메시지 전송
		} catch (IOException e) {
			if (!closing) {
				// [수정] 잠금을 잡은 채로 알림창을 띄우지 않도록 나중에 표시
				SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "메시지 전송 중 오류가 발생했습니다.",
						"오류", JOptionPane.ERROR_MESSAGE));
			}
		}
	}

	// [추가] 사진 전송: 머리말(SendImage/방이름/파일이름) + 길이 + 바이트를 한 번에
	synchronized void sendImage(String header, byte[] data) {
		try {
			dos.writeUTF(header);
			dos.writeInt(data.length);
			dos.write(data);
			dos.flush();
		} catch (IOException e) {
			if (!closing) {
				SwingUtilities.invokeLater(() -> showErrorMessage("사진 전송 중 오류가 발생했습니다.", "오류"));
			}
		}
	}

	// [추가] 받은 바이트를 사진으로 변환 (사진이 아니거나 깨졌으면 null)
	private static BufferedImage decodeImage(byte[] data) {
		try {
			return ImageIO.read(new ByteArrayInputStream(data));
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	// [추가] 사진 메시지 표시: ImageMsg/번호/안읽은수/보낸ID/파일이름
	private void handleImageMsg(String header, BufferedImage image) {
		String[] p = header.split("/", 5);
		if (p.length < 5) {
			return;
		}
		int msgId = Integer.parseInt(p[1]);
		String sender = p[3];
		chatView.addImage(sender, p[4], image, sender.equals(clientID), msgId, Integer.parseInt(p[2]));
		typingUsers.remove(sender);
		updateTypingLabel();
		lastReceivedMsgId = Math.max(lastReceivedMsgId, msgId);
		sendReadIfActive();
	}

	// [추가] 사진 버튼: 파일을 고르면 전송
	private void handleImageButtonClick() {
		if (myRoomID.isEmpty()) {
			return;
		}
		JFileChooser chooser = new JFileChooser();
		chooser.setFileFilter(new FileNameExtensionFilter("사진 (png, jpg, gif, bmp)", "png", "jpg", "jpeg", "gif", "bmp"));
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
			sendImageFile(chooser.getSelectedFile());
		}
	}

	// [추가] 크기(5MB)와 사진 여부를 확인한 뒤, 별도 스레드에서 전송 (큰 사진도 화면이 멈추지 않게)
	void sendImageFile(File file) {
		if (file.length() > MAX_IMAGE_BYTES) {
			showErrorMessage("5MB 이하의 사진만 보낼 수 있습니다.", "사진 보내기");
			return;
		}
		byte[] data;
		try {
			data = Files.readAllBytes(file.toPath());
		} catch (IOException e) {
			showErrorMessage("파일을 읽을 수 없습니다: " + e.getMessage(), "사진 보내기");
			return;
		}
		if (decodeImage(data) == null) {
			showErrorMessage("사진 파일(png, jpg, gif, bmp)만 보낼 수 있습니다.", "사진 보내기");
			return;
		}
		String header = "SendImage/" + myRoomID + "/" + file.getName();
		new Thread(() -> sendImage(header, data)).start();
	}

	// [추가] "프로토콜/값1/값2" 를 최대 3조각으로 나눔 (값2 안의 '/'는 그대로 유지, 없는 값은 "")
	static String[] splitMsg(String str) {
		String[] parts = str.split("/", 3);
		String[] result = { "", "", "" };
		for (int i = 0; i < parts.length; i++) {
			result[i] = parts[i];
		}
		return result;
	}

	// 수신한 메시지 파싱 및 프로토콜 처리
	void parseMsg(String msg) {
		// [수정] StringTokenizer → splitMsg (메시지 안의 '/' 보존, 빈 값으로 인한 예외 방지)
		String[] parts = splitMsg(msg);
		String protocol = parts[0];
		String message = parts[1]; // 첫 번째 인자 (대부분 ID나 방 이름)
		String rest = parts[2]; // 두 번째 인자 (메시지 내용 등)

		// 프로토콜 종류에 따라 분기 처리
		switch (protocol) {
		case "NewClient":
		case "OldClient":
			addClientToList(message); // 새 클라이언트 또는 기존 클라이언트 목록 추가
			break;

		case "Note": // 쪽지 처리
			showMessageBox(rest, message + "님으로부터 쪽지"); // 쪽지 알림 창 표시
			break;

		case "NoteFail": // [추가] 쪽지 받는 사람이 없음
			showErrorMessage(message + "님은 접속 중이 아닙니다.", "쪽지 실패");
			break;

		case "Whisper": // [추가] 귓속말 받음
			chatView.addWhisper(message, clientID, rest, false);
			notifyMention(message); // [추가] 귓속말도 나에게 온 것이므로 알림
			break;

		case "Status": { // [추가] 접속 상태: Status/아이디/상태
			if ("online".equals(rest)) {
				statusMap.remove(message);
			} else {
				statusMap.put(message, rest);
			}
			if (message.equals(clientID)) { // 서버가 확인해 준 내 상태
				myStatus = rest;
				updateStatusButton();
			}
			refreshStatusViews();
			break;
		}

		case "WhisperSent": // [추가] 내가 보낸 귓속말 확인
			chatView.addWhisper(clientID, message, rest, true);
			break;

		case "WhisperFail": // [추가] 귓속말 대상 없음
			chatView.addSystem(message + "님에게 귓속말을 보낼 수 없습니다. (접속 중인 다른 사용자만 가능)");
			break;

		case "CreateRoom":
			handleCreateRoom(message); // 방 생성 성공 처리
			break;

		case "NewRoom":
		case "OldRoom": // 방 목록 업데이트
			handleAddRoomJlist(message); // 새 방 또는 기존 방 목록 추가
			break;

		case "CreateRoomFail": // 방 생성 실패 처리
			showErrorMessage("방 만들기 실패 (이미 있는 방 이름입니다)", "알림"); // 오류 메시지 표시
			break;

		case "JoinRoomMsg": // 방 참여/탈퇴 알림 메시지 처리
			appendSystemMessage(rest); // 채팅창에 메시지 추가
			break;

		case "JoinRoom":
			handleJoinRoom(message); // 방 참여 성공 처리
			break;

		case "JoinRoomFail": // [추가] 방이 그 사이 삭제된 경우 등
			showErrorMessage("채팅방에 참여할 수 없습니다.", "알림");
			break;

		case "ChatMsg": { // [추가] 번호가 붙은 채팅 메시지: ChatMsg/번호/안읽은수/보낸ID/내용
			String[] p = msg.split("/", 5);
			if (p.length < 5) {
				break;
			}
			int msgId = Integer.parseInt(p[1]);
			String sender = p[3];
			chatView.addChat(sender, p[4], sender.equals(clientID), msgId, Integer.parseInt(p[2]));
			if (!sender.equals(clientID) && ChatView.isMentioned(p[4], clientID)) {
				notifyMention(sender); // [추가] 나를 부르면 알림
			}
			typingUsers.remove(sender); // 메시지를 보냈으면 입력 중 표시 지움
			updateTypingLabel();
			lastReceivedMsgId = Math.max(lastReceivedMsgId, msgId);
			sendReadIfActive(); // 창을 보고 있으면 바로 읽음 처리
			break;
		}

		case "ImageFail": // [추가] 서버가 사진을 거절함
			showErrorMessage(message, "사진 보내기");
			break;

		case "ReadCount": // [추가] 안 읽은 사람 수 갱신: ReadCount/번호/남은수
			chatView.setUnread(Integer.parseInt(message), Integer.parseInt(rest));
			break;

		case "SendMsg": // 채팅 메시지 수신 처리
			chatView.addChat(message, rest, message.equals(clientID)); // 채팅창에 메시지 추가
			typingUsers.remove(message); // [추가] 메시지를 보냈으면 입력 중 표시 지움
			updateTypingLabel();
			break;

		case "RoomMembers": // [추가] 방 참여자 목록 갱신
			handleRoomMembers(message, rest);
			break;

		case "ClientJlistUpdate": // 클라이언트 목록 갱신 요청 처리
			refreshClientJList(); // 클라이언트 목록 디스플레이 갱신
			break;

		case "RoomJlistUpdate": // 방 목록 갱신 요청 처리
			System.out.println("채팅방 목록 갱신");
			refreshRoomJlist(); // 방 목록 디스플레이 갱신
			break;

		case "ClientExit":
			removeClientFromJlist(message); // 클라이언트 퇴장 처리 (목록에서 제거)
			break;

		case "ServerShutdown":
			handleServerShutdown(); // 서버 종료 알림 처리
			break;

		case "RoomOut":
			handleRoomOut(message); // 방 삭제 처리 (방 목록에서 제거)
			break;

		case "ExitRoomMsg": // 다른 클라이언트의 방 탈퇴 메시지 처리
			appendSystemMessage(rest); // 채팅창에 메시지 추가
			break;

		case "Typing": // [추가] 입력 중 표시: Typing/보낸ID/on|off
			if ("on".equals(rest)) {
				typingUsers.add(message);
			} else {
				typingUsers.remove(message);
			}
			updateTypingLabel();
			break;

		default:
			break; // 처리되지 않은 프로토콜 무시
		}
	}

	private void showMessageBox(String msg, String title) {
		JOptionPane.showMessageDialog(this, msg, title, JOptionPane.PLAIN_MESSAGE);// 메시지 박스 표시.
	}

	// 클라이언트 목록(Vector)에 ID 추가
	private void addClientToList(String clientID) {
		if (!clientVC.contains(clientID)) { // [추가] 중복 추가 방지
			clientVC.add(clientID);
		}
	}

	// 클라이언트 JList 화면 갱신
	private void refreshClientJList() {
		clientJlist.setListData(clientVC);
		clientCountLabel.setText("접속자 " + clientVC.size());
	}

	// 방 생성 성공 시 처리
	private void handleCreateRoom(String roomName) {
		enterRoomState(roomName);
		appendSystemMessage(clientID + "님이 " + myRoomID + " 방을 생성하고 가입했습니다."); // 채팅창에 알림 추가
	}

	// [추가] 방에 들어갔을 때 버튼/입력창 상태 변경 (방 만들기, 방 참여 공통)
	private void enterRoomState(String roomName) {
		myRoomID = roomName; // 현재 방 이름 설정
		typingUsers.clear(); // [추가] 방을 옮기면 입력 중 표시 초기화
		updateTypingLabel();
		lastReceivedMsgId = 0; // [추가] 메시지 번호는 방마다 따로 매겨짐
		lastReadSentId = 0;
		if (searchBar.isVisible()) { // [추가] 방을 옮기면 검색창 닫기
			closeSearch();
		}
		chatView.clear(); // 새 방에 들어가면 채팅창 비우기
		setRoomControls(true);
		updateTitle(); // [수정] 타이틀 업데이트 (멘션 표시 포함)
		updateRoomHeader();
		roomJlist.repaint(); // 현재 방 굵게 표시
		msg_tf.requestFocus();
	}

	// [추가] 방에 있을 때/없을 때 버튼과 입력창 상태
	private void setRoomControls(boolean inRoom) {
		joinRoomBtn.setEnabled(!inRoom && roomClientVC.size() > 0);
		createRoomBtn.setEnabled(!inRoom);
		exitRoomBtn.setVisible(inRoom);
		msg_tf.setEditable(inRoom);
		sendBtn.setEnabled(inRoom);
		imageBtn.setEnabled(inRoom); // [추가]
		emojiBtn.setEnabled(inRoom); // [추가]
		msg_tf.putClientProperty("JTextField.placeholderText",
				inRoom ? "메시지 입력  ·  귓속말: /w 아이디 내용  ·  멘션: @아이디 (Tab)" : "채팅방에 들어가면 메시지를 보낼 수 있어요");
		msg_tf.repaint();
	}

	// [추가] 채팅창 위쪽 방 이름 / 참여자 수 갱신
	private void updateRoomHeader() {
		if (myRoomID.isEmpty()) {
			roomTitleLabel.setText("채팅방에 참여하지 않음");
			roomCountLabel.setText("");
		} else {
			roomTitleLabel.setText("# " + myRoomID);
			roomCountLabel.setText(roomMemberVC.size() > 0 ? roomMemberVC.size() + "명" : "");
		}
	}

	// 방 목록(Vector)에 방 이름 추가 및 참여 버튼 활성화
	private void handleAddRoomJlist(String roomName) {
		if (myRoomID.equals("")) { // 현재 방에 참여하고 있지 않을 때
			joinRoomBtn.setEnabled(true); // 참여 버튼 활성화
		}
		if (!roomClientVC.contains(roomName)) { // [추가] 중복 추가 방지
			roomClientVC.add(roomName); // 방 이름 추가
		}
		refreshRoomJlist(); // 방 목록 화면 갱신
	}

	// 방 JList 화면 갱신
	private void refreshRoomJlist() {
		roomJlist.setListData(roomClientVC);
		roomListLabel.setText("채팅방 " + roomClientVC.size());
	}

	// 방 참여 성공 시 처리
	private void handleJoinRoom(String roomName) {
		enterRoomState(roomName);
		appendSystemMessage(clientID + "님이 " + myRoomID + " 방에 참여했습니다."); // 채팅창에 알림 추가
		// [수정] 성공 알림창 제거: 채팅창 안내로 충분하고, 매번 확인을 눌러야 해서 불편함
	}

	// [추가] 방 참여자 목록 갱신: RoomMembers/방이름/아이디1,아이디2,...
	private void handleRoomMembers(String roomName, String members) {
		if (!roomName.equals(myRoomID)) {
			return;
		}
		roomMemberVC.clear();
		if (!members.isEmpty()) {
			roomMemberVC.addAll(Arrays.asList(members.split(",")));
		}
		roomMemberJlist.setListData(roomMemberVC);
		updateRoomHeader();
	}

	// 클라이언트 목록(Vector)에서 ID 제거
	private void removeClientFromJlist(String clientID) {
		clientVC.remove(clientID);
		statusMap.remove(clientID); // [추가]
		typingUsers.remove(clientID); // [추가]
		updateTypingLabel();
	}

	// 서버 종료 시 처리
	private void handleServerShutdown() {
		if (closing) {
			return; // [추가] 서버 종료 알림과 연결 끊김이 겹쳐도 한 번만 처리
		}
		closing = true;
		closeSocket(); // 소켓 닫기 (안전하게 정리)
		clientVC.removeAllElements(); // 클라이언트 목록 초기화
		roomClientVC.removeAllElements(); // 방 목록 초기화
		JOptionPane.showMessageDialog(this, "서버가 종료되었습니다.", "서버 종료", JOptionPane.WARNING_MESSAGE);
		System.exit(0); // 애플리케이션 종료
	}

	// 서버에서 방이 삭제되었을 때 처리
	private void handleRoomOut(String roomName) {
		roomClientVC.remove(roomName); // 방 목록에서 지정된 방 제거
		refreshRoomJlist();
		if (roomClientVC.isEmpty()) {
			joinRoomBtn.setEnabled(false);// 방이 없을 때 참여 버튼 비활성화.
		}
	}

	private void showErrorMessage(String message, String title) {
		JOptionPane.showMessageDialog(this.isVisible() ? this : loginGUI, message, title, JOptionPane.ERROR_MESSAGE);
	}

	// [추가] 입장/퇴장 같은 안내 메시지 (서버가 붙이는 *** 장식은 떼고 표시)
	private void appendSystemMessage(String message) {
		chatView.addSystem(message.replace("*", "").trim());
	}

	// 액션 이벤트 처리 (버튼 클릭)
	@Override
	public void actionPerformed(ActionEvent e) {
		if (e.getSource() == loginBtn) {
			System.out.println("로그인 버튼 클릭됨");
			connectToServer(); // 서버 연결 시도
		} else if (e.getSource() == noteBtn) {
			System.out.println("쪽지 버튼 클릭됨");
			handleNoteSendButtonClick(); // 쪽지 보내기 처리
		} else if (e.getSource() == createRoomBtn) {
			handleCreateRoomButtonClick(); // 방 만들기 버튼 처리
		} else if (e.getSource() == joinRoomBtn) {
			handleJoinRoomButtonClick(); // 채팅방 참여 버튼 처리
		} else if (e.getSource() == sendBtn) {
			handleSendButtonClick(); // 메시지 전송 버튼 처리
		} else if (e.getSource() == clientExitBtn) {
			handleClientExitButtonClick(); // 채팅 종료 버튼 처리
		} else if (e.getSource() == exitRoomBtn) {
			System.out.println("채팅방 탈퇴 버튼 클릭됨");
			handleExitRoomButtonClick(); // 채팅방 탈퇴 버튼 처리
		} else if (e.getSource() == viewModeBtn) {
			boolean toBubble = !chatView.isBubbleMode(); // [추가] 말풍선 ↔ 목록형 전환
			chatView.setBubbleMode(toBubble);
			viewModeBtn.setText(toBubble ? "목록형으로 보기" : "말풍선으로 보기");
		} else if (e.getSource() == imageBtn) {
			handleImageButtonClick(); // [추가] 사진 보내기
		} else if (e.getSource() == saveChatBtn) {
			handleSaveChat(); // [추가] 대화 저장
		} else if (e.getSource() == themeBtn || e.getSource() == loginThemeBtn) {
			ChatTheme.toggle(); // [추가] 라이트 ↔ 다크 전환
			updateThemeButtonText();
		}
	}

	// [추가] 창을 보고 있을 때만 "여기까지 읽음"을 서버에 알림 (창이 뒤에 있으면 앞으로 올 때 알림)
	private void sendReadIfActive() {
		if (isActive() && !myRoomID.isEmpty() && lastReceivedMsgId > lastReadSentId) {
			lastReadSentId = lastReceivedMsgId;
			sendMsg("Read/" + myRoomID + "/" + lastReadSentId);
		}
	}

	// [추가] 입력창 내용이 바뀔 때마다 불림.
	// 글자를 선택해서 덮어쓰면 "지우기 → 넣기" 두 번 바뀌므로, 모았다가 마지막 상태만 확인
	// (중간의 빈 상태 때문에 "입력 끝 → 입력 중"이 불필요하게 오가지 않게)
	private void onInputChanged() {
		if (typingCheckQueued) {
			return;
		}
		typingCheckQueued = true;
		SwingUtilities.invokeLater(() -> {
			typingCheckQueued = false;
			checkTyping();
		});
	}

	// [추가] 글자가 있으면 "입력 중", 비면 "입력 끝". 귓속말(/w)을 쓰는 중에는 방 전체에 알리지 않음
	private void checkTyping() {
		if (myRoomID.isEmpty()) {
			return;
		}
		String text = msg_tf.getText();
		if (text.trim().isEmpty() || text.startsWith("/w")) {
			setTyping(false);
			return;
		}
		setTyping(true);
		typingStopTimer.restart(); // 입력할 때마다 3초 타이머를 다시 시작
	}

	// [추가] 상태가 바뀔 때만 서버에 알림 (글자마다 보내지 않음)
	private void setTyping(boolean on) {
		if (!on) {
			typingStopTimer.stop();
		}
		if (on == typingSent) {
			return;
		}
		typingSent = on;
		if (socketEstablished && !myRoomID.isEmpty()) {
			sendMsg("Typing/" + myRoomID + "/" + (on ? "on" : "off"));
		}
	}

	// [추가] "지수님이 입력 중...", "지수, 준호님이 입력 중...", "지수 외 2명이 입력 중..."
	private void updateTypingLabel() {
		String text;
		if (typingUsers.isEmpty()) {
			text = " ";
		} else {
			String[] ids = typingUsers.toArray(new String[0]);
			if (ids.length == 1) {
				text = ids[0] + "님이 입력 중...";
			} else if (ids.length == 2) {
				text = ids[0] + ", " + ids[1] + "님이 입력 중...";
			} else {
				text = ids[0] + " 외 " + (ids.length - 1) + "명이 입력 중...";
			}
		}
		typingLabel.setText(text);
	}

	// [추가] 대화 내용 저장: 저장할 위치를 고른 뒤 txt 파일로 저장
	private void handleSaveChat() {
		if (chatView.getPlainText().isEmpty()) {
			showErrorMessage("저장할 대화가 없습니다.", "알림");
			return;
		}
		JFileChooser chooser = new JFileChooser();
		String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"));
		String room = myRoomID.isEmpty() ? "" : myRoomID.replaceAll("[\\\\/:*?\"<>|]", "_") + "_";
		chooser.setSelectedFile(new File("채팅기록_" + room + now + ".txt"));
		if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return; // 취소
		}
		File file = chooser.getSelectedFile();
		if (!file.getName().toLowerCase().endsWith(".txt")) {
			file = new File(file.getPath() + ".txt");
		}
		try {
			saveChatTo(file);
			JOptionPane.showMessageDialog(this, "대화 내용을 저장했습니다.\n" + file.getAbsolutePath(), "저장 완료",
					JOptionPane.INFORMATION_MESSAGE);
		} catch (IOException e) {
			showErrorMessage("저장 중 오류가 발생했습니다: " + e.getMessage(), "오류");
		}
	}

	// [추가] 채팅 내용을 UTF-8 텍스트 파일로 저장 (메모장에서 한글이 깨지지 않게)
	void saveChatTo(File file) throws IOException {
		Files.write(file.toPath(), chatView.getPlainText().getBytes(StandardCharsets.UTF_8));
	}

	// [추가] 테마 버튼 글자: 지금이 라이트면 "다크 모드", 다크면 "라이트 모드"
	private void updateThemeButtonText() {
		String text = ChatTheme.isDark() ? "라이트 모드" : "다크 모드";
		themeBtn.setText(text);
		loginThemeBtn.setText(text);
	}

	// 쪽지 보내기 버튼 클릭 처리
	public void handleNoteSendButtonClick() {
		String dstClient = clientJlist.getSelectedValue(); // JList에서 선택된 클라이언트 ID
		if (dstClient == null) {
			showErrorMessage("쪽지를 보낼 대상을 접속자 목록에서 선택하세요.", "오류");
			return;
		}
		if (dstClient.equals(clientID)) {
			showErrorMessage("자기 자신에게는 쪽지를 보낼 수 없습니다.", "오류");
			return;
		}

		String note = JOptionPane.showInputDialog(this, dstClient + "님에게 보낼 쪽지:");
		if (note != null && !note.trim().isEmpty()) {
			sendMsg("Note/" + dstClient + "/" + note); // 서버로 쪽지 프로토콜 전송
			System.out.println("수신자: " + dstClient + " | 전송 노트: " + note);
		}
	}

	// 방 만들기 버튼 클릭 처리
	private void handleCreateRoomButtonClick() {
		System.out.println("방 만들기 버튼 클릭됨");

		String roomName = JOptionPane.showInputDialog(this, "채팅방 이름 입력:");
		if (roomName == null || roomName.trim().isEmpty()) {
			System.out.println("방 생성 취소 또는 이름 미입력");
			return;
		}
		roomName = roomName.trim();
		// [추가] 방 이름에 '/'가 들어가면 프로토콜이 깨지므로 막음
		if (roomName.contains("/") || roomName.length() > 20) {
			showErrorMessage("방 이름은 20자 이하, '/' 없이 입력하세요.", "오류");
			return;
		}
		sendMsg("CreateRoom/" + roomName); // 서버로 방 생성 요청 프로토콜 전송
	}

	// 채팅방 참여 버튼 클릭 처리
	private void handleJoinRoomButtonClick() {
		System.out.println("채팅방 참여 버튼 클릭됨");
		String roomName = roomJlist.getSelectedValue(); // JList에서 선택된 방 이름
		if (roomName != null) {
			sendMsg("JoinRoom/" + roomName); // 서버로 방 참여 요청 프로토콜 전송
		} else {
			showErrorMessage("참여할 채팅방을 선택해주세요.", "오류");
		}
	}

	// 메시지 전송 버튼 클릭 처리
	private void handleSendButtonClick() {
		if (!myRoomID.isEmpty()) { // 현재 방에 참여 중인지 확인
			sendChatMessage();
		} else {
			showErrorMessage("채팅방에 참여해야 메시지를 전송할 수 있습니다.", "오류");
		}
	}

	// [추가] 전송 버튼과 Enter 키가 같이 쓰는 전송 처리 (기존에는 같은 코드가 두 군데 있었음)
	private void sendChatMessage() {
		String message = msg_tf.getText().trim();
		if (message.isEmpty()) {
			return;
		}
		// [추가] 귓속말 명령: /w 아이디 내용
		if (message.startsWith("/w ") || message.equals("/w")) {
			String[] w = message.split("\\s+", 3);
			if (w.length < 3) {
				chatView.addSystem("귓속말 사용법: /w 아이디 내용");
				return; // 입력한 내용은 지우지 않음
			}
			sendMsg("Whisper/" + w[1] + "/" + w[2]);
		} else {
			sendMsg("SendMsg/" + myRoomID + "/" + message); // 서버로 메시지 전송 프로토콜 전송
		}
		msg_tf.setText(""); // 입력 필드 초기화
		msg_tf.requestFocus(); // 입력 필드에 포커스 재설정
	}

	// 채팅 종료 버튼 클릭 처리 (전체 종료)
	private void handleClientExitButtonClick() {
		closing = true; // [추가] 스스로 종료 중 표시
		if (socketEstablished) {
			if (!myRoomID.isEmpty()) { // 현재 참여 중인 방이 있다면
				sendMsg("ExitRoom/" + myRoomID); // 서버에 방 탈퇴 알림
			}
			sendMsg("ClientExit/Bye"); // 서버에 클라이언트 종료 알림
		}

		clientVC.removeAllElements(); // 클라이언트 목록 초기화
		roomClientVC.removeAllElements(); // 방 목록 초기화
		myRoomID = ""; // 현재 방 정보 초기화

		closeSocket(); // 소켓 연결 정리
		System.exit(0); // 애플리케이션 종료
	}

	// 소켓 및 스트림 안전하게 닫기
	private void closeSocket() {
		try {
			if (dos != null) {
				dos.close(); // 출력 스트림 닫기
			}
			if (dis != null) {
				dis.close(); // 입력 스트림 닫기
			}
			if (socket != null) {
				socket.close(); // 소켓 연결 닫기
			}
		} catch (IOException e) {
			e.printStackTrace(); // 닫는 중 발생한 예외 로그 출력
		}
	}

	// 채팅방 탈퇴 버튼 클릭 처리
	private void handleExitRoomButtonClick() {
		System.out.println("채팅방 탈퇴 버튼 클릭됨");

		setTyping(false); // [추가] 입력 중이었다면 먼저 "입력 끝"
		sendMsg("ExitRoom/" + myRoomID); // 서버로 방 탈퇴 요청 프로토콜 전송
		String leftRoom = myRoomID;
		typingUsers.clear(); // [추가]
		updateTypingLabel();

		myRoomID = ""; // 현재 방 정보 초기화
		roomMemberVC.clear(); // [추가] 방 참여자 목록 비우기
		roomMemberJlist.setListData(roomMemberVC);

		// GUI 상태 변경
		if (searchBar.isVisible()) { // [추가]
			closeSearch();
		}
		chatView.clear();
		chatView.addSystem(leftRoom + " 방에서 나왔습니다."); // [추가]
		setRoomControls(false);
		updateRoomHeader();
		roomJlist.repaint();

		updateTitle(); // [수정] 타이틀을 사용자 ID만으로 변경
	}

	public void keyPressed(KeyEvent e) {
	}

	// KeyListener 인터페이스 메서드 구현 (키가 떼어졌을 때)
	public void keyReleased(KeyEvent e) {
		// Enter 키가 눌렸을 때 메시지 전송 처리
		if (e.getKeyCode() == KeyEvent.VK_ENTER) {
			if (!myRoomID.isEmpty()) { // 방에 참여 중일 때만
				sendChatMessage();
			}
		}
	}

	public void keyTyped(KeyEvent e) {
	}

	// ===================== [추가] 디자인용 작은 클래스들 =====================

	/** 목록 한 줄 모양: 접속자/참여자는 프로필 원 + 아이디, 채팅방은 # 방이름 */
	private class ItemRenderer extends DefaultListCellRenderer {
		private static final long serialVersionUID = 1L;
		static final int USER = 0, ROOM = 1, MEMBER = 2;
		private final int mode;

		ItemRenderer(int mode) {
			this.mode = mode;
		}

		@Override
		public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
				boolean cellHasFocus) {
			super.getListCellRendererComponent(list, value, index, isSelected, false);
			String id = String.valueOf(value);
			setOpaque(isSelected);
			setBorder(new EmptyBorder(0, 8, 0, 8));
			setIconTextGap(10);
			if (!isSelected) {
				setForeground(ChatTheme.text());
			}
			Font f = list.getFont();
			if (mode == ROOM) {
				setIcon(null);
				setText("#  " + id);
				setFont(id.equals(myRoomID) ? f.deriveFont(Font.BOLD) : f);
			} else {
				String st = statusOf(id); // [추가] 접속 상태 점
				setIcon(new AvatarIcon(id, 24, st));
				String label = id.equals(clientID) ? id + "  (나)" : id;
				if (!"online".equals(st) && mode == USER) { // 오른쪽 참여자 목록은 좁아서 점으로만 표시
					label += "  · " + AvatarIcon.statusName(st);
				}
				setText(label);
				setFont(f);
				setToolTipText(id + " · " + AvatarIcon.statusName(st));
			}
			return this;
		}
	}

	/** 사이드바처럼 기본 배경보다 살짝 진한 패널 (테마가 바뀌면 색도 다시 계산) */
	private static class SidebarPanel extends JPanel {
		private static final long serialVersionUID = 1L;

		SidebarPanel(java.awt.LayoutManager layout) {
			super(layout);
		}

		@Override
		public void updateUI() {
			super.updateUI();
			setBackground(ChatTheme.sidebar());
		}
	}

	/** 강조색 버튼 (전송, 로그인) */
	private static class AccentButton extends JButton {
		private static final long serialVersionUID = 1L;

		AccentButton(String text) {
			super(text);
		}

		@Override
		public void updateUI() {
			super.updateUI();
			setBackground(ChatTheme.accent());
			setForeground(Color.WHITE);
		}
	}

	/** 지정한 쪽에만 얇은 구분선을 그리는 테두리 (테마 색을 따라감) */
	private static class LineBorder extends AbstractBorder {
		private static final long serialVersionUID = 1L;
		private final boolean top, left, bottom, right;
		private final Insets pad;

		LineBorder(boolean top, boolean left, boolean bottom, boolean right, Insets pad) {
			this.top = top;
			this.left = left;
			this.bottom = bottom;
			this.right = right;
			this.pad = pad;
		}

		@Override
		public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
			g.setColor(ChatTheme.line());
			if (top)
				g.fillRect(x, y, w, 1);
			if (left)
				g.fillRect(x, y, 1, h);
			if (bottom)
				g.fillRect(x, y + h - 1, w, 1);
			if (right)
				g.fillRect(x + w - 1, y, 1, h);
		}

		@Override
		public Insets getBorderInsets(Component c) {
			return new Insets(pad.top, pad.left, pad.bottom, pad.right);
		}
	}

	public static void main(String[] args) {
		ChatTheme.setup(); // [추가] FlatLaf 테마 적용 (창을 만들기 전에)
		SwingUtilities.invokeLater(Client2025::new); // [수정] Swing 창은 이벤트 스레드에서 생성
	}
}
