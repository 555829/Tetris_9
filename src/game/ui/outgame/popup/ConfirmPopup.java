package game.ui.outgame.popup;

import game.ui.common.UIUtils;

import javax.swing.*;
import java.awt.*;

//======================================================================================================================
// "정말 ~하시겠습니까?" + 예/아니오 확인 팝업의 공통 틀
// 종료·로그아웃처럼 질문과 버튼 동작만 다른 팝업은 이 클래스를 상속해서 만듦
//======================================================================================================================
public class ConfirmPopup extends DimmedPopup {
    private static final int DIM_ALPHA = 170;
    private static final Dimension BUTTON_SIZE = new Dimension(120, 45);

    public ConfirmPopup(String question, Runnable onYes, Runnable onNo) {
        super(DIM_ALPHA);
        setLayout(new GridBagLayout()); //중앙 정렬
        JPanel popupBox = UIUtils.createBasePopupBox(400, 200); //팝업 박스 사이즈 설정
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        gbc.anchor = GridBagConstraints.CENTER;
        add(popupBox, gbc);

        JLabel titleLabel = UIUtils.createLabel(question, 18f, Color.WHITE);
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
        btnPanel.setOpaque(false);
        btnPanel.add(createButton(UIUtils.createStyledButton("예"), onYes));
        btnPanel.add(createButton(UIUtils.createSecondaryButton("아니오"), onNo));

        popupBox.add(Box.createVerticalStrut(20));
        popupBox.add(titleLabel);
        popupBox.add(Box.createVerticalStrut(40));
        popupBox.add(btnPanel);
    }

    private static JButton createButton(JButton button, Runnable action) {
        button.setPreferredSize(BUTTON_SIZE);
        button.setMaximumSize(BUTTON_SIZE);
        button.addActionListener(e -> action.run());
        return button;
    }
}