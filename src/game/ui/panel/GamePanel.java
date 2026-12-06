package game.ui.panel;

import game.tetris.Tetris;
import game.tetris.tetromino.TetrominoEnum;
import game.tetris.tetromino.TetrominoShape;
import game.tetris.flow.KickedPiece;

import game.ui.common.UIUtils;

import javax.swing.JPanel;
import java.awt.*;
import java.util.EnumMap;
import java.util.Map;

// Tetris 게임 하나를 그리기만 하는 화면 (읽기 전용)
// 게임 상태를 바꾸지 않으므로 패널 하나당 Tetris 하나면 충분하고,
// AI 대전/2인용은 패널을 여러 개 나란히 놓기만 하면 됨
public class GamePanel extends JPanel
{
    private static final int CELL = 28;
    private static final int PREVIEW_CELL = 18;
    private static final int MARGIN = 16;
    private static final int SIDE_WIDTH = PREVIEW_CELL * TetrominoShape.SIZE + 2 * MARGIN;

    private static final Color BACKGROUND = new Color(24, 24, 32);
    private static final Color GRID = new Color(45, 45, 58);
    private static final Color TEXT = new Color(230, 230, 235);
    private static final Color KICK = new Color(255, 200, 60);
    private static final Color MORPH = new Color(120, 220, 255);

    // ordinal() 대신 enum 값으로 색을 찾음. 새 블록 모양을 추가해도 색이 밀리지 않게 하기 위함
    // (원본 Board.drawSquare는 shape.ordinal()로 색 배열을 참조했음)
    private static final Map<TetrominoEnum, Color> COLORS = new EnumMap<>(TetrominoEnum.class);
    static
    {
        COLORS.put(TetrominoEnum.Z_SHAPE, new Color(204, 102, 102));
        COLORS.put(TetrominoEnum.S_SHAPE, new Color(102, 204, 102));
        COLORS.put(TetrominoEnum.LINE_SHAPE, new Color(102, 204, 204));
        COLORS.put(TetrominoEnum.T_SHAPE, new Color(170, 102, 204));
        COLORS.put(TetrominoEnum.SQUARE_SHAPE, new Color(204, 204, 102));
        COLORS.put(TetrominoEnum.L_SHAPE, new Color(218, 140, 60));
        COLORS.put(TetrominoEnum.MIRRORED_L_SHAPE, new Color(102, 102, 204));
    }

    private final transient Tetris game;

    public GamePanel(Tetris game)
    {
        this.game = game;

        setPreferredSize(sizeFor(game.getStatus().getWidth(), game.getStatus().getHeight()));
        setBackground(BACKGROUND);
    }

    // Tetris 객체가 생기기 전에도 창 크기를 게임 화면에 맞출 수 있게 함
    public static Dimension sizeFor(int boardWidth, int boardHeight)
    {
        return new Dimension(2 * SIDE_WIDTH + boardWidth * CELL, boardHeight * CELL + 2 * MARGIN);
    }

    @Override
    protected void paintComponent(Graphics g0)
    {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        double scale = Math.min(getWidth() / (double) sizeFor(game.getStatus().getWidth(), game.getStatus().getHeight()).width,
                getHeight() / (double) sizeFor(game.getStatus().getWidth(), game.getStatus().getHeight()).height);
        if (scale <= 0 || Double.isInfinite(scale) || Double.isNaN(scale)) {
            g.dispose();
            return;
        }
        int baseWidth = sizeFor(game.getStatus().getWidth(), game.getStatus().getHeight()).width;
        int baseHeight = sizeFor(game.getStatus().getWidth(), game.getStatus().getHeight()).height;
        g.translate((getWidth() - baseWidth * scale) / 2.0, (getHeight() - baseHeight * scale) / 2.0);
        g.scale(scale, scale);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int boardX = SIDE_WIDTH;
        int boardY = MARGIN;

        drawBoard(g, boardX, boardY);
        drawHold(g, MARGIN, boardY);
        drawStats(g, MARGIN, boardY + 140);
        drawNext(g, boardX + game.getStatus().getWidth() * CELL + MARGIN, boardY);
        drawKicked(g, boardX, boardY);
        drawMorphFlash(g, boardX, boardY);
        drawOverlay(g, boardX, boardY);
        g.dispose();
    }

    private void drawBoard(Graphics2D g, int originX, int originY)
    {
        g.setColor(GRID);
        for (int y = 0; y < game.getStatus().getHeight(); y++)
            for (int x = 0; x < game.getStatus().getWidth(); x++)
                g.drawRect(originX + x * CELL, originY + y * CELL, CELL, CELL);

        for (int y = 0; y < game.getStatus().getHeight(); y++)
        {
            for (int x = 0; x < game.getStatus().getWidth(); x++)
            {
                // 떨어지는 블록은 별도 레이어에 있으므로 고정된 블록 위에 덧그려야 함
                TetrominoEnum cell = game.getStatus().getActivePieceCell(x, y);
                if (cell == TetrominoEnum.NO_SHAPE)
                    cell = game.getStatus().getBoardCell(x, y);

                if (cell != TetrominoEnum.NO_SHAPE)
                    drawCell(g, originX + x * CELL, originY + y * CELL, CELL, cell);
            }
        }
    }

