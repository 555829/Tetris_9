package game;

import game.Network.NetworkHandler;
import game.tetris.Tetris;
import game.tetris.TetrisStatus;
import game.tetris.board.BoardSnapshotCodec;
import game.tetris.input.InputSourceType;
import game.tetris.tetrominoQueue.PieceGenerator_7Bag;
import game.tetris.tetrominoQueue.TetrominoQueue;
import game.ui.GameMode;
import game.ui.GameResult;
import game.ui.multigame.MultiGameMode;
import game.ui.outgame.MultiRoomPanel.SlotType;

import java.util.*;


// Tetris 객체 관리
public class GameLogicManager
{
    private static final int GAME_OVER_HOLD_FRAMES = 120;
    private static final long TIME_RESULT_GRACE_NANOS = 1_000_000_000L;

    private enum Session { NONE, LOCAL, MULTI }

    private final SettingsManager settings;
    private Session session = Session.NONE;
    private final Map<Integer, Tetris> games = new LinkedHashMap<>();
    private final Map<Integer, Tetris> localGames = new LinkedHashMap<>();

    private boolean gameplayEnded;
    private int finishedFrames;

    private GameMode localMode;
    private int winner;
    private GameResult localResult;

    private MultiGameMode multiMode;
    private final boolean[] eliminated = new boolean[4];
    private final int[] eliminationOrder = new int[4];
    private int eliminationCounter;
    private int syncTick;
    private int statsSyncTick;
    private long countdownEndsAtNanos;
    private boolean waitingForServerResult;
    private boolean winnerRequestSent;
    private boolean timeResultsPending;
    private boolean timeResultsSent;
    private long timeResultsSendAtNanos;
    private String matchResultPacket;
    private boolean multiResultReady;
    private long standingsVersion;

    public GameLogicManager(SettingsManager settings)
    { this.settings = settings; }

    private void begin(Session next)
    {
        if (session != Session.NONE)
        {
            throw new IllegalStateException("Another game is active");
        }
        session = next;
        gameplayEnded = false;
        finishedFrames = 0;
    }

    private Tetris createGame(int slot, InputSourceType inputType,
                                     int level, boolean systemControls)
    {
        Tetris game = new Tetris(inputType,
                new TetrominoQueue(new PieceGenerator_7Bag()),
                level, settings);
        game.setSystemControlsEnabled(systemControls);
        games.put(slot, game);
        return game;
    }

    public List<Tetris> startLocalGame(GameMode mode, int level)
    {
        begin(Session.LOCAL);
        localMode = mode;
        winner = -1;
        localResult = null;
        InputSourceType[] players = mode.getPlayers();
        for (int i = 0; i < players.length; i++)
        {
            localGames.put(i, createGame(i, players[i], level, true));
        }
        return List.copyOf(games.values());
    }

    public Map<Integer, Tetris> startMultiGame(int mySlotIndex,
                                                      boolean isHost,
                                                      SlotType[] slots,
                                                      int level,
                                                      String modeLabel)
    {
        begin(Session.MULTI);
        multiMode = MultiGameMode.fromLabel(modeLabel);
        countdownEndsAtNanos = System.nanoTime() + 3_000_000_000L;
        syncTick = 0;
        statsSyncTick = 0;
        eliminationCounter = 0;
        waitingForServerResult = false;
        winnerRequestSent = false;
        timeResultsPending = false;
        timeResultsSent = false;
        matchResultPacket = null;
        multiResultReady = false;
        Arrays.fill(eliminationOrder, 0);
        standingsVersion++;

        for (int i = 0; i < 4; i++)
        {
            eliminated[i] = !isParticipant(slots[i]);
            if (eliminated[i])
            {
                continue;
            }
            boolean local = i == mySlotIndex
                    || (isHost && slots[i] == SlotType.BOT);
            InputSourceType type = InputSourceType.KEYBOARD_2;
            if (i == mySlotIndex)
            {
                type = InputSourceType.KEYBOARD_1;
            }
            else if (local)
            {
                type = InputSourceType.AI;
            }
            Tetris game = createGame(i, type, level, false);
            if (local)
            {
                localGames.put(i, game);
            }
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(games));
    }

    public void stopLocalGame()
    {
        if (session == Session.LOCAL)
        {
            stop();
        }
    }

    public void stopMultiGame()
    {
        if (session == Session.MULTI)
        {
            stop();
        }
    }

    private void stop()
    {
        for (Tetris game : games.values())
        {
            game.close();
        }
        games.clear();
        localGames.clear();
        session = Session.NONE;
    }

    public void tick()
    {
        switch (session)
        {
            case LOCAL -> tickLocalGame();
            case MULTI -> tickMultiGame(System.nanoTime());
            case NONE -> { }
        }
    }

