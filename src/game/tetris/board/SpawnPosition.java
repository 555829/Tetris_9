package game.tetris.board;

import game.tetris.tetromino.TetrominoEnum;
import game.tetris.tetromino.TetrominoShape;

public final class SpawnPosition {
    public final TetrominoShape shape;
    public final int x;
    public final int y;

    private SpawnPosition(TetrominoShape shape, int x, int y) {
        this.shape = shape;
        this.x = x;
        this.y = y;
    }

    public static SpawnPosition find(
            int width, int height, TetrominoEnum type)
    {
        TetrominoShape shape = new TetrominoShape(type);

        for (int rotation = 0; rotation < 4;
             rotation++, shape = shape.rotateRight())
        {
            ShapeBounds bounds = getShapeBounds(shape);

            if (bounds.maxX < 0)
                return null;

            if (!bounds.fits(width, height))
                continue;

            return createSpawnPosition(shape, bounds, width, height);
        }

        return null;
    }

    private static ShapeBounds getShapeBounds(TetrominoShape shape)
    {
        ShapeBounds bounds = new ShapeBounds();

        for (int y = 0; y < TetrominoShape.SIZE; y++)
        {
            for (int x = 0; x < TetrominoShape.SIZE; x++)
            {
                if (shape.get(x, y) != TetrominoEnum.NO_SHAPE)
                    bounds.include(x, y);
            }
        }

        return bounds;
    }

    private static SpawnPosition createSpawnPosition(
            TetrominoShape shape, ShapeBounds bounds,
            int width, int height)
    {
        return new SpawnPosition(
                shape,
                (width - bounds.getWidth()) / 2 - bounds.minX,
                bounds.maxY < height ? 0 : -bounds.minY);
    }

    private static class ShapeBounds
    {
        private int minX = TetrominoShape.SIZE;
        private int maxX = -1;
        private int minY = TetrominoShape.SIZE;
        private int maxY = -1;

        private void include(int x, int y)
        {
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }

        private int getWidth()
        {
            return maxX - minX + 1;
        }

        private int getHeight()
        {
            return maxY - minY + 1;
        }

        private boolean fits(int width, int height)
        {
            return getWidth() <= width && getHeight() <= height;
        }
    }
}
