package game.tetris.tetrominoQueue;

import game.tetris.tetromino.TetrominoEnum;

import java.util.Random;

import static game.tetris.tetromino.TetrominoEnum.*;

public class PieceGenerator_Random implements PieceGenerator
{
    private final Random random = new Random();
    private TetrominoEnum[] tetroRange = {
            Z_SHAPE,
            S_SHAPE,
            LINE_SHAPE,
            T_SHAPE,
            SQUARE_SHAPE,
            L_SHAPE,
            MIRRORED_L_SHAPE
    };

    @Override
    public TetrominoEnum getPiece() {
        return tetroRange[random.nextInt(tetroRange.length)];
    }
}
