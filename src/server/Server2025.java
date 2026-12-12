package server;

import java.awt.*;
import java.awt.event.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class Server2025 extends JFrame implements ActionListener {
	private static final long serialVersionUID = 1L;
	private JPanel contentPane;
	private JTextField port_tf; // 포트 번호 입력 필드
	private JTextArea textArea = new JTextArea(); // 서버 로그 출력
	private JButton startBtn = new JButton("서버 실행"); // 서버 시작 버튼
	private JButton stopBtn = new JButton("서버 중지"); // 서버 중지 버튼

	// 소켓 생성 및 연결 부분
	private ServerSocket serverSocket; // 서버 소켓
	private int port = 12345; // 기본 포트 번호

	// 기타 변수 관리
	// [수정] Vector → CopyOnWriteArrayList
	// 여러 스레드가 동시에 목록을 돌면서(방송) 추가/삭제해도 ConcurrentModificationException이 나지 않음
	private List<ClientInfo> clientVC = new CopyOnWriteArrayList<ClientInfo>(); // 클라이언트 정보 저장
	private List<RoomInfo> roomVC = new CopyOnWriteArrayList<RoomInfo>(); // 방 정보 저장

	// [추가] 서버 중지 중인지 표시. 중지 중에는 퇴장 방송을 하지 않음
	private volatile boolean stopping = false;

	// [추가] 아이디 규칙: 한글/영문/숫자/_/- 만, 1~12자 ('/'나 ','가 들어가면 프로토콜이 깨지기 때문)
	public static final String ID_RULE = "^[가-힣A-Za-z0-9_-]{1,12}$";

	// [추가] 비속어 필터: 채팅, 귓속말, 쪽지에서 아래 단어를 *로 가림 (단어는 자유롭게 추가하면 됨)
	private static final String[] BAD_WORDS = { "시발", "씨발", "ㅅㅂ", "병신", "ㅂㅅ", "개새끼", "바보", "멍청이", "fuck", "shit" };

	// [추가] 사진 한 장의 최대 크기 (5MB)
	public static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;

	public Server2025() {
		initGUI(); // GUI 초기화 메서드 호출
		setupActionListeners(); // 버튼 리스너 설정
	}

	public void initGUI() {
		setTitle("Server Application"); // 프레임 제목 설정
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // 종료 시 프로그램 종료
		setBounds(30, 100, 321, 370); // 프레임 위치 및 크기 설정

		contentPane = new JPanel();
		contentPane.setBorder(new EmptyBorder(5, 5, 5, 5)); // 패널 테두리 설정
		setContentPane(contentPane);
		contentPane.setLayout(new BorderLayout()); // 레이아웃 변경

		JPanel topPanel = new JPanel();
		contentPane.add(topPanel, BorderLayout.NORTH); // 상단 패널 추가

		JLabel portNumberLabel = new JLabel("포트 번호");
		topPanel.add(portNumberLabel); // 포트 번호 레이블 추가

		port_tf = new JTextField();
		port_tf.setColumns(20);
		port_tf.setText(String.valueOf(port)); // [추가] 기본 포트 번호 미리 입력
		topPanel.add(port_tf); // 포트 번호 입력 필드 추가

		JPanel bottomPanel = new JPanel();
		contentPane.add(bottomPanel, BorderLayout.SOUTH); // 하단 패널 추가

		bottomPanel.add(startBtn); // 서버 시작 버튼 추가
		bottomPanel.add(stopBtn);
		stopBtn.setEnabled(false); // 처음 실행 시에는 중지 버튼 비활성화.

		JScrollPane scrollPane = new JScrollPane();
		contentPane.add(scrollPane, BorderLayout.CENTER);

		textArea.setEditable(false);
		scrollPane.setViewportView(textArea); // 로그 출력 영역 설정

		this.setVisible(true); // 화면 보이기
	}

	void setupActionListeners() {
		startBtn.addActionListener(this);
		stopBtn.addActionListener(this);
	}

	// [추가] 로그 출력은 항상 Swing 이벤트 스레드에서 처리하고, 맨 아래로 자동 스크롤
	private void appendLog(String msg) {
		SwingUtilities.invokeLater(() -> {
			textArea.append(msg + "\n");
			textArea.setCaretPosition(textArea.getDocument().getLength());
		});
	}

	// [추가] 비속어를 같은 길이의 *로 바꿈 (영어는 대소문자 구분 없이)
	// [추가] 파일 앞부분의 형식 표시로 사진인지 확인 (PNG, JPG, GIF, BMP)
	static boolean isImage(byte[] d) {
		if (d.length < 4) {
			return false;
		}
		boolean png = (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G';
		boolean jpg = (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF;
		boolean gif = d[0] == 'G' && d[1] == 'I' && d[2] == 'F' && d[3] == '8';
		boolean bmp = d[0] == 'B' && d[1] == 'M';
		return png || jpg || gif || bmp;
	}

	// [추가] 파일 이름에서 폴더 경로를 떼고 길이를 제한 (예: "../a/b.png" → "b.png")
	static String cleanFileName(String name) {
		String n = name.replace('\\', '/');
		n = n.substring(n.lastIndexOf('/') + 1).trim();
		if (n.isEmpty()) {
			n = "사진";
		}
		return n.length() > 40 ? n.substring(n.length() - 40) : n;
	}

	static String filterBadWords(String text) {
		String result = text;
		for (String word : BAD_WORDS) {
			StringBuilder stars = new StringBuilder();
			for (int i = 0; i < word.length(); i++) {
				stars.append('*');
			}
			result = Pattern.compile(Pattern.quote(word), Pattern.CASE_INSENSITIVE).matcher(result)
					.replaceAll(stars.toString());
		}
		return result;
	}

	@Override
	public void actionPerformed(ActionEvent e) {
		if (e.getSource() == startBtn) {
			startServer();
		} else if (e.getSource() == stopBtn) {
			stopServer();
		}
	}

	private void startServer() {
		try {
			port = Integer.parseInt(port_tf.getText().trim());
			serverSocket = new ServerSocket(port);
			stopping = false;
			appendLog("서버가 포트 " + port + "에서 시작되었습니다.");

			startBtn.setEnabled(false); // 서버 시작 후에는 시작 버튼 비활성화
			port_tf.setEditable(false); // 서버 실행 중에는 포트 번호 수정 불가
			stopBtn.setEnabled(true); // 서버 실행 후에는 중지 버튼 활성화

			// 클라이언트 접속을 기다리는 스레드 시작
			waitForClientConnection();
		} catch (NumberFormatException e) {
			appendLog("잘못된 포트 번호입니다.");
		} catch (IOException e) {
			appendLog("서버 시작 오류: " + e.getMessage());
		}
	}

	private void stopServer() {
		stopping = true;

		// 접속해 있는 모든 클라이언트에게 서버 종료 알림을 보낸 후 정리
		// [수정] CopyOnWriteArrayList는 반복 중 다른 스레드가 삭제해도 안전함 (기존: ConcurrentModificationException)
		for (ClientInfo c : clientVC) {
			c.sendMsg("ServerShutdown/Bye"); // 서버 종료 안내 메시지 전송
			c.closeStreams(); // 클라이언트의 입출력 스트림 및 소켓 정리
		}
		clientVC.clear();
		roomVC.clear(); // 모든 방 정보 삭제

		try {
			// 서버 소켓이 열려 있다면 닫기
			if (serverSocket != null && !serverSocket.isClosed()) {
				serverSocket.close(); // 서버 소켓 종료
			}
		} catch (IOException e) {
			appendLog("서버 소켓 종료 오류: " + e.getMessage());
		}
		appendLog("서버가 중지되었습니다.");

		// GUI 상태 원복
		startBtn.setEnabled(true); // 다시 서버 시작할 수 있도록 활성화
		port_tf.setEditable(true); // 포트 번호 다시 수정 가능
		stopBtn.setEnabled(false); // 서버가 꺼졌으므로 중지 버튼 비활성화
	}

	private void waitForClientConnection() {
		// 클라이언트 접속을 기다리는 별도 스레드 생성
		new Thread(new Runnable() {
			@Override
			public void run() {
				try {
					// 서버 소켓이 닫히지 않은 동안 계속 접속 대기
					while (!serverSocket.isClosed()) {
						appendLog("클라이언트 Socket 접속 대기중");
						// 클라이언트 접속을 기다렸다가, 접속하면 소켓 반환
						Socket clientSocket = serverSocket.accept();
						appendLog("클라이언트 Socket 접속 완료");

						// 새 클라이언트 정보를 관리할 스레드 생성 및 시작
						// [수정] 아이디 확인은 이제 각 클라이언트 스레드 안에서 함 (접속 대기 스레드가 멈추지 않도록)
						ClientInfo client = new ClientInfo(clientSocket);
						client.start();
					}
				} catch (IOException e) {
					// 서버 소켓이 닫히지 않은 상태에서만 오류 메시지 출력
					if (!serverSocket.isClosed()) {
						appendLog("클라이언트 연결 수락 중 오류 발생: " + e.getMessage());
					}
				}
			}
		}).start();
	}

	// [추가] "프로토콜/값1/값2" 를 최대 3조각으로 나눔.
	// 마지막 값(메시지 내용)에 '/'가 들어 있어도 잘리지 않고, 값이 없으면 빈 문자열("")이 됨
	static String[] splitMsg(String str) {
		String[] parts = str.split("/", 3);
		String[] result = { "", "", "" };
		for (int i = 0; i < parts.length; i++) {
			result[i] = parts[i];
		}
		return result;
	}

	class ClientInfo extends Thread {
		private DataInputStream dis;
		private DataOutputStream dos;
		private Socket clientSocket;
		private String clientID = "";
		private String roomID = ""; // 현재 클라이언트가 들어가 있는 채팅방 ID
		private boolean exited = false; // [추가] 퇴장 처리가 두 번 실행되지 않도록
		private volatile String status = "online"; // [추가] 접속 상태: online(온라인) / away(자리비움) / busy(다른 용무 중)

		public ClientInfo(Socket socket) {
			try {
				this.clientSocket = socket;
				dis = new DataInputStream(clientSocket.getInputStream());
				dos = new DataOutputStream(clientSocket.getOutputStream());
			} catch (IOException e) {
				appendLog("통신 오류 발생: " + e.getMessage());
			}
		}

		public void run() {
			if (dis == null) {
				return;
			}
			// [수정] 아이디 등록에 실패하면(중복/규칙 위반) 퇴장 처리 없이 바로 끝냄
			// 기존: 중복 아이디 연결도 퇴장 처리를 해서, 같은 아이디의 기존 사용자가 목록에서 사라짐
			if (!initNewClient()) {
				return;
			}
			try {
				String msg = "";
				while (true) {
					msg = dis.readUTF();
					try {
						parseMsg(msg); // 수신한 메시지를 프로토콜에 따라 해석/처리
					} catch (RuntimeException e) {
						// [추가] 메시지 하나가 잘못되어도 이 클라이언트 스레드가 죽지 않도록 함
						appendLog(clientID + " 메시지 처리 오류(무시함): " + msg + " / " + e);
					}
				}
			} catch (IOException e) {
				handleClientExitProtocol();
			}
		}

		// [수정] 등록 성공 여부를 반환
		private boolean initNewClient() {
			try {
				String requestID = dis.readUTF();

				// [추가] 아이디 규칙 검사 (빈 아이디, '/' 포함 등)
				if (!requestID.matches(ID_RULE)) {
					sendMsg("InvalidClientID");
					appendLog("규칙에 맞지 않는 아이디로 접속 시도: [" + requestID + "]");
					closeStreams();
					return false;
				}

				// [수정] 중복 검사와 목록 추가를 한 번에(동기화) 처리해서, 동시에 같은 아이디가 들어와도 하나만 통과
				synchronized (clientVC) {
					for (ClientInfo c : clientVC) {
						if (c.clientID.equals(requestID)) {
							// ID가 중복인 경우 클라이언트에게 알리고 연결 종료
							sendMsg("DuplicateClientID");
							appendLog("중복 아이디로 접속 시도: " + requestID);
							closeStreams();
							return false;
						}
					}

					clientID = requestID;
					sendMsg("GoodClientID");
					appendLog("new Client: " + clientID);

					// 새 클라이언트에게 기존 클라이언트 목록 전송
					for (ClientInfo c : clientVC) {
						sendMsg("OldClient/" + c.clientID);
					}
					// [추가] 기존 접속자 중 '온라인'이 아닌 사람의 상태도 알려줌 (온라인은 기본값이라 생략)
					for (ClientInfo c : clientVC) {
						if (!"online".equals(c.status)) {
							sendMsg("Status/" + c.clientID + "/" + c.status);
						}
					}

					// 기존 클라이언트들에게 새 클라이언트 접속을 방송
					broadCast("NewClient/" + clientID);

					// 새 클라이언트에게 기존 방 목록 전송
					for (RoomInfo r : roomVC) {
						sendMsg("OldRoom/" + r.roomID);
					}

					// 방 목록 JList 갱신 요청 메시지 전송
					sendMsg("RoomJlistUpdate/Update");
					// 접속 중인 클라이언트 목록에 자신 추가
					clientVC.add(this);
				}
				// 전체 클라이언트 목록 갱신 방송
				broadCast("ClientJlistUpdate/Update");
				return true;
			} catch (IOException e) {
				appendLog("통신 중 오류 발생: " + e.getMessage());
				closeStreams();
				return false;
			}
		}

		// [추가] 사진 보내기: 머리말(글자) + 길이 + 바이트를 한 번에
		// sendMsg와 같은 잠금(synchronized)을 써서 사진 중간에 다른 메시지가 끼어들지 않도록 함
		synchronized void sendImage(String header, byte[] data) {
			if (clientSocket == null || clientSocket.isClosed()) {
				return;
			}
			try {
				dos.writeUTF(header);
				dos.writeInt(data.length);
				dos.write(data);
				dos.flush();
			} catch (IOException e) {
				appendLog("사진 전송 오류(" + clientID + "): " + e.getMessage());
			}
		}

		// [수정] synchronized: 여러 스레드가 동시에 같은 사람에게 보내도 메시지가 섞이지 않도록
		synchronized void sendMsg(String msg) {
			// 현재 클라이언트에게 문자열 메시지 전송
			if (clientSocket == null || clientSocket.isClosed()) {
				return; // [추가] 이미 닫힌 연결에는 보내지 않음
			}
			try {
				dos.writeUTF(msg);
			} catch (IOException e) {
				appendLog("메시지 전송 오류(" + clientID + "): " + e.getMessage());
			}
		}

		// [수정] throws IOException: 사진은 메시지 뒤에 이어지는 바이트를 여기서 읽어야 하기 때문
		public void parseMsg(String str) throws IOException {
			// [수정] StringTokenizer → splitMsg (메시지 안의 '/' 보존, 빈 값으로 인한 예외 방지)
			String[] parts = splitMsg(str);
			String protocol = parts[0];
			String message = parts[1]; // 첫 번째 인자
			String rest = parts[2]; // 두 번째 인자 (메시지 내용 등)

			// 클라이언트로부터 받은 메시지를 서버 로그에 출력
			// [추가] 자주 오는 '입력 중', '읽음' 알림은 로그에 남기지 않음 (로그가 너무 길어짐)
			if (!protocol.equals("Typing") && !protocol.equals("Read")) {
				appendLog(clientID + " 사용자로부터 수신한 메시지: " + str);
				System.out.println(clientID + " 사용자로부터 수신한 메시지: " + str);
			}

			// 프로토콜 종류에 따라 분기 처리
			switch (protocol) {
			case "Note":
				handleNoteProtocol(message, rest);
				break;
			case "Whisper": // [추가] 귓속말
				handleWhisperProtocol(message, rest);
				break;
			case "CreateRoom":
				handleCreateRoomProtocol(message);
				break;
			case "JoinRoom":
				handleJoinRoomProtocol(message);
				break;
			case "SendMsg":
				handleSendMsgProtocol(message, rest);
				break;
			case "ClientExit":
				handleClientExitProtocol();
				break;
			case "ExitRoom":
				handleExitRoomProtocol(message);
				break;
			case "Typing": // [추가] 입력 중 표시
				handleTypingProtocol(message, rest);
				break;
			case "Read": // [추가] 읽음 표시
				handleReadProtocol(message, rest);
				break;
			case "SendImage": // [추가] 사진 전송
				handleSendImageProtocol(message, rest);
				break;
			case "Status": // [추가] 접속 상태 변경
				handleStatusProtocol(message);
				break;
			default:
				log("알 수 없는 프로토콜: " + protocol);
				break;
			}
		}

		// [추가] 아이디로 접속 중인 클라이언트 찾기
		private ClientInfo findClient(String id) {
			for (ClientInfo c : clientVC) {
				if (c.clientID.equals(id)) {
					return c;
				}
			}
			return null;
		}

		// [추가] 방 이름으로 방 찾기
		private RoomInfo findRoom(String id) {
			for (RoomInfo r : roomVC) {
				if (r.roomID.equals(id)) {
					return r;
				}
			}
			return null;
		}

		// [추가] 비속어 필터를 거친 내용을 돌려주고, 가린 경우 서버 로그에 남김
		private String censor(String text) {
			String filtered = filterBadWords(text);
			if (!filtered.equals(text)) {
				appendLog("[필터] " + clientID + "님의 메시지에서 비속어를 가렸습니다.");
			}
			return filtered;
		}

		private void handleNoteProtocol(String receiverID, String note) {
			// Note/받는사람ID/쪽지내용 형식의 프로토콜 처리
			if (note.isEmpty()) {
				return; // [추가] 내용이 없으면 무시
			}
			note = censor(note); // [추가] 비속어 필터
			ClientInfo c = findClient(receiverID);
			if (c != null) {
				c.sendMsg("Note/" + clientID + "/" + note); // Note/보낸사람ID/쪽지내용
			} else {
				sendMsg("NoteFail/" + receiverID); // [추가] 받는 사람이 없으면 알려줌
			}
		}

		// [추가] 귓속말: Whisper/받는사람ID/내용
		// 받는 사람 → Whisper/보낸사람ID/내용, 보낸 사람 → WhisperSent/받는사람ID/내용
		private void handleWhisperProtocol(String receiverID, String text) {
			if (text.isEmpty()) {
				return;
			}
			text = censor(text); // [추가] 비속어 필터
			ClientInfo c = findClient(receiverID);
			if (c == null || receiverID.equals(clientID)) {
				sendMsg("WhisperFail/" + receiverID);
				return;
			}
			c.sendMsg("Whisper/" + clientID + "/" + text);
			sendMsg("WhisperSent/" + receiverID + "/" + text);
		}

		private void handleCreateRoomProtocol(String roomID) {
			// 방 생성 요청 처리: CreateRoom/방이름
			// [추가] 이미 다른 방에 있거나, 방 이름이 비어 있으면 실패
			if (!this.roomID.isEmpty() || roomID.trim().isEmpty() || roomID.length() > 20) {
				sendMsg("CreateRoomFail/OK");
				return;
			}
			RoomInfo r;
			synchronized (roomVC) { // [추가] 같은 이름의 방이 동시에 두 개 생기지 않도록
				if (findRoom(roomID) != null) {
					// 이미 존재하면 방 생성 실패 메시지 전송
					sendMsg("CreateRoomFail/OK");
					return;
				}
				r = new RoomInfo(roomID, this);
				roomVC.add(r);
			}
			this.roomID = roomID; // 현재 클라이언트의 방 ID 설정
			sendMsg("CreateRoom/" + roomID); // 자기 자신에게 방 생성 성공 알림
			broadCast("NewRoom/" + roomID); // 전체에게 새 방 생성 알림
			broadCast("RoomJlistUpdate/Update"); // 방 목록 갱신 요청 방송
			r.broadcastMembers(); // [추가] 방 참여자 목록 전송
		}

		private void handleJoinRoomProtocol(String roomID) {
			// 방 참여 요청 처리: JoinRoom/방이름
			RoomInfo r = findRoom(roomID);
			// [추가] 방이 없거나(그 사이 삭제됨) 이미 방에 있으면 실패를 알려줌
			if (r == null || !this.roomID.isEmpty()) {
				sendMsg("JoinRoomFail/" + roomID);
				return;
			}
			// 해당 방에 입장 메시지를 방 안의 모든 사람에게 방송
			r.broadcastRoomMsg("JoinRoomMsg/가입/***" + clientID + "님이 입장하셨습니다.********");
			// 방의 클라이언트 목록에 자신 추가
			r.RoomClientVC.add(this);
			this.roomID = roomID; // 현재 클라이언트의 방 ID 설정

			sendMsg("JoinRoom/" + roomID); // 자신에게 방 참여 완료 메시지 전송
			r.broadcastMembers(); // [추가] 방 참여자 목록 갱신
		}

		private void handleSendMsgProtocol(String roomID, String sendMsg) {
			// 방 내부 채팅 메시지 처리: SendMsg/방이름/메시지내용
			if (sendMsg.isEmpty()) {
				return; // [추가] 빈 메시지 무시 (기존: 여기서 예외가 나서 스레드가 죽음)
			}
			sendMsg = censor(sendMsg); // [추가] 비속어 필터
			RoomInfo r = findRoom(roomID);
			// [추가] 내가 실제로 들어가 있는 방에만 보낼 수 있음
			if (r != null && r.RoomClientVC.contains(this)) {
				// 해당 방에 있는 모든 클라이언트에게 메시지 방송
				// [수정] 읽음 표시를 위해 메시지 번호와 안 읽은 사람 수를 붙여서 보냄
				// 기존: SendMsg/보낸ID/내용 → ChatMsg/번호/안읽은수/보낸ID/내용
				int[] info = r.newMessage(this);
				r.broadcastRoomMsg("ChatMsg/" + info[0] + "/" + info[1] + "/" + clientID + "/" + sendMsg);
			}
		}

		// [추가] 사진 전송: SendImage/방이름/파일이름 다음에 [길이(int) + 사진 바이트]가 이어서 옴
		// writeUTF는 한 번에 64KB까지만 보낼 수 있어서, 사진은 글자 메시지 뒤에 바이트로 따로 보냄
		// → 방 참여자에게 ImageMsg/번호/안읽은수/보낸ID/파일이름 + [길이 + 바이트]
		private void handleSendImageProtocol(String roomID, String fileName) throws IOException {
			int length = dis.readInt();
			if (length <= 0 || length > MAX_IMAGE_BYTES) {
				// 약속과 다른 크기가 오면 뒤에 오는 데이터를 믿을 수 없으므로 연결을 끊음
				throw new IOException("사진 크기가 잘못됨: " + length);
			}
			byte[] data = new byte[length];
			dis.readFully(data); // 방 확인보다 먼저 읽어야 다음 메시지와 섞이지 않음

			RoomInfo r = findRoom(roomID);
			if (r == null || !r.RoomClientVC.contains(this)) {
				return;
			}
			if (!isImage(data)) {
				sendMsg("ImageFail/사진 파일(png, jpg, gif, bmp)만 보낼 수 있습니다.");
				return;
			}
			String name = cleanFileName(fileName);
			appendLog(clientID + "님이 사진을 보냄: " + name + " (" + (length / 1024) + "KB)");
			int[] info = r.newMessage(this); // 사진도 메시지 번호를 받아 읽음 표시가 붙음
			String header = "ImageMsg/" + info[0] + "/" + info[1] + "/" + clientID + "/" + name;
			for (ClientInfo c : r.RoomClientVC) {
				c.sendImage(header, data);
			}
		}

		// [추가] 읽음 처리: Read/방이름/번호 = "그 번호의 메시지까지 다 읽었음"
		// → 안 읽은 사람 수가 바뀐 메시지마다 방 전체에 ReadCount/번호/남은수
		private void handleReadProtocol(String roomID, String upTo) {
			RoomInfo r = findRoom(roomID);
			if (r == null || !r.RoomClientVC.contains(this)) {
				return;
			}
			int lastRead;
			try {
				lastRead = Integer.parseInt(upTo);
			} catch (NumberFormatException e) {
				return; // 숫자가 아니면 무시
			}
			r.broadcastReadCounts(r.markRead(this, lastRead));
		}

		// [추가] 접속 상태 변경: Status/상태 (online, away, busy 중 하나)
		// → 전체 접속자(본인 포함)에게 Status/아이디/상태
		private void handleStatusProtocol(String newStatus) {
			if (!newStatus.equals("online") && !newStatus.equals("away") && !newStatus.equals("busy")) {
				return; // 정해진 값이 아니면 무시
			}
			if (newStatus.equals(status)) {
				return; // 바뀐 게 없으면 방송하지 않음
			}
			status = newStatus;
			broadCast("Status/" + clientID + "/" + status);
		}

		// [추가] 입력 중 표시: Typing/방이름/on|off
		// → 같은 방의 다른 사람에게만 Typing/보낸ID/on|off 전달 (본인과 다른 방 사람에게는 보내지 않음)
		private void handleTypingProtocol(String roomID, String state) {
			RoomInfo r = findRoom(roomID);
			if (r == null || !r.RoomClientVC.contains(this)) {
				return;
			}
			r.broadcastTyping(this, "on".equals(state));
		}

		// 클라이언트 종료 처리
		private void handleClientExitProtocol() {
			synchronized (this) { // [추가] 종료 요청과 연결 끊김이 겹쳐도 한 번만 처리
				if (exited) {
					return;
				}
				exited = true;
			}

			// 접속자 목록에서 먼저 빼야, 이후 방송이 이미 끊긴 자신에게 가지 않음
			clientVC.remove(this);

			if (!stopping) {
				// [추가] 방에 있던 상태로 나갔다면(창 X 버튼 등) 방에서도 빼줌
				// 기존: 방 멤버 목록에 남아서 빈 방이 지워지지 않음
				if (!roomID.isEmpty()) {
					handleExitRoomProtocol(roomID);
				}
			}

			closeStreams();

			if (!stopping) {
				broadCast("ClientExit/" + clientID);
				broadCast("ClientJlistUpdate/Update");
			}
		}

		private void handleExitRoomProtocol(String roomID) {
			// 방 나가기 요청 처리: ExitRoom/방이름
			RoomInfo r = findRoom(roomID);
			if (r == null || !r.RoomClientVC.contains(this)) {
				return; // [추가] 들어가 있지 않은 방이면 무시
			}
			this.roomID = ""; // 현재 사용자의 방 ID 초기화
			log(clientID + " 사용자가 " + roomID + " 방에서 나감");

			// 방의 클라이언트 목록에서 현재 사용자 제거
			r.RoomClientVC.remove(this);
			// [추가] 입력하던 중에 나가도 '입력 중' 표시가 남지 않도록
			r.broadcastTyping(this, false);
			// [추가] 나간 사람은 더 이상 읽을 수 없으므로 안 읽은 사람 수에서 뺌
			r.broadcastReadCounts(r.markRead(this, Integer.MAX_VALUE));
			// 방 안의 남은 클라이언트에게 퇴장 메시지 방송
			r.broadcastRoomMsg("ExitRoomMsg/탈퇴/***" + clientID + "님이 채팅방에서 나갔습니다.********");

			// 방에 남은 사람이 없으면 방 삭제
			if (r.RoomClientVC.isEmpty()) {
				roomVC.remove(r); // 방 목록에서 제거
				broadCast("RoomOut/" + roomID); // 방 삭제 알림
				broadCast("RoomJlistUpdate/Update"); // 방 목록 갱신 방송
			} else {
				r.broadcastMembers(); // [추가] 남은 사람들에게 참여자 목록 갱신
			}
		}

		private void broadCast(String str) {
			// 전체 접속 클라이언트에게 같은 메시지 방송
			for (ClientInfo c : clientVC) {
				c.sendMsg(str);
			}
		}

		private void log(String message) {
			System.out.println(clientID + ": " + message);
		}

		// [수정] 닫는 중 오류는 내부에서 처리 (호출하는 쪽에서 try/catch 불필요)
		public void closeStreams() {
			try {
				if (dos != null) {
					dos.close();
				}
			} catch (IOException e) {
				// 이미 닫힌 경우 무시
			}
			try {
				if (dis != null) {
					dis.close();
				}
			} catch (IOException e) {
				// 이미 닫힌 경우 무시
			}
			try {
				if (clientSocket != null && !clientSocket.isClosed()) {
					clientSocket.close();
					appendLog((clientID.isEmpty() ? "(미등록)" : clientID) + " Client Socket 종료.");
				}
			} catch (IOException e) {
				// 이미 닫힌 경우 무시
			}
		}
	}

	class RoomInfo {

		private String roomID; // 방 이름(방 ID)
		private List<ClientInfo> RoomClientVC; // 이 방에 참여 중인 클라이언트 목록

		// [추가] 읽음 표시: 방마다 메시지 번호를 매기고, 번호별로 아직 안 읽은 사람을 기억
		private int nextMsgId = 1;
		private final LinkedHashMap<Integer, Set<ClientInfo>> unreadMap = new LinkedHashMap<Integer, Set<ClientInfo>>();
		private static final int MAX_TRACKED = 300; // 최근 300개 메시지까지만 기억 (메모리 절약)

		public RoomInfo(String roomID, ClientInfo c) {
			this.roomID = roomID; // 방 이름 설정
			this.RoomClientVC = new CopyOnWriteArrayList<ClientInfo>(); // [수정] 스레드 안전한 목록
			this.RoomClientVC.add(c); // 방을 만든 클라이언트를 첫 멤버로 추가
		}

		public void broadcastRoomMsg(String message) {
			// 이 방에 속한 모든 클라이언트에게 메시지 방송
			for (ClientInfo c : RoomClientVC) {
				c.sendMsg(message);
			}
		}

		// [추가] 새 메시지 번호를 만들고, 보낸 사람을 뺀 지금 참여자 전원을 "안 읽음"으로 기록
		// 돌려주는 값: {메시지 번호, 안 읽은 사람 수}
		synchronized int[] newMessage(ClientInfo sender) {
			int id = nextMsgId++;
			Set<ClientInfo> unread = new HashSet<ClientInfo>(RoomClientVC);
			unread.remove(sender);
			unreadMap.put(id, unread);
			if (unreadMap.size() > MAX_TRACKED) {
				unreadMap.remove(unreadMap.keySet().iterator().next()); // 가장 오래된 것 삭제
			}
			return new int[] { id, unread.size() };
		}

		// [추가] who가 lastRead번 메시지까지 읽음 → 안 읽은 사람 수가 바뀐 메시지만 {번호 → 남은 수}로 돌려줌
		synchronized Map<Integer, Integer> markRead(ClientInfo who, int lastRead) {
			Map<Integer, Integer> changed = new LinkedHashMap<Integer, Integer>();
			for (Map.Entry<Integer, Set<ClientInfo>> e : unreadMap.entrySet()) {
				if (e.getKey() <= lastRead && e.getValue().remove(who)) {
					changed.put(e.getKey(), e.getValue().size());
				}
			}
			return changed;
		}

		// [추가] 바뀐 안 읽은 사람 수를 방 참여자에게 알림: ReadCount/번호/남은수
		void broadcastReadCounts(Map<Integer, Integer> changed) {
			for (Map.Entry<Integer, Integer> e : changed.entrySet()) {
				broadcastRoomMsg("ReadCount/" + e.getKey() + "/" + e.getValue());
			}
		}

		// [추가] 입력 중 표시를 보낸 사람을 뺀 방 참여자에게 전달
		public void broadcastTyping(ClientInfo sender, boolean on) {
			for (ClientInfo c : RoomClientVC) {
				if (c != sender) {
					c.sendMsg("Typing/" + sender.clientID + "/" + (on ? "on" : "off"));
				}
			}
		}

		// [추가] 방 참여자 목록 전송: RoomMembers/방이름/아이디1,아이디2,...
		public void broadcastMembers() {
			List<String> ids = new ArrayList<String>();
			for (ClientInfo c : RoomClientVC) {
				ids.add(c.clientID);
			}
			broadcastRoomMsg("RoomMembers/" + roomID + "/" + String.join(",", ids));
		}
	}

	public static void main(String[] args) {
		// [추가] 서버 창에도 FlatLaf 테마 적용 (클라이언트와 같은 느낌)
		com.formdev.flatlaf.FlatLightLaf.setup();
		new Server2025();
	}
}
