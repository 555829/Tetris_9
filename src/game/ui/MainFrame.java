package game.ui;

import game.Network.NetworkConnection;
import game.Network.NetworkHandler;
import game.GameLogicManager;
import game.SettingsManager;
import game.UserProfileState;
import game.sound.SoundManager;

import javax.swing.*;
import java.awt.*;

//======================================================================================================================
// 메인프레임
//======================================================================================================================
public class MainFrame extends JFrame {


    private final JLayeredPane layeredPane;

    public static final String TAG_MENU = "MENU";
    public static final String TAG_SUB_MENU = "SUB_MENU";
    public static final String TAG_MULTI_LOBBY = "MULTI_LOBBY";
    public static final String TAG_MULTI_ROOM = "MULTI_ROOM";
    public static final String TAG_GAME_SETUP = "GAME_SETUP";
    public static final String TAG_GAME = "GAME";
    public static final String TAG_GAME_OVER = "GAME_OVER";
    public static final String TAG_MULTI_GAME = "MULTI_GAME";
    public static final String TAG_MULTI_RESULT = "MULTI_RESULT";

    private static final String SUCCESS = "SUCCESS";

    private final transient PanelManager panelManager;
    private final transient PopupManager popupManager;

    private final transient NetworkConnection networkConnection;

    public MainFrame(NetworkConnection networkConnection,
                     SettingsManager settings,
                     GameLogicManager gameLogicManager)
    {
        this.networkConnection = networkConnection;

        try
        {
            settings.load();
        }
        catch (Exception e)
        {
            System.err.println("설정로딩실패" + e.getMessage());
        }

        SoundManager.getInstance().init(settings);

        setTitle("테트리스");

        java.net.URL appIcon =
                getClass().getResource("/game/asset/tetrisLogo.jpg");

        if (appIcon != null)
            setIconImage(new ImageIcon(appIcon).getImage());

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setSize(1280, 720);
        setMinimumSize(new Dimension(800, 600));
        setLocationRelativeTo(null);

        layeredPane = new JLayeredPane();
        layeredPane.setLayout(new LayoutManager()
        {
            @Override
            public void addLayoutComponent(String name, Component comp)
            {
                // 별도의 컴포넌트 등록 정보가 필요하지 않음.
            }

            @Override
            public void removeLayoutComponent(Component comp)
            {
                // 별도로 관리하는 컴포넌트 정보가 없음.
            }

            @Override
            public Dimension preferredLayoutSize(Container parent)
            { return parent.getSize(); }

            @Override
            public Dimension minimumLayoutSize(Container parent)
            { return parent.getSize(); }

            @Override
            public void layoutContainer(Container parent)
            {
                int w = parent.getWidth();
                int h = parent.getHeight();

                for (Component c : parent.getComponents())
                    c.setBounds(0, 0, w, h);
            }
        });

        panelManager = new PanelManager(this, gameLogicManager);

        layeredPane.add(
                panelManager.getMainPanel(),
                JLayeredPane.DEFAULT_LAYER);

        popupManager = new PopupManager(
                this, settings, layeredPane, panelManager);

        add(layeredPane);

        panelManager.showScreen(TAG_MENU);

        SoundManager.getInstance().installButtonSounds(layeredPane);
    }

    public void tick()
    {
        tickConnection();
        panelManager.tick();
    }

    public NetworkConnection getNetworkConnection()
    { return networkConnection; }

    public void connectServer()
    { networkConnection.connect(SERVER_HOST, SERVER_PORT); }

    public void disconnectServer()
    {
        networkConnection.disconnect();
        resetUserProfile();
    }
    public static final String SERVER_HOST = configuredServerHost();
    public static final int SERVER_PORT = configuredServerPort();


    public PopupManager getPopupManager()
    { return popupManager; }

    public PanelManager getPanelManager()
    { return panelManager; }

    private static String configuredServerHost() {
        String host = System.getProperty("tetris.server.host");
        if (host == null || host.trim().isEmpty()) host = System.getenv("TETRIS_SERVER_HOST");
        return host == null || host.trim().isEmpty() ? "20.196.201.100" : host.trim();
    }

    private static int configuredServerPort() {
        String portValue = System.getProperty("tetris.server.port");
        if (portValue == null || portValue.trim().isEmpty()) portValue = System.getenv("TETRIS_SERVER_PORT");
        if (portValue == null || portValue.trim().isEmpty()) return 5000;
        try {
            int port = Integer.parseInt(portValue.trim());
            return port >= 1 && port <= 65535 ? port : 5000;
        } catch (NumberFormatException ignored) {
            return 5000;
        }
    }
    public UserProfileState getUserProfile()
    { return profile; }

    public void resetUserProfile()
    { profile = UserProfileState.empty(); }
    public void tickConnection()
    {
        popupManager.getAuthPopup().tickConnection();

        if (networkConnection.isClosed())
            disconnectServer();
    }









    // NetworkManager에 있던 패킷 받는 책임, 임시로 MainFrame에 작성
    private transient UserProfileState profile = UserProfileState.empty();
    public void setMyNickname(String nickname) { profile = profile.withNickname(nickname == null ? "" : nickname); }
    public String getMyNickname() { return profile.getNickname(); }

    public void onLogin(String isSuccess, String nickname, String failReason)
    {
        if (SUCCESS.equals(isSuccess))
        {
            setMyNickname(nickname);
            NetworkHandler.getInstance().requestUserInfo();
            NetworkHandler.getInstance().requestRoomList();
        }

        popupManager.getAuthPopup().onLogin(isSuccess, failReason);
    }

    public void onChangeNick(
            String isSuccess, String nickname, String failReason)
    {
        if (!SUCCESS.equals(isSuccess))
        {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                    popupManager.getProfilePopup(), failReason, "닉네임 변경 실패",
                    JOptionPane.WARNING_MESSAGE));
            return;
        }

        setMyNickname(nickname);
        popupManager.getProfilePopup().refreshData();
    }

    public void onProfilePic(
            String isSuccess, String base64Image, String failReason)
    {
        if (!SUCCESS.equals(isSuccess))
        {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                    popupManager.getProfilePopup(), failReason, "프로필 사진 변경 실패",
                    JOptionPane.WARNING_MESSAGE));
            return;
        }

        try
        {
            byte[] image =
                    game.profile.ProfileImageCodec.decodeFromServer(base64Image);

            profile = profile.withProfileImage(image);
        }
        catch (IllegalArgumentException | java.io.IOException e)
        {
            e.printStackTrace();
        }

        popupManager.getProfilePopup().refreshData();
    }
    public void onUserInfo(UserProfileState updatedProfile)
    {
        if (updatedProfile != null)
            profile = updatedProfile;

        popupManager.getProfilePopup().refreshData();
        popupManager.getShopPopup().onUserInfo();
    }

}