    private void tickLocalGame()
    {
        if (gameplayEnded)
        {
            if (localResult == null && ++finishedFrames >= GAME_OVER_HOLD_FRAMES)
            {
                Tetris player = games.get(0);
                localResult = new GameResult(localMode, winner,
                        player.getStatus().getScore(), player.getStatus().getLevel(), player.getStatus().getLines());
            }
            return;
        }
        boolean someonePaused = false;
        for (Tetris game : localGames.values())
        {
            if (isHalted(game))
            {
                someonePaused = true;
                break;
            }
        }
        for (Tetris game : localGames.values())
        {
            if (!someonePaused || isHalted(game))
            {
                game.tick();
            }
        }
        gameplayEnded = checkLocalFinished();
    }

    private static boolean isHalted(Tetris game)
    { return game.getStatus().isPaused() || game.getStatus().isMenuOpen(); }

    private boolean checkLocalFinished()
    {
        if (!localMode.isVersus())
        {
            return games.get(0).getStatus().isGameOver();
        }
        boolean anyOver = false;
        int survivor = -1;
        for (Map.Entry<Integer, Tetris> entry : games.entrySet())
        {
            if (entry.getValue().getStatus().isGameOver())
            {
                anyOver = true;
            }
            else if (survivor == -1)
            {
                survivor = entry.getKey();
            }
        }
        if (anyOver)
        {
            winner = survivor;
        }
        return anyOver;
    }

    public GameResult getLocalResult()
    { return session == Session.LOCAL ? localResult : null; }

    public void closeLocalMenu()
    {
        if (session != Session.LOCAL)
        {
            return;
        }
        for (Tetris game : games.values())
        {
            if (game.getStatus().isMenuOpen())
            {
                game.openMenu();
            }
        }
    }

    private void tickMultiGame(long now)
    {
        if (getCountdownRemaining(now) > 0)
            return;

        if (trySendTimeResults(now))
            return;

        if (gameplayEnded)
        {
            updateMultiResultReady();
            return;
        }

        if (tryFinishTimeAttack(now))
            return;

        for (Map.Entry<Integer, Tetris> entry : localGames.entrySet())
        {
            int slot = entry.getKey();

            if (eliminated[slot])
                continue;

            tickMultiPlayer(slot, entry.getValue());
        }

        syncTick++;
        statsSyncTick++;

        checkMultiFinished();
    }

    private boolean trySendTimeResults(long now)
    {
        if (!timeResultsPending || timeResultsSent
                || now < timeResultsSendAtNanos)
            return false;

        for (Map.Entry<Integer, Tetris> entry : localGames.entrySet())
        {
            int slot = entry.getKey();
            Tetris game = entry.getValue();

            if (!eliminated[slot])
            {
                NetworkHandler.getInstance().requestTimeResult(slot,
                        game.getStatus().getScore(),
                        game.getStatus().getLines());
            }
        }

        timeResultsSent = true;
        return true;
    }

    private void updateMultiResultReady()
    {
        if (!waitingForServerResult && !multiResultReady
                && ++finishedFrames >= GAME_OVER_HOLD_FRAMES)
        {
            multiResultReady = true;
        }
    }

    private boolean tryFinishTimeAttack(long now)
    {
        long elapsed = now - countdownEndsAtNanos;

        if (multiMode != MultiGameMode.TIME_ATTACK
                || elapsed < multiMode.getTimeLimitSec() * 1_000_000_000L)
            return false;

        timeResultsPending = true;
        timeResultsSendAtNanos = now + TIME_RESULT_GRACE_NANOS;
        waitingForServerResult = true;
        gameplayEnded = true;

        return true;
    }

    private void tickMultiPlayer(int slot, Tetris game)
    {
        game.tick();

        syncPlayerState(slot, game);
        checkPlayerFinished(slot, game);
    }

    private void syncPlayerState(int slot, Tetris game)
    {
        if (syncTick % 3 == 0)
        {
            NetworkHandler.getInstance().requestBoardSync(slot,
                    BoardSnapshotCodec.encode(game));
        }

        if (statsSyncTick % 15 == 0)
        {
            standingsVersion++;

            NetworkHandler.getInstance().requestPlayerStats(slot,
                    game.getStatus().getScore(),
                    game.getStatus().getLines());
        }
    }

