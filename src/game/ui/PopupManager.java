package game.ui;

import game.SettingsManager;
import game.Network.NetworkHandler;
import game.ui.common.UIUtils;
import game.ui.panel.GameScreen;
import game.ui.popup.*;

import javax.swing.*;
import java.util.function.BiConsumer;

public class PopupManager
{
    private final MainFrame mainFrame;
    private final JLayeredPane layeredPane;

    private final SettingsPopup settingsPopup;
    private final ExitPopup exitPopup;
    private final GameMenuPopup gameMenuPopup;
    private final AuthPopup authPopup;
    private final LogoutPopup logoutPopup;
    private final ProfilePopup profilePopup;
    private final ShopPopup shopPopup;
    private final RoomLeavePopup roomLeavePopup;
    private final RoomCreatePopup roomCreatePopup;

    public PopupManager(MainFrame mainFrame,
                        SettingsManager settings,
                        JLayeredPane layeredPane,
                        PanelManager panelManager)
    {
        this.mainFrame = mainFrame;
        this.layeredPane = layeredPane;

        GameScreen gameScreen = panelManager.getGameScreen();

        settingsPopup = new SettingsPopup(mainFrame, settings);
        exitPopup = new ExitPopup(mainFrame);

        gameMenuPopup = new GameMenuPopup(
                gameScreen::closeMenu,
                gameScreen::restart,
                () -> {
                    gameScreen.stop();
                    panelManager.showGameSetup();
                });

        authPopup = new AuthPopup(mainFrame);
        logoutPopup = new LogoutPopup(mainFrame);
        profilePopup = new ProfilePopup(mainFrame);
        shopPopup = new ShopPopup(mainFrame);

        roomLeavePopup = new RoomLeavePopup(
                this::hideRoomLeavePopup);

        roomCreatePopup = new RoomCreatePopup(
                this::hideRoomCreatePopup);

        register(settingsPopup);
        register(exitPopup);
        register(gameMenuPopup);
        register(authPopup);
        register(logoutPopup);
        register(profilePopup);
        register(shopPopup);
        register(roomLeavePopup);
        register(roomCreatePopup);

        gameScreen.setMenuListener(open -> {
            if (open)
                show(gameMenuPopup);
            else
                hide(gameMenuPopup);
        });
    }


    private void register(JPanel popup)
    {
        popup.setVisible(false);
        layeredPane.add(popup, JLayeredPane.POPUP_LAYER);
    }

    private void show(JPanel popup)
    {
        UIUtils.animatePopupIn(popup);
        refresh();
    }

    private void hide(JPanel popup)
    {
        popup.setVisible(false);
        refresh();
    }

    private void refresh()
    {
        layeredPane.revalidate();
        layeredPane.repaint();
    }


    public void showSettingsPopup()
    { show(settingsPopup); }

    public void hideSettingsPopup()
    { hide(settingsPopup); }

    public void showExitPopup()
    { show(exitPopup); }

    public void hideExitPopup()
    { hide(exitPopup); }

    public void showAuthPopup()
    { show(authPopup); }

    public void hideAuthPopup()
    { hide(authPopup); }

    public void showLogoutPopup()
    { show(logoutPopup); }

    public void hideLogoutPopup()
    { hide(logoutPopup); }


    public void showProfilePopup()
    {
        requestUserInfo();

        profilePopup.refreshData();
        show(profilePopup);
        layeredPane.moveToFront(profilePopup);
        refresh();
    }

    public void hideProfilePopup()
    { hide(profilePopup); }

    public void showShopPopup()
    {
        requestUserInfo();
        show(shopPopup);
    }

    public void hideShopPopup()
    { hide(shopPopup); }


    public void showRoomLeavePopup(Runnable leaveAction)
    {
        roomLeavePopup.showPopup(leaveAction);
        layeredPane.moveToFront(roomLeavePopup);
        refresh();
    }

    public void hideRoomLeavePopup()
    {
        roomLeavePopup.hidePopup();
        refresh();
    }

    public void showRoomCreatePopup(
            BiConsumer<String, String> createAction)
    {
        roomCreatePopup.showPopup(createAction);
        layeredPane.moveToFront(roomCreatePopup);
        refresh();
    }

    public void hideRoomCreatePopup()
    {
        roomCreatePopup.hidePopup();
        refresh();
    }


    private void requestUserInfo()
    {
        if (mainFrame.getNetworkConnection().isConnected())
            NetworkHandler.getInstance().requestUserInfo();
    }


    public AuthPopup getAuthPopup()
    { return authPopup; }

    public ShopPopup getShopPopup()
    { return shopPopup; }

    public ProfilePopup getProfilePopup()
    { return profilePopup; }
}