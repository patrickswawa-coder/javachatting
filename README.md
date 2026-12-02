# 💬 Java 소켓 채팅 프로그램 개선 프로젝트

Java Swing과 TCP 소켓으로 만든 멀티 채팅 프로그램을 팀 단위로 개선하는 프로젝트입니다.
수업에서 제공된 `Server2025` / `Client2025`를 바탕으로 **오류 개선, 기능 추가, 디자인 수정**을 진행합니다.

- 마감: 2026년 12월 14일 (월) 오후 2시
- 발표: C406 강의실

## 👥 팀원

| 이름 | GitHub | 담당 |
|---|---|---|
| (이름) | (@아이디) | (예: 서버 오류 수정) |
| (이름) | (@아이디) | (예: 클라이언트 기능 추가) |
| (이름) | (@아이디) | (예: 디자인, PPT) |

## 🖼 화면

| 라이트 모드 | 다크 모드 |
|---|---|
| ![라이트 모드](docs/screenshot-light.png) | ![다크 모드](docs/screenshot-dark.png) |

<img src="docs/screenshot-login.png" width="260" alt="로그인 화면">

## ✨ 현재 기능

- 서버 실행/중지, 여러 클라이언트 동시 접속 (클라이언트마다 스레드)
- ID 중복 검사 후 로그인
- 전체 접속자 목록 실시간 표시
- 1:1 쪽지 보내기
- 채팅방 만들기 / 참여 / 탈퇴, 방 안의 사람들끼리 채팅
- 채팅방에 아무도 없으면 방 자동 삭제
- 채팅 종료, 서버 종료 시 모든 클라이언트에 알림
- **(추가)** 메시지 시간 표시 `[14:32]`
- **(추가)** 귓속말: 채팅 입력창에 `/w 아이디 내용`
- **(추가)** 채팅방 참여자 목록 (오른쪽 목록, 입장/퇴장 시 자동 갱신)
- **(추가)** 아이디 규칙: 한글/영문/숫자/`_`/`-` 1~12자
- **(추가)** 라이트/다크 모드 전환 (마지막 선택을 기억함)
- **(추가)** 채팅방 목록에서 더블클릭으로 바로 참여

## ▶️ 실행 방법

### Eclipse로 프로젝트 가져오기 (팀원용)
1. Eclipse에서 **File → Import → Git → Projects from Git (with smart import)**를 선택합니다.
2. **Clone URI**를 고르고 URI에 `https://github.com/patrickswawa-coder/javachatting.git`을 붙여넣습니다.
3. User에 GitHub 아이디, Password에 GitHub 토큰을 넣고 **Next**를 계속 누른 뒤 **Finish**를 누릅니다.
4. Project Explorer에 `java-chatting-2026` 프로젝트가 생기면 완료입니다.

> 작업 전에는 **Pull**로 최신 코드를 받고, 작업 후에는 **Commit and Push**로 올립니다. (프로젝트 우클릭 → Team)

### 실행 순서
1. `src/server/Server2025.java`를 실행하고 포트 번호(예: `12345`)를 입력한 뒤 **서버 실행**을 누릅니다.
2. `src/client/Client2025.java`를 실행합니다. 서버 IP(`127.0.0.1`)와 포트(`12345`)는 기본값으로 채워져 있습니다.
3. ID를 입력하고 **Login**을 누릅니다. 여러 명을 테스트하려면 클라이언트를 여러 번 실행합니다.

> 다른 컴퓨터에서 접속하려면 서버 컴퓨터에서 `ipconfig`로 확인한 IPv4 주소를 서버 IP에 입력하고, 방화벽 허용 창이 뜨면 **액세스 허용**을 누릅니다.

## 📁 프로젝트 구조

```
javachatting/
├── images/
│   └── 다람쥐.jpg            로그인 화면 이미지
├── lib/
│   └── flatlaf-3.8.jar        화면 테마 라이브러리 (빌드 경로에 이미 등록됨)
├── docs/                      README용 스크린샷
└── src/
    ├── server/
    │   └── Server2025.java    서버 (ClientInfo, RoomInfo 내부 클래스 포함)
    └── client/
        ├── Client2025.java    클라이언트 (로그인 창 + 메인 채팅 창, 통신 처리)
        ├── ChatView.java      채팅 메시지 그리기 (닉네임 색, 시간, 귓속말/안내 구분)
        ├── ChatTheme.java     라이트/다크 테마, 공통 색상
        └── AvatarIcon.java    아이디 첫 글자 프로필 아이콘
```

> `lib/flatlaf-3.8.jar`는 `.classpath`에 상대 경로로 등록되어 있어서, 저장소를 받으면 따로 설정할 필요가 없습니다.
> 만약 이클립스에서 `com.formdev.flatlaf`를 찾을 수 없다는 오류가 나면, 프로젝트 우클릭 → **Refresh** 후 **Project → Clean**을 해 주세요.

## 📡 통신 프로토콜

메시지는 `DataOutputStream.writeUTF()`로 주고받으며, 형식은 `프로토콜/값1/값2` 입니다.
받는 쪽은 `split("/", 3)`으로 최대 3조각까지만 나누기 때문에, 마지막 값(메시지 내용)에는 `/`가 들어가도 됩니다.

### 클라이언트 → 서버