    // 차여서 날아가는 블록: 칸에 맞춰 그리지 않고 실제 위치(소수점)에 그려서 부드럽게 움직이게 함
    private void drawKicked(Graphics2D g, int boardX, int boardY)
    {
        KickedPiece kicked = game.getStatus().getKickedPiece();
        if (kicked == null)
            return;

        TetrominoShape shape = kicked.getShape();
        for (int sy = 0; sy < TetrominoShape.SIZE; sy++)
        {
            for (int sx = 0; sx < TetrominoShape.SIZE; sx++)
            {
                if (shape.get(sx, sy) == TetrominoEnum.NO_SHAPE)
                    continue;

                int px = boardX + (int) Math.round((kicked.getX() + sx) * CELL);
                int py = boardY + (int) Math.round((kicked.getY() + sy) * CELL);
                drawCell(g, px, py, CELL, shape.getType());
                // 일반 블록과 구분되도록 노란 테두리
                g.setColor(KICK);
                g.drawRect(px, py, CELL - 1, CELL - 1);
            }
        }

        // 남은 시간 막대 + 안내 문구 (보드 맨 위)
        int boardWidth = game.getStatus().getWidth() * CELL;
        g.setColor(new Color(0, 0, 0, 140));
        g.fillRect(boardX, boardY, boardWidth, 30);
        g.setColor(KICK);
        g.fillRect(boardX, boardY, (int) (boardWidth * kicked.getRemainingRatio()), 5);

        String hint = "C 키로 잡기!";
        g.setFont(UIUtils.getFont(Font.BOLD, 15f));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(hint, boardX + (boardWidth - fm.stringWidth(hint)) / 2, boardY + 24);
    }

    // 모양이 바뀐 직후: 블록 위에 흰색을 덮었다가 점점 사라지게 하고, 보드 위에 안내 문구 표시
    private void drawMorphFlash(Graphics2D g, int boardX, int boardY)
    {
        double ratio = game.getStatus().getMorphFlashRatio();
        if (ratio <= 0)
            return;

        g.setColor(new Color(255, 255, 255, (int) (200 * ratio)));
        for (int y = 0; y < game.getStatus().getHeight(); y++)
            for (int x = 0; x < game.getStatus().getWidth(); x++)
                if (game.getStatus().getBoardCell(x, y) != TetrominoEnum.NO_SHAPE)
                    g.fillRect(boardX + x * CELL, boardY + y * CELL, CELL, CELL);

        int boardWidth = game.getStatus().getWidth() * CELL;
        g.setColor(new Color(0, 0, 0, 140));
        g.fillRect(boardX, boardY, boardWidth, 30);

        String hint = "모양 변경!";
        g.setColor(MORPH);
        g.setFont(UIUtils.getFont(Font.BOLD, 15f));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(hint, boardX + (boardWidth - fm.stringWidth(hint)) / 2, boardY + 21);
    }

    private void drawHold(Graphics2D g, int x, int y)
    {
        drawLabel(g, "홀드", x, y);
        drawPreview(g, game.getStatus().getHoldPiece(), x, y + 10);
    }

    private void drawNext(Graphics2D g, int x, int y)
    {
        drawLabel(g, "다음", x, y);

        TetrominoEnum[] queue = game.getStatus().getNextPieces();
        for (int i = 0; i < queue.length; i++)
            drawPreview(g, queue[i], x, y + 10 + i * (PREVIEW_CELL * 3 + 8));
    }

    private void drawStats(Graphics2D g, int x, int y)
    {
        g.setColor(TEXT);
        g.setFont(UIUtils.getFont(Font.BOLD, 13f));
        g.drawString("점수", x, y);
        g.drawString(String.valueOf(game.getStatus().getScore()), x, y + 18);
        g.drawString("레벨", x, y + 50);
        g.drawString(String.valueOf(game.getStatus().getLevel()), x, y + 68);
        g.drawString("줄", x, y + 100);
        g.drawString(String.valueOf(game.getStatus().getLines()), x, y + 118);
    }

    private void drawPreview(Graphics2D g, TetrominoEnum type, int x, int y)
    {
        if (type == null || type == TetrominoEnum.NO_SHAPE)
            return;

        TetrominoShape shape = new TetrominoShape(type);
        for (int sy = 0; sy < TetrominoShape.SIZE; sy++)
            for (int sx = 0; sx < TetrominoShape.SIZE; sx++)
                if (shape.get(sx, sy) != TetrominoEnum.NO_SHAPE)
                    drawCell(g, x + sx * PREVIEW_CELL, y + sy * PREVIEW_CELL, PREVIEW_CELL, type);
    }

    private void drawOverlay(Graphics2D g, int boardX, int boardY)
    {
        String message;
        if (game.getStatus().isGameOver())
            message = "게임 오버";
        else if (game.getStatus().isMenuOpen())
            message = "";
        else if (game.getStatus().isPaused())
            message = "일시정지";
        else
            return;

        int w = game.getStatus().getWidth() * CELL;
        int h = game.getStatus().getHeight() * CELL;
        g.setColor(new Color(0, 0, 0, 160));
        g.fillRect(boardX, boardY, w, h);

        g.setColor(TEXT);
        g.setFont(UIUtils.getFont(Font.BOLD, 26f));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(message, boardX + (w - fm.stringWidth(message)) / 2, boardY + h / 2);
    }

    private void drawLabel(Graphics2D g, String text, int x, int y)
    {
        g.setColor(TEXT);
        g.setFont(UIUtils.getFont(Font.BOLD, 13f));
        g.drawString(text, x, y);
    }

    private static void drawCell(Graphics2D g, int x, int y, int size, TetrominoEnum type)
    {
        Color base = COLORS.getOrDefault(type, Color.GRAY);
        g.setColor(base);
        g.fillRect(x + 1, y + 1, size - 2, size - 2);
        g.setColor(base.brighter());
        g.drawLine(x + 1, y + 1, x + size - 2, y + 1);
        g.drawLine(x + 1, y + 1, x + 1, y + size - 2);
        g.setColor(base.darker());
        g.drawLine(x + 1, y + size - 2, x + size - 2, y + size - 2);
        g.drawLine(x + size - 2, y + 1, x + size - 2, y + size - 2);
    }
}