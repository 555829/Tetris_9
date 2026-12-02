package game.ui.outgame.popup;

import game.ui.MainFrame;

//======================================================================================================================
// 게임 종료 팝업
//======================================================================================================================
public class ExitPopup extends ConfirmPopup {
    public ExitPopup(MainFrame mainFrame) {
        super("정말 종료하시겠습니까?", () -> System.exit(0), mainFrame::hideExitPopup);
    }
}