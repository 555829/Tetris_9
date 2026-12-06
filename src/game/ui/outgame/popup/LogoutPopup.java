package game.ui.outgame.popup;

import game.ui.MainFrame;

public class LogoutPopup extends ConfirmPopup
{
    public LogoutPopup(MainFrame mainFrame)
    {
        super(
                "정말 로그아웃하시겠습니까?",
                () -> logout(mainFrame),
                () -> mainFrame.getPopupManager().hideLogoutPopup());
    }

    private static void logout(MainFrame mainFrame)
    {
        mainFrame.disconnectServer();
        mainFrame.getPopupManager().hideLogoutPopup();
        mainFrame.getPanelManager().showScreen(MainFrame.TAG_MENU);
    }
}