| 메시지 | 의미 |
|---|---|
| `아이디` | 접속 직후 처음 보내는 로그인 ID |
| `Note/받는ID/내용` | 쪽지 보내기 |
| `CreateRoom/방이름` | 채팅방 만들기 |
| `JoinRoom/방이름` | 채팅방 참여 |
| `SendMsg/방이름/내용` | 채팅방에 메시지 보내기 |
| `Whisper/받는ID/내용` | **(추가)** 귓속말 |
| `ExitRoom/방이름` | 채팅방 탈퇴 |
| `ClientExit/Bye` | 채팅 종료 |

### 서버 → 클라이언트

| 메시지 | 의미 |
|---|---|
| `GoodClientID` / `DuplicateClientID` / `InvalidClientID` | 로그인 성공 / ID 중복 / **(추가)** ID 규칙 위반 |
| `OldClient/ID`, `NewClient/ID` | 기존 접속자 / 새 접속자 알림 |
| `ClientJlistUpdate/Update` | 접속자 목록 화면 갱신 |
| `OldRoom/방이름`, `NewRoom/방이름` | 기존 채팅방 / 새 채팅방 알림 |
| `RoomJlistUpdate/Update` | 채팅방 목록 화면 갱신 |
| `CreateRoom/방이름` / `CreateRoomFail/OK` | 방 만들기 성공 / 실패(이름 중복) |
| `JoinRoom/방이름` / `JoinRoomFail/방이름` | 방 참여 성공 / **(추가)** 실패(방이 없어짐 등) |
| `RoomMembers/방이름/ID1,ID2,...` | **(추가)** 방 참여자 목록 |
| `JoinRoomMsg/가입/알림`, `ExitRoomMsg/탈퇴/알림` | 방 입장 / 퇴장 알림 |
| `SendMsg/보낸ID/내용` | 채팅 메시지 |
| `Note/보낸ID/내용` / `NoteFail/받는ID` | 쪽지 / **(추가)** 받는 사람 없음 |
| `Whisper/보낸ID/내용`, `WhisperSent/받는ID/내용` | **(추가)** 귓속말 받음 / 보낸 귓속말 확인 |
| `WhisperFail/받는ID` | **(추가)** 귓속말 대상 없음 |
| `RoomOut/방이름` | 빈 방 삭제 알림 |
| `ClientExit/ID` | 접속자 퇴장 알림 |
| `ServerShutdown/Bye` | 서버 종료 알림 |

## 🛠 개선 계획

### 오류 개선
코드 곳곳에 `[수정]`, `[추가]` 주석으로 바뀐 부분을 표시했습니다.

- [x] 중복 ID로 로그인을 시도하면, 기존 같은 ID 사용자가 다른 사람들의 접속자 목록에서 사라짐
- [x] ID를 비워서 로그인하면, 다른 클라이언트의 메시지 수신 스레드가 멈춤 → 아이디 규칙 검사(클라이언트, 서버 모두)
- [x] 창을 X 버튼으로 닫으면 채팅방 멤버 목록에 남아 방이 삭제되지 않음
- [x] 메시지에 `/`가 들어가면 뒷부분이 잘림 → `StringTokenizer` 대신 `split("/", 3)`
- [x] 채팅창이 새 메시지를 따라 자동 스크롤되지 않음 → 화면 갱신을 Swing 이벤트 스레드에서 처리
- [x] 채팅에 `/` 하나만 보내면 서버에서 그 사용자 스레드가 죽어 이후 메시지·종료가 모두 무시됨
- [x] 접속자가 여러 명일 때 서버 중지를 누르면 `ConcurrentModificationException`으로 중지가 중간에 멈춤 → `CopyOnWriteArrayList`
- [x] 쪽지·알림창이 떠 있는 동안 채팅 수신이 멈춤
- [x] ID가 중복이면 다시 입력할 기회 없이 프로그램이 종료됨
- [x] 접속자/방 목록에 스크롤이 없음
- [x] 여러 스레드가 동시에 같은 사람에게 보내면 메시지가 섞일 수 있음 → `sendMsg`에 `synchronized`

### 기능 추가
- [x] 메시지 시간 표시
- [x] 귓속말 (`/w 아이디 내용`)
- [x] 채팅방 참여자 목록

### 디자인 수정
- [x] FlatLaf 라이브러리로 모던 테마 적용 (둥근 버튼/입력창, 얇은 스크롤바, 강조색 보라)
- [x] 좌표 고정(null layout) → BorderLayout: 창 크기를 바꾸면 채팅 영역이 같이 늘어남, 잘리던 버튼 문제 해결
- [x] 화면 구성 변경: 왼쪽 사이드바(내 정보, 채팅방, 접속자) / 가운데 채팅 / 오른쪽 방 참여자
- [x] 라이트/다크 모드 전환 버튼
- [x] 채팅 메시지: 닉네임별 고정 색상, 시간 표시, 귓속말은 보라색 기울임, 입장/퇴장 안내는 가운데 흐리게
- [x] 아이디 첫 글자 프로필 아이콘
- [x] 로그인 화면 정리 (안내 문구, 입력칸 힌트, Enter로 로그인)
- [ ] (시간 남으면) 말풍선 디자인 — `ChatView`의 그리는 부분만 바꾸면 됨

## 🧰 개발 환경

- Java (JDK 17 이상 권장), Swing
- [FlatLaf](https://www.formdev.com/flatlaf/) 3.8 (Apache 2.0 라이선스)
- Eclipse IDE
- 소스 인코딩: UTF-8
