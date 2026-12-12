package client;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.prefs.Preferences;

import javax.swing.UIManager;
import javax.swing.text.StyleContext;
import javax.swing.plaf.FontUIResource;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

/**
 * [추가] 화면 테마 담당 클래스 (FlatLaf 라이브러리 사용)
 * - 라이트/다크 테마 설정과 전환
 * - 닉네임 색상, 사이드바 색 등 공통 색상
 */
public final class ChatTheme {

	// 마지막으로 고른 테마(라이트/다크)를 기억해 두는 저장소
	private static final Preferences PREFS = Preferences.userNodeForPackage(ChatTheme.class);
	private static final String PREF_DARK = "darkTheme";

	// 강조색 (버튼, 선택 표시 등)
	private static final String ACCENT = "#534AB7";

	// 닉네임 색상표: 같은 아이디는 항상 같은 색
	private static final Color[] NICK_LIGHT = { new Color(0x185FA5), new Color(0x993C1D), new Color(0x0F6E56),
			new Color(0x993556), new Color(0x3B6D11), new Color(0x854F0B), new Color(0x534AB7), new Color(0xA32D2D) };
	private static final Color[] NICK_DARK = { new Color(0x85B7EB), new Color(0xF0997B), new Color(0x5DCAA5),
			new Color(0xED93B1), new Color(0x97C459), new Color(0xEF9F27), new Color(0xAFA9EC), new Color(0xF09595) };

	private ChatTheme() {
	}

	/** 프로그램 시작 시 한 번 호출 (창을 만들기 전에) */
	public static void setup() {
		FlatLaf.setGlobalExtraDefaults(Collections.singletonMap("@accentColor", ACCENT));

		// 둥근 모서리, 얇은 스크롤바
		UIManager.put("Button.arc", 10);
		UIManager.put("Component.arc", 10);
		UIManager.put("TextComponent.arc", 10);
		UIManager.put("ScrollBar.thumbArc", 999);
		UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
		UIManager.put("ScrollBar.width", 10);
		UIManager.put("Component.focusWidth", 1);
		UIManager.put("List.selectionArc", 8);
		UIManager.put("List.selectionInsets", new Insets(1, 2, 1, 2));

		// 한글이 깔끔하게 보이도록 맑은 고딕 사용 (없으면 기본 글꼴)
		// [수정] new Font(...) 대신 StyleContext.getFont(...): 맑은 고딕에 없는 글자(이모지 등)는
		// 다른 글꼴로 대신 그려 주는 "대체 글꼴"이 붙은 글꼴을 돌려줌 → 이모지가 네모(□)로 깨지는 것을 줄임
		List<String> fonts = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
		for (String name : new String[] { "맑은 고딕", "Malgun Gothic", "Apple SD Gothic Neo" }) {
			if (fonts.contains(name)) {
				Font f = StyleContext.getDefaultStyleContext().getFont(name, Font.PLAIN, 13);
				UIManager.put("defaultFont", new FontUIResource(f));
				break;
			}
		}

		if (PREFS.getBoolean(PREF_DARK, false)) {
			FlatDarkLaf.setup();
		} else {
			FlatLightLaf.setup();
		}
	}

	/** 라이트 ↔ 다크 전환. 열려 있는 모든 창에 바로 적용됨 */
	public static void toggle() {
		boolean toDark = !isDark();
		if (toDark) {
			FlatDarkLaf.setup();
		} else {
			FlatLightLaf.setup();
		}
		FlatLaf.updateUI();
		PREFS.putBoolean(PREF_DARK, toDark);
	}

	/**
	 * [추가] 이모지 고르기 창에 쓸 글꼴.
	 * 이모지 전용 글꼴(윈도우: Segoe UI Emoji, 맥: Apple Color Emoji)이 있으면 그것을, 없으면 기본 글꼴.
	 * (자바 Swing은 컬러 이모지를 지원하지 않아 흑백으로 보일 수 있음)
	 */
	public static Font emojiFont(float size) {
		List<String> fonts = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
		for (String name : new String[] { "Segoe UI Emoji", "Segoe UI Symbol", "Apple Color Emoji", "Noto Color Emoji",
				"Noto Emoji" }) {
			if (fonts.contains(name)) {
				return StyleContext.getDefaultStyleContext().getFont(name, Font.PLAIN, Math.round(size));
			}
		}
		Font base = UIManager.getFont("defaultFont");
		if (base == null) {
			base = UIManager.getFont("Label.font");
		}
		return base.deriveFont(size);
	}

	public static boolean isDark() {
		return FlatLaf.isLafDark();
	}

	/** 아이디마다 정해진 닉네임 색 */
	public static Color nickColor(String id) {
		Color[] palette = isDark() ? NICK_DARK : NICK_LIGHT;
		return palette[Math.floorMod(id.hashCode(), palette.length)];
	}

	/** 귓속말 색 */
	public static Color whisper() {
		return isDark() ? new Color(0xAFA9EC) : new Color(0x534AB7);
	}

	/** 접속 중 표시(초록 점) 색 */
	public static Color online() {
		return isDark() ? new Color(0x5DCAA5) : new Color(0x1D9E75);
	}

	/** 흐린 글자 색 (시간, 안내 메시지) */
	public static Color muted() {
		return color("Label.disabledForeground", Color.GRAY);
	}

	/** 기본 글자 색 */
	public static Color text() {
		return color("Label.foreground", Color.BLACK);
	}

	/** 강조색 */
	public static Color accent() {
		return color("Component.accentColor", Color.decode(ACCENT));
	}

	/** 구분선 색 */
	public static Color line() {
		return color("Component.borderColor", Color.LIGHT_GRAY);
	}

	/** 사이드바 배경: 기본 배경보다 살짝 진하게 */
	public static Color sidebar() {
		Color base = color("Panel.background", Color.WHITE);
		return shift(base, isDark() ? -10 : -8);
	}

	/** 채팅 영역 배경 */
	public static Color content() {
		Color base = color("Panel.background", Color.WHITE);
		return isDark() ? shift(base, 6) : Color.WHITE;
	}

	private static Color color(String key, Color fallback) {
		Color c = UIManager.getColor(key);
		return c != null ? c : fallback;
	}

	private static Color shift(Color c, int amount) {
		return new Color(clamp(c.getRed() + amount), clamp(c.getGreen() + amount), clamp(c.getBlue() + amount));
	}

	private static int clamp(int v) {
		return Math.max(0, Math.min(255, v));
	}
}
