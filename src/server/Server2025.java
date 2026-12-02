package server;

import java.awt.*;
import java.awt.event.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Vector;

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
	private Socket cs; // 클라이언트 소켓
	private int port = 12345; // 기본 포트 번호

	// 기타 변수 관리
	private Vector<ClientInfo> clientVC = new Vector<ClientInfo>(); // 클라이언트 정보 저장 벡터
	private Vector<RoomInfo> roomVC = new Vector<RoomInfo>(); // 방 정보 저장 벡터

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
		topPanel.add(port_tf); // 포트 번호 입력 필드 추가

		JPanel bottomPanel = new JPanel();
		contentPane.add(bottomPanel, BorderLayout.SOUTH); // 하단 패널 추가

		startBtn.setBounds(12, 286, 138, 23);
		bottomPanel.add(startBtn); // 서버 시작 버튼 추가

		stopBtn.setBounds(155, 286, 138, 23);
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
			appendLog("서버가 포트 " + port + "에서 시작되었습니다.\n");

			startBtn.setEnabled(false); // 서버 시작 후에는 시작 버튼 비활성화
			port_tf.setEditable(false); // 서버 실행 중에는 포트 번호 수정 불가
			stopBtn.setEnabled(true); // 서버 실행 후에는 중지 버튼 활성화

			// 클라이언트 접속을 기다리는 스레드 시작
			waitForClientConnection();
		} catch (NumberFormatException e) {
			appendLog("잘못된 포트 번호입니다.\n");
		} catch (IOException e) {
			appendLog("서버 시작 오류: " + e.getMessage() + "\n");
		}
	}

	private void stopServer() {
		// 접속해 있는 모든 클라이언트에게 서버 종료 알림을 보낸 후 정리
		// [오류 수정] 목록을 복사해 두고 먼저 비운 뒤 정리
		// (정리하는 동안 다른 스레드가 목록을 바꿔서 ConcurrentModificationException이 나면
		//  나머지 클라이언트에게 종료 알림이 가지 않던 문제)
		Vector<ClientInfo> clients = new Vector<ClientInfo>(clientVC);
		clientVC.removeAllElements();
		roomVC.removeAllElements(); // 모든 방 정보 삭제
		for (ClientInfo c : clients) {
			c.sendMsg("ServerShutdown/Bye"); // 서버 종료 안내 메시지 전송
			try {
				c.closeStreams(); // 클라이언트의 입출력 스트림 및 소켓 정리
			} catch (IOException e) {
				e.printStackTrace(); // 정리 과정 중 발생한 예외 출력
			}
		}

		try {
			// 서버 소켓이 열려 있다면 닫기
			if (serverSocket != null && !serverSocket.isClosed()) {
				serverSocket.close(); // 서버 소켓 종료
			}
		} catch (IOException e) {
			e.printStackTrace(); // 서버 소켓 종료 중 발생한 예외 출력
		}

		// GUI 상태 원복
		startBtn.setEnabled(true); // 다시 서버 시작할 수 있도록 활성화
		port_tf.setEditable(true); // 포트 번호 다시 수정 가능
		stopBtn.setEnabled(false); // 서버가 꺼졌으므로 중지 버튼 비활성화
	}

	// [오류 수정] 서버 로그 출력: 화면 갱신은 Swing 스레드(EDT)에서 하고, 항상 마지막 줄로 스크롤
	private void appendLog(String msg) {
		SwingUtilities.invokeLater(() -> {
			textArea.append(msg);
			textArea.setCaretPosition(textArea.getDocument().getLength());
		});
	}

	private void waitForClientConnection() {
		// 클라이언트 접속을 기다리는 별도 스레드 생성
		new Thread(new Runnable() {
			@Override
			public void run() {
				try {
					// 서버 소켓이 닫히지 않은 동안 계속 접속 대기
					while (!serverSocket.isClosed()) {
						appendLog("클라이언트 Socket 접속 대기중\n");
						// 클라이언트 접속을 기다렸다가, 접속하면 소켓 반환
						Socket clientSocket = serverSocket.accept();
						appendLog("클라이언트 Socket 접속 완료\n");

						// 새 클라이언트 정보를 관리할 스레드 생성 및 시작
						ClientInfo client = new ClientInfo(clientSocket);
						client.start();
					}
				} catch (IOException e) {
					// 서버 소켓이 닫히지 않은 상태에서만 오류 메시지 출력
					if (!serverSocket.isClosed()) {
						appendLog("클라이언트 연결 수락 중 오류 발생: " + e.getMessage() + "\n");
					}
				}
			}
		}).start();
	}

	class ClientInfo extends Thread {
		private DataInputStream dis;
		private DataOutputStream dos;
		private Socket clientSocket;
		private String clientID = "";
		private String roomID = ""; // 현재 클라이언트가 들어가 있는 채팅방 ID
		private boolean registered = false; // [오류 수정] ID 등록(로그인)에 성공했는지
		private boolean exited = false; // [오류 수정] 종료 처리를 이미 했는지

		public ClientInfo(Socket socket) {
			try {
				this.clientSocket = socket;
				dis = new DataInputStream(clientSocket.getInputStream());
				dos = new DataOutputStream(clientSocket.getOutputStream());
				initNewClient(); // 새 클라이언트 접속 초기화(아이디 등록, 기존 정보 전송 등)
			} catch (IOException e) {
				appendLog("통신 오류 발생: " + e.getMessage() + "\n");
			}
		}

		public void run() {
			// [오류 수정] ID 등록에 실패한 연결(중복 ID 등)은 메시지를 받지 않고 바로 끝냄
			if (!registered) {
				return;
			}
			try {
				String msg = "";
				while (!exited) {
					msg = dis.readUTF();
					try {
						parseMsg(msg); // 수신한 메시지를 프로토콜에 따라 해석/처리
					} catch (RuntimeException e) {
						// [오류 수정] 형식이 잘못된 메시지 하나 때문에 이 클라이언트 담당 스레드가 멈추지 않게
						appendLog("잘못된 메시지 무시: " + msg + "\n");
					}
				}
			} catch (IOException e) {
				handleClientExitProtocol();
			}
		}

		private void initNewClient() {
			// 클라이언트가 보낸 ID를 등록하고, 중복 여부 확인 후 처리
			while (true) {
				try {
					clientID = dis.readUTF();

					// [오류 수정] 빈 ID나 '/'가 들어간 ID는 거절
					// (빈 ID가 접속하면 다른 클라이언트가 "NewClient/"를 해석하다 수신이 멈추던 문제)
					if (clientID.trim().isEmpty() || clientID.contains("/")) {
						sendMsg("InvalidClientID");
						closeStreams();
						break;
					}

					// 현재 접속 중인 클라이언트 목록에서 ID 중복 여부 검사
					boolean isDuplicate = false;
					for (int i = 0; i < clientVC.size(); i++) {
						ClientInfo c = clientVC.elementAt(i);
						if (c.clientID.equals(clientID)) {
							isDuplicate = true;
							break;
						}
					}

					if (isDuplicate) {
						// ID가 중복인 경우 클라이언트에게 알리고 연결 종료
						sendMsg("DuplicateClientID");
						closeStreams();
						break;

					} else {
						sendMsg("GoodClientID");

						appendLog("new Client: " + clientID + "\n");

						// 새 클라이언트에게 기존 클라이언트 목록 전송
						for (int i = 0; i < clientVC.size(); i++) {
							ClientInfo c = clientVC.elementAt(i);
							sendMsg("OldClient/" + c.clientID);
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
						registered = true; // [오류 수정] 정상 등록된 클라이언트만 퇴장 방송 대상
						// 전체 클라이언트 목록 갱신 방송
						broadCast("ClientJlistUpdate/Update");
						break;
					}
				} catch (IOException e) {
					appendLog("통신 중 오류 발생: " + e.getMessage() + "\n");
					break;
				}
			}
		}

		void sendMsg(String msg) {
			// 현재 클라이언트에게 문자열 메시지 전송
			try {
				dos.writeUTF(msg);
			} catch (IOException e) {
				appendLog("메시지 전송 오류: " + e.getMessage() + "\n");
			}
		}

		public void parseMsg(String str) {
			// 클라이언트로부터 받은 메시지를 서버 로그에 출력
			appendLog(clientID + " 사용자로부터 수신한 메시지: " + str + "\n");
			System.out.println(clientID + " 사용자로부터 수신한 메시지: " + str);

			// '/' 구분자를 기준으로 프로토콜과 메시지를 분리
			// [오류 수정] 최대 3조각으로만 나눔 → 마지막 내용에 '/'가 있어도 잘리지 않음
			// 예) "SendMsg/스터디방/1/2 정도 했어" → ["SendMsg", "스터디방", "1/2 정도 했어"]
			String[] parts = str.split("/", 3);
			String protocol = parts[0];
			String message = parts.length > 1 ? parts[1] : ""; // 첫 번째 인자
			String content = parts.length > 2 ? parts[2] : ""; // 나머지 내용 전체

			// 프로토콜 종류에 따라 분기 처리
			switch (protocol) {
			case "Note":
				handleNoteProtocol(message, content);
				break;
			case "CreateRoom":
				handleCreateRoomProtocol(message);
				break;
			case "JoinRoom":
				handleJoinRoomProtocol(message);
				break;
			case "SendMsg":
				handleSendMsgProtocol(message, content);
				break;
			case "ClientExit":
				handleClientExitProtocol();
				break;
			case "ExitRoom":
				handleExitRoomProtocol(message);
				break;
			default:
				log("알 수 없는 프로토콜: " + protocol);
				break;
			}
		}

		private void handleNoteProtocol(String receiverID, String note) {
			// Note/받는사람ID/쪽지내용 형식의 프로토콜 처리

			// 전체 클라이언트 중에서 받는 사람 ID를 찾아 쪽지 전송
			for (ClientInfo c : clientVC) {
				if (c.clientID.equals(receiverID)) {
					c.sendMsg("Note/" + clientID + "/" + note); // Note/보낸사람ID/쪽지내용
					break;
				}
			}
		}

		private void handleCreateRoomProtocol(String roomID) {
			// 방 생성 요청 처리: CreateRoom/방이름
			if (roomID.trim().isEmpty()) { // [오류 수정] 빈 방 이름은 거절
				sendMsg("CreateRoomFail/OK");
				return;
			}
			boolean roomExists = false;
			// 같은 이름의 방이 이미 존재하는지 확인
			for (RoomInfo r : roomVC) {
				if (r.roomID.equals(roomID)) {
					roomExists = true;
					break;
				}
			}
			if (roomExists) {
				// 이미 존재하면 방 생성 실패 메시지 전송
				sendMsg("CreateRoomFail/OK");
			} else {
				RoomInfo r = new RoomInfo(roomID, this);
				roomVC.add(r);
				this.roomID = roomID; // 현재 클라이언트의 방 ID 설정
				sendMsg("CreateRoom/" + roomID); // 자기 자신에게 방 생성 성공 알림
				broadCast("NewRoom/" + roomID); // 전체에게 새 방 생성 알림
				broadCast("RoomJlistUpdate/Update"); // 방 목록 갱신 요청 방송
			}
		}

		private void handleJoinRoomProtocol(String roomID) {
			// 방 참여 요청 처리: JoinRoom/방이름
			for (RoomInfo r : roomVC) {
				if (r.roomID.equals(roomID)) {
					// 해당 방에 입장 메시지를 방 안의 모든 사람에게 방송
					r.broadcastRoomMsg("JoinRoomMsg/가입/***" + clientID + "님이 입장하셨습니다.********");
					// 방의 클라이언트 목록에 자신 추가
					r.RoomClientVC.add(this);
					this.roomID = roomID; // 현재 클라이언트의 방 ID 설정

					sendMsg("JoinRoom/" + roomID); // 자신에게 방 참여 완료 메시지 전송
					break;
				}
			}
		}

		private void handleSendMsgProtocol(String roomID, String sendMsg) {
			// 방 내부 채팅 메시지 처리: SendMsg/방이름/메시지내용
			for (RoomInfo r : roomVC) {
				if (r.roomID.equals(roomID)) {
					// 해당 방에 있는 모든 클라이언트에게 메시지 방송
					r.broadcastRoomMsg("SendMsg/" + clientID + "/" + sendMsg);
				}
			}
		}

		// 클라이언트 종료 처리
		private void handleClientExitProtocol() {
			// [오류 수정] '채팅종료' 메시지와 연결 끊김으로 두 번 불려도 한 번만 처리
			if (exited) {
				return;
			}
			exited = true;

			// [오류 수정] 창을 X로 닫거나 연결이 끊겨도 들어가 있던 채팅방에서 빠지도록
			leaveRoom();

			try {
				closeStreams();
				clientVC.remove(this);
				if (clientSocket != null && !clientSocket.isClosed()) {
					clientSocket.close();
					appendLog(clientID + " Client Socket 종료.\n");
				}

				// [오류 수정] 로그인에 성공한 클라이언트만 퇴장을 알림
				// (중복 ID로 거절된 연결이 같은 ID의 기존 사용자를 목록에서 지우던 문제)
				if (registered) {
					broadCast("ClientExit/" + clientID);
					broadCast("ClientJlistUpdate/Update");
				}

			} catch (IOException e) {
				logError("사용자 로그아웃 중 오류 발생", e);
			}
		}

		private void handleExitRoomProtocol(String roomID) {
			// 방 나가기 요청 처리: ExitRoom/방이름
			leaveRoom();
		}

		// [오류 수정] 방 나가기 처리를 한 곳으로 모음 → 나가기 버튼, 채팅종료, 창 닫기(연결 끊김) 모두 사용
		private void leaveRoom() {
			if (roomID.equals("")) {
				return; // 들어가 있는 방이 없음
			}
			String leftRoomID = roomID;
			roomID = ""; // 현재 사용자의 방 ID 초기화
			log(clientID + " 사용자가 " + leftRoomID + " 방에서 나감");

			for (RoomInfo r : new Vector<RoomInfo>(roomVC)) {
				if (r.roomID.equals(leftRoomID)) {
					String exitMsg = "ExitRoomMsg/탈퇴/***" + clientID + "님이 채팅방에서 나갔습니다.********";
					// 방의 클라이언트 목록에서 현재 사용자를 빼고, 남은 사람들에게 퇴장 메시지 방송
					r.RoomClientVC.remove(this);
					r.broadcastRoomMsg(exitMsg);
					if (!exited) {
						sendMsg(exitMsg); // 직접 나간 경우에만 본인에게도 알림 (연결이 끊긴 경우는 보낼 수 없음)
					}
					// 방에 남은 사람이 없으면 방 삭제
					if (r.RoomClientVC.isEmpty()) {
						roomVC.remove(r); // 방 목록에서 제거
						broadCast("RoomOut/" + leftRoomID); // 방 삭제 알림
						broadCast("RoomJlistUpdate/Update"); // 방 목록 갱신 방송
					}
					break;
				}
			}
		}

		private void broadCast(String str) {
			// 전체 접속 클라이언트에게 같은 메시지 방송
			// [오류 수정] 복사본으로 반복 → 반복 중에 누가 접속/퇴장해도 ConcurrentModificationException이 나지 않음
			for (ClientInfo c : new Vector<ClientInfo>(clientVC)) {
				c.sendMsg(str);
			}
		}

		private void log(String message) {
			System.out.println(clientID + ": " + message);
		}

		private void logError(String message, Exception e) {
			System.err.println(clientID + ": " + message);
		}

		public void closeStreams() throws IOException {
			if (dos != null) {
				dos.close();
			}
			if (dis != null) {
				dis.close();
			}
			if (clientSocket != null && !clientSocket.isClosed()) {
				clientSocket.close();
				appendLog(clientID + " Client Socket 종료.\n");
			}
		}
	}

	class RoomInfo {

		private String roomID; // 방 이름(방 ID)
		private Vector<ClientInfo> RoomClientVC; // 이 방에 참여 중인 클라이언트 목록

		public RoomInfo(String roomID, ClientInfo c) {
			this.roomID = roomID; // 방 이름 설정
			this.RoomClientVC = new Vector<ClientInfo>(); // 방에 속한 클라이언트 벡터 생성
			this.RoomClientVC.add(c); // 방을 만든 클라이언트를 첫 멤버로 추가

		}

		public void broadcastRoomMsg(String message) {
			// 이 방에 속한 모든 클라이언트에게 메시지 방송
			for (ClientInfo c : new Vector<ClientInfo>(RoomClientVC)) { // [오류 수정] 복사본으로 반복
				c.sendMsg(message);
			}
		}
	}

	public static void main(String[] args) {
		new Server2025();
	}
}