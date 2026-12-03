package game.tetris;

import game.tetris.board.ActivePiece;
import game.tetris.board.Board;
import game.tetris.flow.KickedPiece;
import game.tetris.flow.TetrisFlow;
import game.tetris.tetromino.TetrominoEnum;
import game.tetris.tetrominoQueue.TetrominoQueue;

public final class TetrisStatus
{
    private final Board board;
    private final ActivePiece activePiece;
    private final TetrisFlow flow;
    private final TetrominoQueue queue;

    TetrisStatus(Board board, ActivePiece activePiece,
                 TetrisFlow flow, TetrominoQueue queue)
    {
        this.board = board;
        this.activePiece = activePiece;
        this.flow = flow;
        this.queue = queue;
    }

    public int getWidth()
    { return board.getWidth(); }

    public int getHeight()
    { return board.getHeight(); }

    public TetrominoEnum getBoardCell(int x, int y)
    { return board.getCell(x, y); }

    public TetrominoEnum getActivePieceCell(int x, int y)
    { return activePiece.getCell(x, y); }

    public TetrominoEnum getHoldPiece()
    { return flow.getHoldPiece(); }

    public TetrominoEnum[] getNextPieces()
    { return queue.getQueue(); }

    public KickedPiece getKickedPiece()
    { return flow.getKickedPiece(); }

    public double getMorphFlashRatio()
    { return flow.getMorphFlashRatio(); }

    public boolean hasActivePiece()
    { return activePiece.hasPiece(); }

    public int getScore()
    { return flow.getScore(); }

    public int getLevel()
    { return flow.getLevel(); }

    public int getLines()
    { return flow.getLines(); }

    public boolean isGameOver()
    { return flow.isGameOver(); }

    public boolean isMenuOpen()
    { return flow.isMenuOpen(); }

    public boolean isPaused()
    { return flow.isPaused(); }
}