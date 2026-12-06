import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

public class TetrisServer
{
    private final Map<String, User> users = new HashMap<>();
    private final Map<Integer, Room> rooms = new LinkedHashMap<>();
    private final Set<Client> clients = new HashSet<>();
    private int nextRoomId = 1;

    public static void main(String[] args) throws IOException
    {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 5000;
        String host = args.length > 1 ? args[1] : "127.0.0.1";
        TetrisServer server = new TetrisServer();
        server.users.put("test1", new User("1234", "test1"));
        server.users.put("test2", new User("1234", "test2"));
        server.run(host, port);
    }

    private void run(String host, int port) throws IOException
    {
        try (ServerSocket server = new ServerSocket())
        {
            server.bind(new InetSocketAddress(host, port));
            System.out.println("Listening: " + host + ":" + port);

            while (true)
            {
                Socket socket = server.accept();
                try
                {
                    Client client = new Client(socket);
                    synchronized (this) { clients.add(client); }
                    new Thread(() -> listen(client)).start();
                }
                catch (IOException e)
                { socket.close(); }
            }
        }
    }

    private void listen(Client c)
    {
        try
        {
            String packet;
            while ((packet = c.reader.readLine()) != null)
                handle(c, packet);
        }
        catch (IOException e)
        { System.err.println("Client disconnected"); }
        finally
        {
            try { c.socket.close(); }
            catch (IOException ignored) {}
            disconnect(c);
        }
    }

    // One lock protects shared state. Socket writes also happen here.
    private synchronized void handle(Client c, String packet)
    {
        String[] t = packet.split("\\|", -1);
        if (!t[0].equals("REQ_BOARD_SYNC") && !t[0].equals("REQ_PLAYER_STATS"))
            System.out.println("Received: " + t[0]);
        try
        {
            if (c.user == null && !t[0].equals("REQ_LOGIN")
                    && !t[0].equals("REQ_REGISTER"))
                return;

            switch (t[0])
            {
                // Account
                case "REQ_LOGIN" -> login(c, t[1], t[2]);
                case "REQ_REGISTER" -> register(c, t[1], t[2], t[3]);
                case "REQ_USER_INFO" -> sendUserInfo(c);
                case "REQ_CHANGE_NICK" -> changeNick(c, t[1]);
                case "REQ_PIC_PROFILE" -> changePicture(c, t[1]);

                // Room
                case "REQ_ROOM_LIST" -> sendRoomList(c);
                case "REQ_CREATE_ROOM" -> createRoom(c, t[1], t[2]);
                case "REQ_JOIN_ROOM" -> joinRoom(c, Integer.parseInt(t[1]));
                case "REQ_LEAVE_ROOM" -> leaveRoom(c);
                case "REQ_SLOT_CHANGE" -> changeSlot(c,
                        Integer.parseInt(t[1]), t[2]);
                case "REQ_TOGGLE_READY" -> toggleReady(c);
                case "REQ_START_GAME" -> startGame(c);
                case "REQ_ADD_BOT" -> changeSlot(c,
                        Integer.parseInt(t[1]), "BOT");
                case "REQ_REMOVE_BOT" -> changeSlot(c,
                        Integer.parseInt(t[1]), "EMPTY");
                case "REQ_SET_SLOT_LOCKED" -> changeSlot(c,
                        Integer.parseInt(t[1]),
                        Boolean.parseBoolean(t[2]) ? "CLOSED" : "EMPTY");
                case "REQ_CHANGE_TITLE" -> changeRoomTitle(c, t[1]);
                case "REQ_CHANGE_SETTINGS" -> changeRoomMode(c, t[1]);

                // Chat
                case "REQ_CHAT" -> chat(c, packet.split("\\|", 3)[2]);

                // Game
                case "REQ_BOARD_SYNC" -> boardSync(c,
                        Integer.parseInt(t[1]), t[2]);
                case "REQ_PLAYER_STATS", "REQ_GAME_OVER",
                     "REQ_MATCH_WIN", "REQ_TIME_RESULT" -> gameReport(c,
                        t[0], Integer.parseInt(t[1]),
                        Integer.parseInt(t[2]), Integer.parseInt(t[3]));

                // Card
                case "REQ_BUY_CARD" -> buyCard(c, t[1]);
                case "REQ_EQUIP_CARD" -> equipCard(c, t[1]);
                default -> System.err.println("Unknown command: " + t[0]);
            }
        }
        catch (IllegalArgumentException | IndexOutOfBoundsException e)
        { System.err.println("Invalid packet: " + t[0]); }
    }

