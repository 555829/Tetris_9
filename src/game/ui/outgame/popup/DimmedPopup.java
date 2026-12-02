package game.ui.outgame.popup;

import javax.swing.*;
import java.awt.*;

//======================================================================================================================
// 팝업 공통 바탕: 뒤 화면을 반투명하게 어둡게 덮음
//======================================================================================================================
public abstract class DimmedPopup extends JPanel {
    private final Color dimColor;

    protected DimmedPopup(int dimAlpha) {
        dimColor = new Color(0, 0, 0, dimAlpha);
        setOpaque(false);
    }

    @Override //팝업 띄웠을때 뒤에 반투명 배경효과 주는코드
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.setColor(dimColor);
        g.fillRect(0, 0, getWidth(), getHeight());
    }
}