package game.ui;

import game.GameLogicManager;
import game.Network.NetworkHandler;
import game.ranking.RankingRepository;
import game.ui.multigame.MultiGameScreen;
import game.ui.multigame.MultiMatchResultPanel;
import game.ui.outgame.MultiLobbyPanel;
import game.ui.outgame.MultiRoomPanel;
import game.ui.outgame.StartMenuPanel;
import game.ui.outgame.SubMenuPanel;

import javax.swing.*;
import java.awt.*;

import static game.ui.MainFrame.*;

public class PanelManager
{
    private final MainFrame mainFrame;
    private static final int MAX_LEVEL = 5;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel mainPanel = new JPanel(cardLayout);
    private final transient RankingRepository ranking = RankingRepository.openDefault();


    private final MainMenuPanel gameSetupPanel;
    private final GameScreen gameScreen;
    private final GameOverPanel gameOverPanel;


    private final MultiRoomPanel multiRoomPanel;
    private final MultiLobbyPanel multiLobbyPanel;
    private final MultiGameScreen multiGameScreen;
    private final MultiMatchResultPanel multiMatchResultPanel;

    public PanelManager(MainFrame mainFrame, GameLogicManager gameLogicManager)
    {
        this.mainFrame = mainFrame;
        multiRoomPanel = new MultiRoomPanel(mainFrame);
        multiLobbyPanel = new MultiLobbyPanel(mainFrame);
        multiMatchResultPanel = new MultiMatchResultPanel(
                () -> showScreen(TAG_MULTI_ROOM),
                () -> {
                    NetworkHandler.getInstance().requestLeaveRoom();
                    multiRoomPanel.clearRoomSession();
                    NetworkHandler.getInstance().requestRoomList();
                    showScreen(TAG_MULTI_LOBBY);
                });
        multiGameScreen = new MultiGameScreen (reason -> {
            System.out.println("멀티게임 종료 사유: " + reason);
            if ("LEFT_GAME".equals(reason)) {
                multiRoomPanel.clearRoomSession();
                NetworkHandler.getInstance().requestRoomList();
                showScreen(TAG_MULTI_LOBBY);
            } else if (reason != null && reason.startsWith("RES_MATCH_RESULT|")) {
                // 서버가 확정한 결과를 화면에 전달한 다음 결과 페이지로 이동합니다.
                multiMatchResultPanel.showResultPacket(reason);
                showScreen(TAG_MULTI_RESULT);
            } else {
                showScreen(TAG_MULTI_ROOM);
            }
        }, gameLogicManager,
                this::showGameLeavePopup,
                () -> mainFrame.getPopupManager().showSettingsPopup());


        // 화면 전환에 사용할 각 패널을 CardLayout에 등록합니다.
        mainPanel.add(new StartMenuPanel(mainFrame), TAG_MENU);
        mainPanel.add(new SubMenuPanel(mainFrame), TAG_SUB_MENU);
        mainPanel.add(multiLobbyPanel, TAG_MULTI_LOBBY);
        mainPanel.add(multiRoomPanel, TAG_MULTI_ROOM);
        mainPanel.add(multiGameScreen, TAG_MULTI_GAME);
        mainPanel.add(multiMatchResultPanel, TAG_MULTI_RESULT);

        gameSetupPanel = new MainMenuPanel(
                MAX_LEVEL,
                this::startGame,
                () -> showScreen(TAG_SUB_MENU));

        gameScreen = new GameScreen(
                this::showGameOver,
                gameLogicManager);

        gameOverPanel = new GameOverPanel(
                ranking,
                this::showGameSetup);
        mainPanel.add(gameSetupPanel, TAG_GAME_SETUP);
        mainPanel.add(gameScreen, TAG_GAME);
        mainPanel.add(gameOverPanel, TAG_GAME_OVER);
    }

    public void tick()
    {
        gameScreen.tick();
        multiGameScreen.tick();
    }

    public GameScreen getGameScreen()
    { return gameScreen; }

    public MultiGameScreen getMultiGameScreen()
    { return multiGameScreen; }

    public MultiRoomPanel getMultiRoomPanel()
    { return multiRoomPanel; }

    public MultiLobbyPanel getMultiLobbyPanel()
    { return multiLobbyPanel; }


    public JPanel getMainPanel()
    {
        return mainPanel;
    }

    private void showGameLeavePopup()
    {
        mainFrame.getPopupManager().showRoomLeavePopup(
                multiGameScreen::confirmLeaveGame);
    }
    public void onRoomClosed()
    {
        multiGameScreen.stop();
        multiRoomPanel.clearRoomSession();
        NetworkHandler.getInstance().requestRoomList();
        showScreen(TAG_MULTI_LOBBY);
    }

    public void onChat(String sender, String message)
    {
        multiRoomPanel.onChat(sender, message);
        multiGameScreen.onChat(sender, message);
    }
    // 참가한 사람 정보 전달
    public void startMultiGame(int mySlotIndex, boolean isHost, MultiRoomPanel.SlotType[] slots,
                               String[] nicknames, String modeLabel) {
        if (multiGameScreen != null) {
            multiGameScreen.startMultiGame(mySlotIndex, isHost, slots, nicknames, 1, modeLabel);
            showScreen(TAG_MULTI_GAME);
        }
    }

    public void showScreen(String tag)
    {
        mainFrame.getRootPane().setDefaultButton(null);
        cardLayout.show(mainPanel, tag);
        mainPanel.revalidate();
        mainPanel.repaint();
    }

    public void showGameSetup() {
        gameSetupPanel.setBestScore(ranking.getBestScore());
        showScreen(TAG_GAME_SETUP);
        mainFrame.getRootPane().setDefaultButton(gameSetupPanel.getStartButton());
    }

    private void startGame(GameMode mode, int level) {
        showScreen(TAG_GAME);
        gameScreen.start(mode, level);
    }

    private void showGameOver(GameResult result) {
        gameOverPanel.showResult(result);
        showScreen(TAG_GAME_OVER);
        mainFrame.getRootPane().setDefaultButton(gameOverPanel.getPrimaryButton());
    }
}
