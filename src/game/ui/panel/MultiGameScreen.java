package game.ui.panel;

import game.Network.NetworkHandler;
import game.GameLogicManager;
import game.tetris.Tetris;
import game.ui.common.UIUtils;
import game.ui.common.ResponsiveGridLayout;
import game.ui.common.MultiGameMode;
import game.ui.panel.MultiRoomPanel.SlotType;

import javax.swing.*;
import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

//======================================================================================================================
// 멀티플레이 화면 구현
//======================================================================================================================
public class MultiGameScreen extends JPanel {
    private static final int PANEL_GAP = 4;

    private static final Color BACKGROUND = new Color(24, 24, 32);
    private static final Color TEXT = new Color(230, 230, 235);
    private static final String HIDE_CHAT = "채팅 숨기기";

    private final transient Consumer<String> onFinished;
    private final transient Runnable onLeaveRequested;
    private final transient Runnable onSettingsRequested;
    private final transient GameLogicManager gameLogicManager;
    private boolean running;

    private final Map<Integer, Tetris> allGames = new HashMap<>();

    private final SlotType[] slotTypes = new SlotType[4];
    private final String[] playerNames = new String[4];

    private final JPanel gridPanel;
    private final JPanel standingsRows = new JPanel();
    private final JLabel modeStatus = new JLabel("", SwingConstants.CENTER);
    private final JTextArea chatArea = new JTextArea();
    private final JTextField chatField = new JTextField();
    private final JPanel playArea = new JPanel(new BorderLayout(4, 0));
    private final JPanel chatPanel;
    private final JButton chatToggleButton;

    private MultiGameMode mode = MultiGameMode.TIME_ATTACK;
    private long standingsVersion;

