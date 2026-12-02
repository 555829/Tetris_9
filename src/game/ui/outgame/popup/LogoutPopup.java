package game.ui.outgame.popup;

import game.ui.MainFrame;

//======================================================================================================================
// 로그아웃 시켜주는 팝업을 띄워줍니다
//======================================================================================================================
public class LogoutPopup extends ConfirmPopup {
    public LogoutPopup(MainFrame mainFrame) {
        super("정말 로그아웃하시겠습니까?", () -> logout(mainFrame), mainFrame::hideLogoutPopup);
    }

    private static void logout(MainFrame mainFrame) {
        mainFrame.disconnectServer();
        mainFrame.hideLogoutPopup();
        mainFrame.showScreen(MainFrame.TAG_MENU);
    }
}