    // ==================== Account ====================

    private void register(Client c, String id, String pw, String nick)
    {
        if (!validField(id) || pw.isEmpty() || !validField(nick)
                || nick.equals("FAIL") || users.containsKey(id)
                || nicknameUsed(nick, null))
        {
            c.send("RES_REGISTER|FAIL|이미 존재하거나 잘못된 계정입니다.");
            return;
        }

        users.put(id, new User(pw, nick));
        c.send("RES_REGISTER|SUCCESS|");
    }

    private void login(Client c, String id, String pw)
    {
        User user = users.get(id);
        if (user == null || !user.password.equals(pw) || c.user != null)
        {
            c.send("RES_LOGIN|FAIL||아이디 또는 비밀번호가 올바르지 않습니다.");
            return;
        }
        for (Client other : clients)
        {
            if (other.user == user)
            {
                c.send("RES_LOGIN|FAIL||이미 로그인된 계정입니다.");
                return;
            }
        }

        c.user = user;
        c.send("RES_LOGIN|SUCCESS|" + user.nickname + "|");
        sendRoomList(c);
    }

    private void sendUserInfo(Client c)
    {
        User u = c.user;
        c.send("RES_USER_INFO|" + u.nickname + "|" + u.money
                + "|" + u.playCount + "|" + u.createdAt + "|" + u.skin
                + "|1|" + (u.cards.contains("SILVER") ? 1 : 0)
                + "|" + (u.cards.contains("GOLD") ? 1 : 0)
                + "|" + (u.cards.contains("PLATINUM") ? 1 : 0)
                + "|" + u.picture);
    }

    private void changeNick(Client c, String nick)
    {
        if (!validField(nick) || nick.equals("FAIL")
                || nicknameUsed(nick, c.user))
        {
            c.send("RES_CHANGE_NICK|FAIL||사용할 수 없는 닉네임입니다.");
            return;
        }
        c.user.nickname = nick;
        c.send("RES_CHANGE_NICK|SUCCESS|" + nick + "|");
        if (c.room != null) sendRoomInfo(c.room);
        refreshRoomLists();
    }

    private void changePicture(Client c, String image)
    {
        try
        {
            if (Base64.getDecoder().decode(image).length == 0)
                throw new IllegalArgumentException();
        }
        catch (IllegalArgumentException e)
        {
            c.send("RES_PIC_PROFILE|FAIL||잘못된 이미지 데이터입니다.");
            return;
        }
        c.user.picture = image;
        c.send("RES_PIC_PROFILE|SUCCESS|" + image + "|");
    }

    private boolean nicknameUsed(String nick, User except)
    {
        for (User user : users.values())
            if (user != except && user.nickname.equals(nick)) return true;
        return false;
    }

    // ==================== Room ====================

    private void sendRoomList(Client c)
    {
        StringBuilder packet = new StringBuilder("RES_ROOM_LIST");
        for (Room r : rooms.values())
        {
            if (r.playing) continue;
            packet.append("|").append(r.id).append(",")
                  .append(r.title).append(",")
                  .append(r.host.user.nickname).append(",")
                  .append(r.mode).append(",").append(r.countPlayers());
        }
        c.send(packet.toString());
    }

    private void refreshRoomLists()
    {
        for (Client c : clients)
            if (c.user != null && c.room == null) sendRoomList(c);
    }

    private void createRoom(Client c, String title, String mode)
    {
        if (c.room != null || !validField(title) || !validMode(mode))
        {
            c.send("RES_CREATE_ROOM|FAIL|-1|방을 만들 수 없습니다.");
            return;
        }
        Room r = new Room(nextRoomId++, c, title, mode);
        rooms.put(r.id, r);
        r.slots[0].client = c;
        r.slots[0].type = "HUMAN";
        r.slots[0].ready = true;
        c.room = r;
        c.slot = 0;
        c.send("RES_CREATE_ROOM|SUCCESS|" + r.id + "|");
        sendRoomInfo(r);
        refreshRoomLists();
    }

