package game.tetris.tetromino;

final class TetrominoShapeData
{
    private static final int SIZE = 4;

    // 최중요 API!!!!!!!!!!!!!!!!!!!!
    static TetrominoEnum[][] getShape(TetrominoEnum type, RotationState rotation)
    {
        TetrominoEnum[][][] data;

        switch (type)
        {
            case Z_SHAPE:
                data = Z;
                break;
            case S_SHAPE:
                data = S;
                break;
            case LINE_SHAPE:
                data = I;
                break;
            case T_SHAPE:
                data = T;
                break;
            case SQUARE_SHAPE:
                data = O;
                break;
            case L_SHAPE:
                data = L;
                break;
            case MIRRORED_L_SHAPE:
                data = J;
                break;
            case NO_SHAPE:
                return grid(
                        TetrominoEnum.NO_SHAPE,
                        "....", "....", "....", "....");
            default:
                throw new IllegalArgumentException();
        }

        int index;

        switch (rotation)
        {
            case SPAWN:
                index = 0;
                break;
            case RIGHT:
                index = 1;
                break;
            case REVERSE:
                index = 2;
                break;
            case LEFT:
                index = 3;
                break;
            default:
                throw new IllegalArgumentException();
        }

        return copyOf(data[index]);
    }


    // Z
    private static final TetrominoEnum[][][] Z = {
            grid(TetrominoEnum.Z_SHAPE,
                    "XX..",
                    ".XX.",
                    "....",
                    "...."),

            grid(TetrominoEnum.Z_SHAPE,
                    "..X.",
                    ".XX.",
                    ".X..",
                    "...."),

            grid(TetrominoEnum.Z_SHAPE,
                    "....",
                    "XX..",
                    ".XX.",
                    "...."),

            grid(TetrominoEnum.Z_SHAPE,
                    ".X..",
                    "XX..",
                    "X...",
                    "....")
    };

    // S
    private static final TetrominoEnum[][][] S = {
            grid(TetrominoEnum.S_SHAPE,
                    ".XX.",
                    "XX..",
                    "....",
                    "...."),

            grid(TetrominoEnum.S_SHAPE,
                    ".X..",
                    ".XX.",
                    "..X.",
                    "...."),

            grid(TetrominoEnum.S_SHAPE,
                    "....",
                    ".XX.",
                    "XX..",
                    "...."),

            grid(TetrominoEnum.S_SHAPE,
                    "X...",
                    "XX..",
                    ".X..",
                    "....")
    };

    // I
    private static final TetrominoEnum[][][] I = {
            grid(TetrominoEnum.LINE_SHAPE,
                    "....",
                    "XXXX",
                    "....",
                    "...."),

            grid(TetrominoEnum.LINE_SHAPE,
                    "..X.",
                    "..X.",
                    "..X.",
                    "..X."),

            grid(TetrominoEnum.LINE_SHAPE,
                    "....",
                    "....",
                    "XXXX",
                    "...."),

            grid(TetrominoEnum.LINE_SHAPE,
                    ".X..",
                    ".X..",
                    ".X..",
                    ".X..")
    };

    // T
    private static final TetrominoEnum[][][] T = {
            grid(TetrominoEnum.T_SHAPE,
                    ".X..",
                    "XXX.",
                    "....",
                    "...."),

            grid(TetrominoEnum.T_SHAPE,
                    ".X..",
                    ".XX.",
                    ".X..",
                    "...."),

            grid(TetrominoEnum.T_SHAPE,
                    "....",
                    "XXX.",
                    ".X..",
                    "...."),

            grid(TetrominoEnum.T_SHAPE,
                    ".X..",
                    "XX..",
                    ".X..",
                    "....")
    };

    // O
    private static final TetrominoEnum[][][] O = {
            grid(TetrominoEnum.SQUARE_SHAPE,
                    ".XX.",
                    ".XX.",
                    "....",
                    "...."),

            grid(TetrominoEnum.SQUARE_SHAPE,
                    ".XX.",
                    ".XX.",
                    "....",
                    "...."),

            grid(TetrominoEnum.SQUARE_SHAPE,
                    ".XX.",
                    ".XX.",
                    "....",
                    "...."),

            grid(TetrominoEnum.SQUARE_SHAPE,
                    ".XX.",
                    ".XX.",
                    "....",
                    "....")
    };

    // L
    private static final TetrominoEnum[][][] L = {
            grid(TetrominoEnum.L_SHAPE,
                    "..X.",
                    "XXX.",
                    "....",
                    "...."),

            grid(TetrominoEnum.L_SHAPE,
                    ".X..",
                    ".X..",
                    ".XX.",
                    "...."),

            grid(TetrominoEnum.L_SHAPE,
                    "....",
                    "XXX.",
                    "X...",
                    "...."),

            grid(TetrominoEnum.L_SHAPE,
                    "XX..",
                    ".X..",
                    ".X..",
                    "....")
    };

    // J
    private static final TetrominoEnum[][][] J = {
            grid(TetrominoEnum.MIRRORED_L_SHAPE,
                    "X...",
                    "XXX.",
                    "....",
                    "...."),

            grid(TetrominoEnum.MIRRORED_L_SHAPE,
                    ".XX.",
                    ".X..",
                    ".X..",
                    "...."),

            grid(TetrominoEnum.MIRRORED_L_SHAPE,
                    "....",
                    "XXX.",
                    "..X.",
                    "...."),

            grid(TetrominoEnum.MIRRORED_L_SHAPE,
                    ".X..",
                    ".X..",
                    "XX..",
                    "....")
    };




    // 2차원 배열 복사
    private static TetrominoEnum[][] copyOf(TetrominoEnum[][] source)
    {
        TetrominoEnum[][] result =
                new TetrominoEnum[source.length][];

        for (int y = 0; y < source.length; y++)
        {
            result[y] = source[y].clone();
        }

        return result;
    }

    // 문자열을 4×4 배열로 변환
    private static TetrominoEnum[][] grid(
            TetrominoEnum type,
            String... rows)
    {
        if (rows.length != SIZE)
            throw new IllegalArgumentException();

        TetrominoEnum[][] result =
                new TetrominoEnum[SIZE][SIZE];

        for (int y = 0; y < SIZE; y++)
        {
            if (rows[y].length() != SIZE)
                throw new IllegalArgumentException();

            for (int x = 0; x < SIZE; x++)
            {
                char cell = rows[y].charAt(x);

                if (cell == 'X')
                    result[y][x] = type;
                else if (cell == '.')
                    result[y][x] = TetrominoEnum.NO_SHAPE;
                else
                    throw new IllegalArgumentException();
            }
        }

        return result;
    }
}