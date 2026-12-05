package game;

import game.Network.NetworkConnection;
import game.Network.NetworkHandler;
import game.ui.MainFrame;

import javax.swing.Timer;

// Tetris_9 Root Node
public class MainManager
{
    private final SettingsManager settingsManager;
    private final NetworkConnection networkConnection;
    private final NetworkHandler networkHandler;
    private final MainFrame mainFrame;
    private final GameLogicManager gameLogicManager;

    private final Timer timer;


    // 프로그램 최상위 tick
    private void tick()
    {
        networkHandler.decode(networkConnection.receiveServer());

        gameLogicManager.tick();
        mainFrame.tick();

        networkConnection.sendServer();
    }



    public MainManager()
    {
        settingsManager = new SettingsManager();
        try
        {settingsManager.load();}
        catch (Exception e)
        {System.err.println("설정로딩실패" + e.getMessage());}

        networkConnection = new NetworkConnection();

        gameLogicManager = new GameLogicManager(settingsManager);

        mainFrame = new MainFrame(networkConnection, settingsManager, gameLogicManager);

        networkHandler = new NetworkHandler(
                networkConnection,
                mainFrame,
                mainFrame.getPopupManager().getAuthPopup(),
                mainFrame.getPopupManager().getShopPopup(),
                mainFrame.getPanelManager().getMultiLobbyPanel(),
                mainFrame.getPanelManager().getMultiRoomPanel(),
                mainFrame.getPanelManager().getMultiGameScreen());

        timer = new Timer(1000 / 60, e -> tick());

        mainFrame.setVisible(true);
        timer.start();
    }

}