    private void joinRoom(Client c, int id)
    {
        Room r = rooms.get(id);
        if (c.room == null && r != null && !r.playing)
        {
            for (int i = 0; i < r.slots.length; i++)
            {
                Slot s = r.slots[i];
                if (!s.type.equals("EMPTY")) continue;
                s.type = "HUMAN";
                s.client = c;
                s.ready = false;
                c.room = r;
                c.slot = i;
                c.send("RES_JOIN_ROOM|SUCCESS|" + id + "|" + i + "|");
                sendRoomInfo(r);
                refreshRoomLists();
                return;
            }
        }
        c.send("RES_JOIN_ROOM|FAIL|-1|-1|입장할 수 없는 방입니다.");
    }

    private void leaveRoom(Client c)
    {
        Room r = c.room;
        if (r == null) return;

        // Temporary policy: close the whole room if the host leaves.
        if (r.host == c)
        {
            rooms.remove(r.id);
            for (Slot s : r.slots)
            {
                if (s.client == null) continue;
                s.client.room = null;
                s.client.slot = -1;
                if (s.client != c) s.client.send("RES_ROOM_CLOSED");
            }
        }
        else
        {
            int slot = c.slot;
            c.room = null;
            c.slot = -1;
            if (r.playing)
            {
                // Keep the departed player's results until this match ends.
                Slot s = r.slots[slot];
                s.departedName = c.user.nickname;
                s.client = null;
                s.done = true;
                s.out = true;
                broadcast(r, "RES_GAME_OVER|" + slot);
                checkFinished(r);
            }
            else
            {
                r.slots[slot] = new Slot();
                sendRoomInfo(r);
            }
        }
        refreshRoomLists();
    }

    private synchronized void disconnect(Client c)
    {
        clients.remove(c);
        leaveRoom(c);
    }

    private void changeSlot(Client c, int index, String type)
    {
        Room r = c.room;
        if (r == null || r.host != c || r.playing
                || index < 0 || index >= 4) return;
        if (r.slots[index].type.equals("HUMAN")) return;
        if (!Set.of("EMPTY", "BOT", "CLOSED").contains(type)) return;

        Slot s = new Slot();
        s.type = type;
        s.ready = type.equals("BOT");
        r.slots[index] = s;
        sendRoomInfo(r);
        refreshRoomLists();
    }

    private void toggleReady(Client c)
    {
        Room r = c.room;
        if (r == null || r.playing) return;
        Slot s = r.slots[c.slot];
        s.ready = !s.ready;
        broadcast(r, "RES_READY_TOGGLE|" + c.slot + "|" + s.ready);
    }

    private void changeRoomTitle(Client c, String title)
    {
        Room r = c.room;
        if (r == null || r.host != c || r.playing || !validField(title))
            return;
        r.title = title;
        sendRoomInfo(r);
        refreshRoomLists();
    }

    private void changeRoomMode(Client c, String mode)
    {
        Room r = c.room;
        if (r == null || r.host != c || r.playing || !validMode(mode))
            return;
        r.mode = mode;
        sendRoomInfo(r);
        refreshRoomLists();
    }

    private void sendRoomInfo(Room r)
    {
        StringBuilder packet = new StringBuilder("RES_ROOM_INFO|")
                .append(r.id).append("|").append(r.title).append("|")
                .append(r.mode).append("|").append(r.host.user.nickname);
        for (int i = 0; i < 4; i++)
        {
            Slot s = r.slots[i];
            String skin = s.client == null ? "WHITE" : s.client.user.skin;
            packet.append("|").append(s.type).append("|")
                  .append(s.nickname(i)).append("|").append(s.ready)
                  .append("|").append(skin);
        }
        packet.append("|HOST_SLOT|").append(r.host.slot);
        broadcast(r, packet.toString());
    }

    private void startGame(Client c)
    {
        Room r = c.room;
        if (r == null || r.host != c || r.playing) return;
        for (Slot s : r.slots)
        {
            if (s.client != null && s.client != c && !s.ready)
            {
                c.send("RES_CHAT|SYSTEM|모두가 준비해야 시작할 수 있습니다");
                return;
            }
        }
        for (Slot s : r.slots)
        {
            s.score = 0;
            s.lines = 0;
            s.out = false;
            s.done = false;
        }
        r.playing = true;
        broadcast(r, "RES_START_GAME");
        refreshRoomLists();
    }