    public MultiGameScreen(Consumer<String> onFinished,
                           GameLogicManager gameLogicManager,
                           Runnable onLeaveRequested,
                           Runnable onSettingsRequested)
    {
        this.onFinished = onFinished;
        this.gameLogicManager = gameLogicManager;
        this.onLeaveRequested = onLeaveRequested;
        this.onSettingsRequested = onSettingsRequested;
        setBackground(BACKGROUND);
        setLayout(new BorderLayout());
        setFocusable(true);

        gridPanel = new JPanel(new ResponsiveGridLayout(4, 1, 220, PANEL_GAP, 0));
        gridPanel.setOpaque(false);
        modeStatus.setForeground(TEXT);
        modeStatus.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));

        JButton leaveButton = UIUtils.createDangerButton("방 나가기");
        leaveButton.setPreferredSize(new Dimension(142, 38));
        leaveButton.setMaximumSize(new Dimension(142, 38));
        leaveButton.setFocusable(false);
        leaveButton.addActionListener(e -> leaveGame());
        chatToggleButton = UIUtils.createSecondaryButton(HIDE_CHAT);
        chatToggleButton.setPreferredSize(new Dimension(120, 38));
        chatToggleButton.setFocusable(false);
        chatToggleButton.addActionListener(e -> toggleChatPanel());
        JButton settingsButton = UIUtils.createSecondaryButton("설정");
        settingsButton.setPreferredSize(new Dimension(92, 38));
        settingsButton.setFocusable(false);
        settingsButton.addActionListener(e -> {
            if (this.onSettingsRequested != null) this.onSettingsRequested.run();
        });
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
        header.add(leaveButton, BorderLayout.WEST);
        header.add(modeStatus, BorderLayout.CENTER);
        JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        headerActions.setOpaque(false);
        headerActions.add(chatToggleButton);
        headerActions.add(settingsButton);
        header.add(headerActions, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        playArea.setOpaque(false);
        playArea.add(gridPanel, BorderLayout.CENTER);
        chatPanel = createChatPanel();
        playArea.add(chatPanel, BorderLayout.EAST);
        add(playArea, BorderLayout.CENTER);
    }

    public void startMultiGame(int mySlotIndex, boolean isHost, SlotType[] slots, int level, String modeLabel) {
        startMultiGame(mySlotIndex, isHost, slots, null, level, modeLabel);
    }

    public void startMultiGame(int mySlotIndex, boolean isHost,
                               SlotType[] slots, String[] nicknames,
                               int level, String modeLabel)
    {
        stop();
        initializeChat();

        mode = MultiGameMode.fromLabel(modeLabel);
        allGames.putAll(gameLogicManager.startMultiGame(
                mySlotIndex, isHost, slots, level, modeLabel));

        initializePlayerNames(nicknames);
        modeStatus.setText(mode.getLabel());

        initializeGamePanels(mySlotIndex, slots);
        refreshGameUI();

        running = true;
    }

    private void initializeChat()
    {
        chatPanel.setVisible(true);
        chatToggleButton.setText(HIDE_CHAT);
        chatArea.setText("");
    }

    private void initializePlayerNames(String[] nicknames)
    {
        java.util.Arrays.fill(playerNames, "");

        if (nicknames != null)
        {
            System.arraycopy(nicknames, 0, playerNames, 0,
                    Math.min(nicknames.length, playerNames.length));
        }
    }

    private void initializeGamePanels(int mySlotIndex, SlotType[] slots)
    {
        gridPanel.setLayout(
                new ResponsiveGridLayout(4, 1, 220, PANEL_GAP, 0));

        for (int i = 0; i < 4; i++)
        {
            slotTypes[i] = slots[i];

            Tetris game = allGames.get(i);

            if (game == null)
                continue;

            MultiGameBoardPanel panel = new MultiGameBoardPanel(game);
            String name = resolvePlayerName(i, mySlotIndex, slots[i]);

            gridPanel.add(playerColumn(name, panel, i));
        }
    }

    private String resolvePlayerName(int slot, int mySlotIndex,
                                     SlotType slotType)
    {
        String name = playerNames[slot] == null
                ? "" : playerNames[slot].trim();

        if (name.isEmpty())
        {
            if (slotType == SlotType.BOT)
                return "AI 봇 " + slot;

            if (slot == mySlotIndex)
                return "나";

            return (slot + 1) + "P 플레이어";
        }

        if (slot == mySlotIndex)
            return name + " (나)";

        return name;
    }

    private void refreshGameUI()
    {
        updateStandings();
        standingsVersion = gameLogicManager.getStandingsVersion();

        gridPanel.revalidate();
        gridPanel.repaint();
        requestFocusInWindow();
    }


    public void tick()
    {
        if (!running)
        {
            return;
        }
        if (gameLogicManager.isMultiResultReady())
        {
            String result = gameLogicManager.getMatchResultPacket();
            stop();
            if (onFinished != null && result != null)
            {
                onFinished.accept(result);
            }
            return;
        }
        long version = gameLogicManager.getStandingsVersion();
        if (version != standingsVersion)
        {
            updateStandings();
            standingsVersion = version;
        }
        updateModeStatus();
        repaint();
    }

    private void updateModeStatus()
    {
        if (gameLogicManager.isTimeExpired())
        {
            modeStatus.setText("시간 종료 · 결과 집계 중");
        }
        else if (gameLogicManager.isWaitingForServerResult())
        {
            modeStatus.setText("결과 확인 중");
        }
        else if (mode == MultiGameMode.TIME_ATTACK
                && gameLogicManager.getCountdownRemaining() == 0)
        {
            modeStatus.setText("시간전 · 남은 시간 "
                    + gameLogicManager.getTimeRemainingSeconds() + "초");
        }
        else
        {
            modeStatus.setText(mode.getLabel());
        }
    }

    public void stop()
    {
        running = false;
        allGames.clear();
        gridPanel.removeAll();
        gameLogicManager.stopMultiGame();
    }

    private JPanel createChatPanel() {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setPreferredSize(new Dimension(250, 0));
        panel.setMinimumSize(new Dimension(220, 0));
        panel.setBackground(UIUtils.COLOR_SURFACE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtils.COLOR_BORDER),
                BorderFactory.createEmptyBorder(6, 8, 8, 8)));
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setBackground(UIUtils.COLOR_BACKGROUND);
        chatArea.setForeground(Color.WHITE);
        chatArea.setFont(UIUtils.getFont(Font.PLAIN, 13f));
        JScrollPane scroll = new JScrollPane(chatArea);
        scroll.setBorder(BorderFactory.createLineBorder(UIUtils.COLOR_BORDER));
        chatField.addActionListener(e -> sendChatMessage());
        chatField.setBackground(UIUtils.COLOR_SURFACE_RAISED);
        chatField.setForeground(UIUtils.COLOR_TEXT);
        chatField.setCaretColor(UIUtils.COLOR_ACCENT);
        chatField.setFont(UIUtils.getFont(Font.PLAIN, 13f));
        JButton send = UIUtils.createSecondaryButton("전송");
        send.setPreferredSize(new Dimension(72, 36));
        send.addActionListener(e -> sendChatMessage());
        JPanel input = new JPanel(new BorderLayout(4, 0));
        input.setOpaque(false);
        input.add(chatField, BorderLayout.CENTER);
        input.add(send, BorderLayout.EAST);
        panel.add(createStandingsPanel(), BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(input, BorderLayout.SOUTH);
        return panel;
    }

    private void updateStandings() {
        List<Integer> participants = gameLogicManager.getStandingSlots();
        standingsRows.removeAll();
        for (int index = 0; index < participants.size(); index++) {
            int slot = participants.get(index);
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(false);
            row.setBorder(BorderFactory.createEmptyBorder(2, 3, 2, 3));
            JLabel rank = new JLabel((index + 1) + "위", SwingConstants.LEFT);
            rank.setForeground(index == 0 ? new Color(255, 207, 82) : UIUtils.COLOR_MUTED);
            rank.setFont(UIUtils.getFont(Font.BOLD, 12f));
            String name = playerNames[slot] == null || playerNames[slot].trim().isEmpty()
                    ? (slotTypes[slot] == SlotType.BOT ? "AI 봇 " + slot : (slot + 1) + "P 플레이어")
                    : playerNames[slot];
            JLabel player = new JLabel(name + (gameLogicManager.isEliminated(slot) ? " · 탈락" : ""));
            player.setForeground(gameLogicManager.isEliminated(slot) ? UIUtils.COLOR_MUTED : UIUtils.COLOR_TEXT);
            player.setFont(UIUtils.getBodyFont(Font.PLAIN, 12f));
            JLabel score = new JLabel(String.format("%,d점 · %d줄", gameLogicManager.getStatus(slot).getScore(), gameLogicManager.getStatus(slot).getLines()),
                    SwingConstants.RIGHT);
            score.setForeground(UIUtils.COLOR_TEXT);
            score.setFont(UIUtils.getBodyFont(Font.BOLD, 11f));
            JPanel identity = new JPanel(new BorderLayout(6, 0));
            identity.setOpaque(false);
            identity.add(rank, BorderLayout.WEST);
            identity.add(player, BorderLayout.CENTER);
            row.add(identity, BorderLayout.CENTER);
            row.add(score, BorderLayout.EAST);
            standingsRows.add(row);
        }
        standingsRows.revalidate();
        standingsRows.repaint();
    }

    private JPanel createStandingsPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 3));
        panel.setBackground(UIUtils.COLOR_BACKGROUND);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtils.COLOR_BORDER),
                BorderFactory.createEmptyBorder(5, 6, 5, 6)));
        JLabel heading = new JLabel("실시간 순위");
        heading.setForeground(UIUtils.COLOR_ACCENT);
        heading.setFont(UIUtils.getFont(Font.BOLD, 12f));
        standingsRows.setLayout(new BoxLayout(standingsRows, BoxLayout.Y_AXIS));
        standingsRows.setOpaque(false);
        panel.add(heading, BorderLayout.NORTH);
        panel.add(standingsRows, BorderLayout.CENTER);
        return panel;
    }

    private void sendChatMessage() {
        String message = chatField.getText().trim();
        if (message.isEmpty()) return;
        StringBuilder safe = new StringBuilder(Math.min(200, message.length()));
        for (int i = 0; i < message.length() && safe.length() < 200; i++) {
            char ch = message.charAt(i);
            if (!Character.isISOControl(ch) && ch != '|') safe.append(ch);
        }
        if (safe.length() > 0) NetworkHandler.getInstance().requestChat("ROOM", safe.toString());
        chatField.setText("");
    }

    private void appendChat(String sender, String message) {
        chatArea.append("[" + sender + "] " + message + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    private void leaveGame() {
        if (onLeaveRequested != null) {
            onLeaveRequested.run();
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this, "진행 중인 게임에서 나갈까요?", "게임 나가기",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        confirmLeaveGame();
    }

    private void toggleChatPanel() {
        boolean show = !chatPanel.isVisible();
        chatPanel.setVisible(show);
        chatToggleButton.setText(show ? HIDE_CHAT : "채팅 보기");
        playArea.revalidate();
        playArea.repaint();
    }

    public void confirmLeaveGame()
    {
        if (!running)
        {
            return;
        }
        gameLogicManager.requestLeaveMultiGame();
        stop();
        if (onFinished != null)
        {
            onFinished.accept("LEFT_GAME");
        }
    }

    private JComponent playerColumn(String name, MultiGameBoardPanel panel, int slot) {
        JPanel column = new JPanel(new BorderLayout(0, 2)) {
            @Override
            protected void paintChildren(Graphics graphics) {
                super.paintChildren(graphics);
                if (!gameLogicManager.isEliminated(slot)) return;
                Graphics2D g = (Graphics2D) graphics.create();
                g.setColor(new Color(18, 20, 26, 175));
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g.setColor(new Color(220, 225, 235));
                g.setFont(UIUtils.getFont(Font.BOLD, 22f));
                String label = "탈락";
                FontMetrics metrics = g.getFontMetrics();
                g.drawString(label, (getWidth() - metrics.stringWidth(label)) / 2,
                        (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
                g.dispose();
            }
        };
        column.setOpaque(true);
        column.setBackground(UIUtils.COLOR_SURFACE);
        column.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtils.COLOR_BORDER),
                BorderFactory.createEmptyBorder(2, 2, 2, 2)));
        JLabel label = new JLabel(name, SwingConstants.CENTER);
        label.setForeground(TEXT);
        label.setFont(UIUtils.getFont(Font.BOLD, 15f));
        column.add(label, BorderLayout.NORTH);
        column.add(panel, BorderLayout.CENTER);
        column.setMinimumSize(new Dimension(1, 1));
        return column;
    }

    @Override
    protected void paintChildren(Graphics graphics) {
        super.paintChildren(graphics);
        long remainingNanos = gameLogicManager.getCountdownRemaining();
        if (remainingNanos <= 0 || allGames.isEmpty()) return;
        int count = (int) Math.ceil(remainingNanos / 1_000_000_000.0);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int box = Math.min(190, Math.max(130, Math.min(getWidth(), getHeight()) / 3));
        int x = (getWidth() - box) / 2;
        int y = (getHeight() - box) / 2;
        g.setColor(new Color(8, 10, 16, 205));
        g.fillRoundRect(x, y, box, box, 36, 36);
        g.setColor(new Color(255, 205, 90));
        g.setStroke(new BasicStroke(3f));
        g.drawRoundRect(x, y, box, box, 36, 36);
        g.setFont(UIUtils.getFont(Font.BOLD, box * 0.56f));
        String text = Integer.toString(count);
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(text, x + (box - metrics.stringWidth(text)) / 2,
                y + (box - metrics.getHeight()) / 2 + metrics.getAscent());
        g.dispose();
    }

    public void onUpdateRemoteBoard(int roomSlot, String boardSnapshot)
    { gameLogicManager.onUpdateRemoteBoard(roomSlot, boardSnapshot); }

    public void onUpdatePlayerStats(int roomSlot, int score, int lines)
    { gameLogicManager.onUpdatePlayerStats(roomSlot, score, lines); }

    public void onGameOver(int roomSlot)
    { gameLogicManager.onGameOver(roomSlot); }

    public void onMatchResult(String packet)
    { gameLogicManager.onMatchResult(packet); }

    public void onChat(String sender, String message)
    {
        if (!running)
            return;

        appendChat(sender, message);
    }
}
