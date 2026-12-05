package game.tetris.input;

import game.sound.SoundManager;
import game.tetris.flow.TetrisFlow;

public class InputHandler {
    private final InputTranslator input;
    private final TetrisFlow gameFlow;
    // 이동 키를 길게 누른 것으로 판정할 때까지 키를 눌러야 하는 시간
    private int DAS = 10;
    //  이동 키를 길게 눌렀을 때 블록이 다음 칸으로 이동할 때까지 걸리는 시간
    private int ARR = 3;

    private int horizontalFrames;
    private int heldDirection;


    // 소프트 드롭 관련
    private static final int SOFT_DROP_INTERVAL = 2; //TODO: 사람이 바이브 보면서 조정
    private int softDropFrames;

    public InputHandler(InputTranslator input, TetrisFlow gameFlow)
    {
        this.input = input;
        this.gameFlow = gameFlow;
    }

    // 정지 상태에서도 처리해야 하는 입력
    // true : 입력을 받고 게임 상태가 변경되었으니 이번 프레임 tick 취소
    public boolean tickSystem()
    {
        if (!gameFlow.areSystemControlsEnabled())
        {
            return false;
        }

        if (input.getKeyDown(InputEnum.MENU))
        {
            gameFlow.openMenu();
            playMoveSound();
            reset();
            return true;
        }

        if (input.getKeyDown(InputEnum.PAUSE)
                && !gameFlow.isGameOver())
        {
            gameFlow.togglePause();
            playMoveSound();
            reset();
            return true;
        }

        return false;
    }

    // 게임 플레이 중 사용하는 입력
    // true : 입력을 받고 블록 상태가 변경되었으니 이번 프레임 tick 취소
    public boolean tickGameplay()
    {
        if (input.getKeyDown(InputEnum.CATCH))
        {
            if (gameFlow.catchKicked())
            {
                playMoveSound();
                reset();
                return true;
            }
        }

        if (input.getKeyDown(InputEnum.HOLD))
        {
            if (gameFlow.hold())
            {
                playMoveSound();
                reset();
                return true;
            }
        }

        if (input.getKeyDown(InputEnum.DROP_DOWN))
        {
            if (gameFlow.hardDrop())
            {
                playMoveSound();
                reset();
                return true;
            }
        }

        handleHorizontal();
        handleRotation();
        handleSoftDrop();

        return false;
    }

    // 입력 반복 상태 초기화 (키 누른 시간 초기화)
    public void reset()
    {
        horizontalFrames = 0;
        heldDirection = 0;
        softDropFrames = 0;
    }

    private void playMoveSound()
    {
        if (input.isKeyboardInput())
        {
            SoundManager.getInstance().playMove();
        }
    }
    private void handleHorizontal()
    {
        boolean left = input.getKey(InputEnum.LEFT);
        boolean right = input.getKey(InputEnum.RIGHT);

        int direction = 0;

        if (left && !right)
            direction = -1;
        else if (right && !left)
            direction = 1;

        // 양쪽을 동시에 누르거나 모두 떼면 정지
        if (direction == 0)
        {
            heldDirection = 0;
            horizontalFrames = 0;
            return;
        }

        // 새 방향 입력이면 즉시 한 칸 이동
        if (direction != heldDirection)
        {
            gameFlow.moveHorizontal(direction);

            heldDirection = direction;
            horizontalFrames = 0;
            return;
        }

        // 유지 입력: DAS 이후 ARR 간격으로 반복
        horizontalFrames++;

        if (horizontalFrames < DAS)
            return;

        //ARR이 0이면 즉시 끝까지 이동
        if (ARR == 0)
        {
            if (horizontalFrames == DAS)
            {
                while (gameFlow.moveHorizontal(direction))
                {}
            }
            return;
        }
        if ((horizontalFrames - DAS) % ARR == 0)
        {
            gameFlow.moveHorizontal(direction);
        }
    }
    private void handleRotation()
    {
        if (input.getKeyDown(InputEnum.ROTATE))
        {
            if (gameFlow.rotateRight())
            {
                playMoveSound();
            }
        }
    }
    private void handleSoftDrop()
    {
        if (!input.getKey(InputEnum.ONE_LINE_DOWN))
        {
            softDropFrames = 0;
            return;
        }

        if (input.getKeyDown(InputEnum.ONE_LINE_DOWN))
        {
            if (gameFlow.softDrop())
            {
                playMoveSound();
            }

            softDropFrames = 0;
            return;
        }

        softDropFrames++;

        if (softDropFrames >= SOFT_DROP_INTERVAL)
        {
            gameFlow.softDrop();
            softDropFrames = 0;
        }
    }
}
