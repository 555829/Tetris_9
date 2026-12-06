package game.ui.panel;

import game.GameLogicManager;
import game.tetris.Tetris;
import game.tetris.input.InputSourceType;

import game.ui.GameMode;
import game.ui.GameResult;
import game.ui.common.UIUtils;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

// 플레이어마다 GamePanel을 하나씩 배치하고, 게임 중 프레임 루프를 돌리는 화면
// 1인용/AI 대전/2인용은 Tetris 객체 개수만 다르기 때문에 (GameMode 참고)
// 모드별 레이아웃 코드가 따로 없음
public class GameScreen extends JPanel
{
    private static final int PANEL_GAP = 24;

    private static final Color BACKGROUND = new Color(24, 24, 32);
    private static final Color TEXT = new Color(230, 230, 235);

    private boolean running;
    private final transient Consumer<GameResult> onFinished;
    private final transient GameLogicManager gameLogicManager;
    private final List<Tetris> games = new ArrayList<>();

    private GameMode mode;
    private int level;

    // ESC 메뉴가 열리고 닫힐 때 MainFrame에 알려서 메뉴 팝업을 보이거나 숨기게 함
    private transient Consumer<Boolean> menuListener = open -> {};
    private boolean menuShown;

    public GameScreen(Consumer<GameResult> onFinished,
                      GameLogicManager gameLogicManager)
    {
        this.onFinished = onFinished;
        this.gameLogicManager = gameLogicManager;
        setBackground(BACKGROUND);
        setLayout(new GridBagLayout());
        // 게임 중 포커스를 가져와서, 메뉴 버튼에 남은 포커스 때문에 Space/Enter가 버튼을 누르지 않게 함
        setFocusable(true);
    }

    public void start(GameMode mode, int level)
    {
        stop();

        this.mode = mode;
        this.level = level;
        games.addAll(gameLogicManager.startLocalGame(mode, level));

        InputSourceType[] players = mode.getPlayers();
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, PANEL_GAP / 2, 0, PANEL_GAP / 2);

        for (int i = 0; i < players.length; i++)
        {
            Tetris game = games.get(i);

            gbc.gridx = i;
            add(playerColumn(playerName(players[i], i), new GamePanel(game), mode.isVersus()), gbc);
        }

        revalidate();
        repaint();
        requestFocusInWindow();
        running = true;
    }

    // 루프를 멈추고 현재 게임들을 정리. 여러 번 호출해도 안전함
    public void stop()
    {
        running = false;
        if (menuShown)
        {
            menuShown = false;
            menuListener.accept(false);
        }
        games.clear();
        removeAll();
        gameLogicManager.stopLocalGame();
    }

    public void tick()
    {
        if (!running)
        {
            return;
        }
        GameResult result = gameLogicManager.getLocalResult();
        if (result != null)
        {
            stop();
            onFinished.accept(result);
            return;
        }
        updateMenu();
        repaint();
    }

    public void setMenuListener(Consumer<Boolean> listener)
    {
        menuListener = listener;
    }

    // 메뉴 상태가 바뀐 순간에만 알림 (매 프레임 팝업을 다시 띄우지 않도록)
    private void updateMenu()
    {
        boolean open = false;
        for (Tetris game : games)
            if (game.getStatus().isMenuOpen())
                open = true;

        if (open != menuShown)
        {
            menuShown = open;
            menuListener.accept(open);
        }
    }

    // 메뉴의 "계속하기": 메뉴를 연 게임의 메뉴를 닫음 (openMenu()는 열기/닫기를 번갈아 함)
    public void closeMenu()
    {
        gameLogicManager.closeLocalMenu();
        updateMenu();
        requestFocusInWindow();
    }

    // 메뉴의 "다시 시작": 같은 모드, 같은 시작 레벨로 새 게임
    public void restart()
    {
        start(mode, level);
        updateMenu();
    }


    private static String playerName(InputSourceType type, int index)
    {
        return type == InputSourceType.AI ? "AI" : (index + 1) + "P";
    }

    private static JComponent playerColumn(String name, GamePanel panel, boolean showName)
    {
        JPanel column = new JPanel(new BorderLayout(0, 6));
        column.setOpaque(false);
        if (showName)
        {
            JLabel label = new JLabel(name, SwingConstants.CENTER);
            label.setForeground(TEXT);
            label.setFont(UIUtils.getFont(Font.BOLD, 16f));
            column.add(label, BorderLayout.NORTH);
        }
        column.add(panel, BorderLayout.CENTER);
        return column;
    }
}