    // ==================== Chat ====================

    private void chat(Client c, String message)
    {
        if (c.room != null)
            broadcast(c.room, "RES_CHAT|" + c.user.nickname + "|" + message);
    }

    // ==================== Game ====================

    private void boardSync(Client c, int slot, String board)
    {
        Room r = c.room;
        if (!ownsSlot(c, slot)) return;
        broadcast(r, "RES_BOARD_SYNC|" + slot + "|" + board);
    }

    private boolean ownsSlot(Client c, int slot)
    {
        Room r = c.room;
        if (r == null || !r.playing || slot < 0 || slot >= 4) return false;
        Slot s = r.slots[slot];
        return !s.done && (s.client == c
                || (r.host == c && s.type.equals("BOT")));
    }

    private void gameReport(Client c, String cmd, int slot, int score, int lines)
    {
        if (!ownsSlot(c, slot) || score < 0 || lines < 0) return;
        Room r = c.room;
        Slot s = r.slots[slot];
        s.score = score;
        s.lines = lines;
        broadcast(r, "RES_PLAYER_STATS|" + slot + "|" + score + "|" + lines);

        switch (cmd)
        {
            case "REQ_GAME_OVER" -> {
                s.out = true;
                s.done = true;
                broadcast(r, "RES_GAME_OVER|" + slot);
                checkFinished(r);
            }
            case "REQ_MATCH_WIN" -> {
                if (!r.timeAttack() && lines >= 40) finish(r, slot);
            }
            case "REQ_TIME_RESULT" -> {
                if (r.timeAttack())
                {
                    s.done = true;
                    checkFinished(r);
                }
            }
        }
    }

    private void checkFinished(Room r)
    {
        int active = 0;
        int survivor = -1;
        for (int i = 0; i < 4; i++)
        {
            Slot s = r.slots[i];
            if (s.isPlayer() && !s.done)
            {
                active++;
                survivor = i;
            }
        }
        if (r.timeAttack())
        {
            if (active == 0) finish(r, bestScore(r));
        }
        else if (active == 0 || (active == 1 && r.countPlayers() > 1))
            finish(r, survivor);
    }

    private int bestScore(Room r)
    {
        int winner = -1;
        int bestScore = -1;
        int bestLines = -1;
        boolean tie = false;
        for (int i = 0; i < 4; i++)
        {
            Slot s = r.slots[i];
            if (!s.isPlayer()) continue;
            if (s.score > bestScore
                    || (s.score == bestScore && s.lines > bestLines))
            {
                winner = i;
                bestScore = s.score;
                bestLines = s.lines;
                tie = false;
            }
            else if (s.score == bestScore && s.lines == bestLines) tie = true;
        }
        return tie ? -1 : winner;
    }

    private void finish(Room r, int winner)
    {
        if (!r.playing) return;
        r.playing = false;

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < 4; i++)
            if (r.slots[i].isPlayer()) order.add(i);

        order.sort((a, b) -> {
            if (a.equals(b)) return 0;
            if (a == winner) return -1;
            if (b == winner) return 1;
            int cmp = Integer.compare(r.slots[b].score, r.slots[a].score);
            return cmp != 0 ? cmp
                    : Integer.compare(r.slots[b].lines, r.slots[a].lines);
        });