    private void checkPlayerFinished(int slot, Tetris game)
    {
        if (game.getStatus().isGameOver())
        {
            eliminate(slot);

            NetworkHandler.getInstance().requestGameOver(slot,
                    game.getStatus().getScore(),
                    game.getStatus().getLines());
        }
        else if (multiMode == MultiGameMode.CLASSIC_40
                && game.getStatus().getLines() >= multiMode.getTargetLines()
                && !winnerRequestSent)
        {
            winnerRequestSent = true;
            waitingForServerResult = true;
            gameplayEnded = true;

            NetworkHandler.getInstance().requestMatchWin(slot,
                    game.getStatus().getScore(),
                    game.getStatus().getLines());
        }
    }

    private void checkMultiFinished()
    {
        int total = games.size();
        int active = 0;
        for (int slot : games.keySet())
        {
            if (!eliminated[slot])
            {
                active++;
            }
        }
        if (multiMode != MultiGameMode.TIME_ATTACK
                && ((total > 1 && active <= 1) || (total == 1 && active == 0)))
        {
            waitingForServerResult = true;
            gameplayEnded = true;
        }
    }

    private boolean isParticipant(SlotType type)
    {
        return type == SlotType.HUMAN  ||  type == SlotType.BOT;
    }

    private void eliminate(int slot)
    {
        if (!eliminated[slot])
        {
            eliminated[slot] = true;
            eliminationOrder[slot] = ++eliminationCounter;
            standingsVersion++;
        }
    }

    public void onUpdateRemoteBoard(int slot, String snapshot)
    {
        if (session != Session.MULTI || localGames.containsKey(slot))
        {
            return;
        }
        Tetris game = games.get(slot);
        if (game != null)
        {
            game.applyBoardSnapshot(snapshot);
        }
    }

    public void onUpdatePlayerStats(int slot, int score, int lines)
    {
        if (session != Session.MULTI || !games.containsKey(slot)
                || localGames.containsKey(slot)
                || score < 0 || lines < 0)
        {
            return;
        }

        games.get(slot).applyRemoteStats(score, lines);
        standingsVersion++;
    }

    public void onGameOver(int slot)
    {
        if (session != Session.MULTI || !games.containsKey(slot))
        {
            return;
        }
        eliminate(slot);
        games.get(slot).markGameOver();
    }

    public void onMatchResult(String packet)
    {
        if (session != Session.MULTI)
        {
            return;
        }
        matchResultPacket = packet;
        waitingForServerResult = false;
        gameplayEnded = true;
        finishedFrames = 0;
        multiResultReady = false;
        NetworkHandler.getInstance().requestUserInfo();
    }

    public void requestLeaveMultiGame()
    {
        if (session != Session.MULTI)
        {
            return;
        }
        for (Map.Entry<Integer, Tetris> entry : localGames.entrySet())
        {
            if (!eliminated[entry.getKey()])
            {
                Tetris game = entry.getValue();
                NetworkHandler.getInstance().requestGameOver(entry.getKey(),
                        game.getStatus().getScore(), game.getStatus().getLines());
            }
        }
        NetworkHandler.getInstance().requestLeaveRoom();
    }

    public boolean isMultiResultReady()
    { return session == Session.MULTI && multiResultReady; }

    public String getMatchResultPacket()
    { return matchResultPacket; }

    public long getCountdownRemaining()
    {return getCountdownRemaining(System.nanoTime());}
    private long getCountdownRemaining(long now)
    {return Math.max(0, countdownEndsAtNanos - now);}

    public long getTimeRemainingSeconds()
    {
        long elapsed = Math.max(0,
                System.nanoTime() - countdownEndsAtNanos);

        return Math.max(0, multiMode.getTimeLimitSec()
                - elapsed / 1_000_000_000L);
    }

    public boolean isTimeExpired()
    { return timeResultsPending; }

    public boolean isWaitingForServerResult()
    { return waitingForServerResult; }

    public boolean isEliminated(int slot)
    { return eliminated[slot]; }

    public long getStandingsVersion()
    { return standingsVersion; }

    public List<Integer> getStandingSlots()
    {
        List<Integer> slots = new ArrayList<>(games.keySet());
        slots.sort(this::compareStandingSlots);
        return slots;
    }

    private int compareStandingSlots(int first, int second)
    {
        if (eliminated[first] != eliminated[second])
        {
            return eliminated[first] ? 1 : -1;
        }
        if (eliminated[first] && eliminationOrder[first] != eliminationOrder[second])
        {
            return Integer.compare(eliminationOrder[second], eliminationOrder[first]);
        }TetrisStatus a = getStatus(first);
        TetrisStatus b = getStatus(second);

        int lines = Integer.compare(b.getLines(), a.getLines());

        if (lines != 0)
        {
            return lines;
        }

        int score = Integer.compare(b.getScore(), a.getScore());

        return score != 0 ? score : Integer.compare(first, second);
    }
    public TetrisStatus getStatus(int slot)
    {
        return games.get(slot).getStatus();
    }
}
