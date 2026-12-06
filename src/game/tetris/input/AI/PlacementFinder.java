package game.tetris.input.AI;

import game.tetris.board.Board;
import game.tetris.tetromino.RotationState;
import game.tetris.tetromino.TetrominoShape;

import java.util.ArrayList;
import java.util.List;

public class PlacementFinder
{
    private final PlacementPathGenerator pathGenerator;

    public PlacementFinder(PlacementPathGenerator pathGenerator)
    {
        this.pathGenerator = pathGenerator;
    }

    public PieceInfo[] getAvailablePlacements(Board board, PieceInfo piece)
    {
        List<PieceInfo> placements = new ArrayList<>();

        for (RotationState rotation : RotationState.values())
            collectPlacements(board, piece, rotation, placements);

        return placements.toArray(new PieceInfo[0]);
    }

    private void collectPlacements(
            Board board, PieceInfo piece, RotationState rotation,
            List<PieceInfo> placements)
    {
        TetrominoShape shape = new TetrominoShape(
                piece.tetromino, rotation);

        int minX = -(TetrominoShape.SIZE - 1);
        int maxX = board.getWidth() - 1;
        int minY = -(TetrominoShape.SIZE - 1);
        int maxY = board.getHeight() - 1;

        for (int y = minY; y <= maxY; y++)
        {
            for (int x = minX; x <= maxX; x++)
            {
                if (!isLandingPosition(board, shape, x, y))
                    continue;

                PieceInfo placement = createPlacement(
                        piece, rotation, x, y);

                if (pathGenerator.getPath(board, piece, placement) != null)
                    placements.add(placement);
            }
        }
    }

    private boolean isLandingPosition(
            Board board, TetrominoShape shape, int x, int y)
    {
        return board.canPlace(shape, x, y)
                && !board.canPlace(shape, x, y + 1);
    }

    private PieceInfo createPlacement(
            PieceInfo piece, RotationState rotation, int x, int y)
    {
        PieceInfo placement = new PieceInfo();

        placement.tetromino = piece.tetromino;
        placement.rotation = rotation;
        placement.x = x;
        placement.y = y;

        return placement;
    }
}