        // The existing result UI reads winner at 1, records from 7.
        // The exact meanings of fields 2..6 are unknown; placeholders.
        StringBuilder packet = new StringBuilder("RES_MATCH_RESULT|")
                .append(winner).append("|0|0|0|0|0");
        for (int rank = 0; rank < order.size(); rank++)
        {
            int i = order.get(rank);
            Slot s = r.slots[i];
            int place = rank + 1;
            if (winner < 0 && r.timeAttack() && rank > 0)
            {
                Slot previous = r.slots[order.get(rank - 1)];
                if (s.score == previous.score && s.lines == previous.lines)
                    place = rankOf(r, order, rank);
            }
            packet.append("|").append(s.type).append(",")
                  .append(s.nickname(i)).append(",").append(s.score)
                  .append(",").append(s.lines).append(",").append(place)
                  .append(",0,")
                  .append(s.client == null ? "" : s.client.user.picture);
            if (s.client != null)
            {
                s.client.user.playCount++;
                s.client.user.money += i == winner ? 1000 : 100;
            }
        }
        broadcast(r, packet.toString());
        for (int i = 0; i < 4; i++)
        {
            Slot s = r.slots[i];
            if (s.type.equals("HUMAN") && s.client == null)
                r.slots[i] = new Slot();
            else if (s.client != null) s.ready = s.client == r.host;
        }
        sendRoomInfo(r);
        refreshRoomLists();
    }

    private int rankOf(Room r, List<Integer> order, int rank)
    {
        Slot s = r.slots[order.get(rank)];
        while (rank > 0)
        {
            Slot previous = r.slots[order.get(rank - 1)];
            if (s.score != previous.score || s.lines != previous.lines) break;
            rank--;
        }
        return rank + 1;
    }

    // ==================== Card ====================

    private void buyCard(Client c, String value)
    {
        String card = value.toUpperCase(Locale.ROOT);
        int price = switch (card)
        {
            case "WHITE" -> 1000;
            case "SILVER" -> 3000;
            case "GOLD" -> 5000;
            case "PLATINUM" -> 10000;
            default -> -1;
        };
        if (price < 0 || c.user.money < price || c.user.cards.contains(card))
        {
            c.send("RES_BUY_CARD|FAIL|");
            return;
        }
        c.user.money -= price;
        c.user.cards.add(card);
        c.send("RES_BUY_CARD|SUCCESS|");
        sendUserInfo(c);
    }

    private void equipCard(Client c, String value)
    {
        String card = value.toUpperCase(Locale.ROOT);
        if (!c.user.cards.contains(card))
        {
            c.send("RES_EQUIP_CARD|FAIL|");
            return;
        }
        c.user.skin = card;
        c.send("RES_EQUIP_CARD|SUCCESS|");
        sendUserInfo(c);
        if (c.room != null) sendRoomInfo(c.room);
    }

    // ==================== Helpers ====================

    private void broadcast(Room r, String packet)
    {
        for (Slot s : r.slots)
            if (s.client != null) s.client.send(packet);
    }

    private boolean validField(String value)
    {
        return !value.isBlank() && !value.contains(",")
                && !value.contains("|") && !value.contains("\r")
                && !value.contains("\n");
    }

    private boolean validMode(String mode)
    { return mode.equals("시간전 (90초)") || mode.equals("클래식 (40줄)"); }

    // Small state-only classes for this standalone prototype.
    private static class Client
    {
        final Socket socket;
        final BufferedReader reader;
        final PrintWriter writer;
        User user;
        Room room;
        int slot = -1;

        Client(Socket socket) throws IOException
        {
            this.socket = socket;
            reader = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.UTF_8));
            writer = new PrintWriter(new OutputStreamWriter(
                    socket.getOutputStream(), StandardCharsets.UTF_8), true);
        }

        void send(String packet)
        { writer.println(packet); }
    }

    private static class User
    {
        final String password; // Dummy credentials only, not production auth.
        final String createdAt = LocalDate.now().toString();
        final Set<String> cards = new HashSet<>(Set.of("WHITE"));
        String nickname;
        String skin = "WHITE";
        String picture = "";
        int money = 10000;
        int playCount;

        User(String password, String nickname)
        {
            this.password = password;
            this.nickname = nickname;
        }
    }

    private static class Room
    {
        final int id;
        final Client host;
        final Slot[] slots = { new Slot(), new Slot(), new Slot(), new Slot() };
        String title;
        String mode;
        boolean playing;

        Room(int id, Client host, String title, String mode)
        {
            this.id = id;
            this.host = host;
            this.title = title;
            this.mode = mode;
        }

        boolean timeAttack()
        { return mode.equals("시간전 (90초)"); }

        int countPlayers()
        {
            int count = 0;
            for (Slot s : slots) if (s.isPlayer()) count++;
            return count;
        }
    }

    private static class Slot
    {
        String type = "EMPTY";
        Client client;
        String departedName = "";
        boolean ready;
        boolean out;
        boolean done;
        int score;
        int lines;

        boolean isPlayer()
        { return type.equals("HUMAN") || type.equals("BOT"); }

        String nickname(int index)
        {
            if (client != null) return client.user.nickname;
            if (type.equals("BOT")) return "BOT " + index;
            return departedName;
        }
    }
}
