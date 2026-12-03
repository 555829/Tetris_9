package game.tetris;

import game.SettingsManager;
import game.tetris.flow.TetrisFlow;
import game.tetris.input.InputHandler;
import game.tetris.input.InputSourceType;
import game.tetris.input.InputTranslator;
import game.tetris.tetromino.TetrominoEnum;
import game.tetris.tetrominoQueue.TetrominoQueue;
import game.tetris.board.*;
import game.tetris.timer.*;

// 파일 전체 역할: 테트리스 한 판의 보드, 점수, 조각 흐름과 입력 처리를 묶어 관리합니다.

// 클래스 바깥, Tetris를 필드로 가지는 상위 클래스에서 일정 시간 당 tick()을 해줘야 함.
// UI를 위한 Render의 원본 데이터 source 담당하는 메소드도 여기서 밑에 클래스들 모아서 만들기
/**
 * 테트리스 한 판의 보드, 점수, 조각 흐름과 입력 처리를 묶어 관리합니다.
 */
public class Tetris
{
    // 게임의 논리 시간(프레임) 관리
    private final timerClass timer = new timerClass();

    // 외부에서 게임의 시간 정보를 읽기 위한 인터페이스
    public final timerReader Timer = timer;

    // 실제 또는 가상 입력을 InputKey로 변환하고 입력 상태를 관리
    private final InputTranslator input;

    // 블록 생성 방식에 따라 다음 테트로미노들을 공급 및 보관
    private final TetrominoQueue queue;

    // 고정된 블록의 배치, 충돌 검사 및 라인 제거 담당
    private final Board board;

    // 현재 조작 중인 블록의 위치, 이동 및 회전 담당
    private final ActivePiece activePiece;

    // 입력을 게임 내 동작으로 변환. DAS/ARR 등의 조작 규칙 처리
    private final InputHandler inputHandler;

    // 게임 진행 규칙 관리. 중력, HOLD, 점수, 게임 상태 등 처리
    private final TetrisFlow flow;

    // 외부 공개용 클래스
    private final TetrisStatus status;

    public TetrisStatus getStatus()
    { return status; }

    public Tetris(InputSourceType inputSource, TetrominoQueue queue, int startLevel)
    {
        this(inputSource, queue, startLevel, null);
    }

    public Tetris(InputSourceType inputSource, TetrominoQueue queue, int startLevel, SettingsManager settings)
    {
        this(inputSource, queue, startLevel, settings, 10, 20);
    }

    public Tetris(InputSourceType inputSource, TetrominoQueue queue, int startLevel,
                  SettingsManager settings, int width, int height)
    {
        this.queue = queue;

        board = new Board(width, height);
        activePiece = new ActivePiece(board);
        flow = new TetrisFlow(board, activePiece, queue, timer, startLevel);
        input = new InputTranslator(inputSource, flow, settings);
        inputHandler = new InputHandler(input, flow);

        status = new TetrisStatus(board, activePiece, flow, queue);
        flow.start();
    }
    public void tick()
    {
        input.tick();

        if (inputHandler.tickSystem())
            return;

        if (!flow.isRunning())
            return;

        timer.tick();

        if (inputHandler.tickGameplay())
            return;

        if (flow.tick())
            inputHandler.reset();
    }

    public void close()
    {
        input.close();
    }
    public void markGameOver() { flow.markGameOver(); }
    public void setSystemControlsEnabled(boolean enabled){flow.setSystemControlsEnabled(enabled);}
    public boolean applyBoardSnapshot(String snapshot)
    {
        if (snapshot == null || snapshot.length() != board.getWidth() * board.getHeight()) return false;

        int shapeCount = TetrominoEnum.values().length;
        for (int i = 0; i < snapshot.length(); i++) {
            int shapeIndex = snapshot.charAt(i) - 'A';
            if (shapeIndex < 0 || shapeIndex >= shapeCount) return false;
        }

        activePiece.clear();
        return board.replaceFromSnapshot(snapshot);
    }
    public void openMenu()
    {flow.openMenu();}
    public void applyRemoteStats(int score, int lines)
    {
        flow.applyRemoteStats(score, lines);
    }
}
