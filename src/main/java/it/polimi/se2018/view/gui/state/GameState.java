package it.polimi.se2018.view.gui.state;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameBreak;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.TableCheck;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.TurnOptions;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.ViewModelVisitor;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionDuringGame;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionSetUp;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.*;
import it.polimi.se2018.model.TableText;
import it.polimi.se2018.model.card.ToolPrice;
import it.polimi.se2018.model.dice.DiceStack;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * All that this client knows about the game, without any JavaFX: the scene is drawn from here.
 * Every update stands on its own, so the events can arrive in any order, as when a player comes back.
 */
public class GameState implements ViewModelVisitor {

    private static final Notice WRONG_TABLE = new Notice("Il tavolo non coincide con quello di chi ospita: esci e rientra con lo stesso nome.", Notice.Kind.WARNING);

    private int me;
    private final List<PlayerState> players = new ArrayList<>();
    private final Set<String> offline = new HashSet<>();
    private final Set<String> lobby = new LinkedHashSet<>();

    private List<WindowState> windowChoices = List.of();
    private final List<CardState> toolCards = new ArrayList<>();
    private List<CardState> publicObjectives = List.of();
    private CardState privateObjective;
    private List<Die> draftPool = List.of();
    private final List<List<Die>> roundTrack = new ArrayList<>();

    private int turn = 1;
    private Points points;
    private Die taken;
    private int[][][] sources = {};
    private Podium podium;

    private long deadline;
    private int turnId;
    private boolean started;
    private boolean ended;
    private boolean myTurn;
    private int currentPlayer = -1;
    private Request request = Request.NONE;
    private boolean[][] cells = {};
    private int[][][] gains = {};
    private int breakOwner = GameBreak.NOBODY;
    private Set<Die> placeableDice = Set.of();
    private List<String> cardProblems = List.of();
    private int cardInUse = TurnOptions.NO_CARD;
    private TurnOptions.Back back = TurnOptions.Back.NONE;
    private boolean enough;
    private Notice notice = Notice.NOTHING;
    private TableCheck lastCheck;
    private boolean tableWrong;
    private ToolPrice[] prices; // only in the solo mode
    private int round;
    private Set<Die> allowedDice; // null if any die can be drafted

    //------------------------------------------------------------------------------------------------------------------
    // FLOW OF THE GAME
    //------------------------------------------------------------------------------------------------------------------

    public void setMe(int index) {
        me = index;
    }

    /**
     * The windows are chosen, the board can be shown.
     */
    public void start() {
        started = true;
    }

    /**
     * @param seconds time left, 0 if there is nothing to wait for.
     */
    public void setCountdown(int seconds) {
        deadline = seconds == 0 ? 0 : System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
    }

    /**
     * @param id number of the turn of this player for the server, the moves must carry it.
     */
    public void setTurnId(int id) {
        turnId = id;
    }

    public int getTurnId() {
        return turnId;
    }

    /**
     * After the end of the break the server asks again what it was asking.
     *
     * @param owner player that asked for the break, or {@link GameBreak#NOBODY}.
     */
    public void setBreak(int owner) {
        breakOwner = owner;
        request = Request.NONE;
        notice = Notice.NOTHING;
    }

    public void startMyTurn() {
        changeTurn();
        myTurn = true;
        request = Request.MOVE;
    }

    public void waitFor(int player) {
        changeTurn();
        currentPlayer = player;
    }

    private void changeTurn() {
        started = true;
        closeTurn();
        if (notice.kind() != Notice.Kind.WARNING) notice = Notice.NOTHING;
    }

    private void closeTurn() {
        myTurn = false;
        currentPlayer = -1;
        request = Request.NONE;
    }

    public void timeOver() {
        closeTurn();
        notice = new Notice("Il tempo a disposizione è scaduto: il turno è passato.", Notice.Kind.WARNING);
    }

    public void end() {
        closeTurn();
        deadline = 0;
        ended = true;
    }

    public void ask(Request newRequest) {
        request = newRequest;
    }

    /**
     * @param allowed the only dice that can be chosen, null for any.
     */
    public void askDie(List<Die> allowed) {
        ask(Request.DRAFT_DIE);
        allowedDice = allowed == null ? null : Set.copyOf(allowed);
    }

    /**
     * @param selectable  for each cell of the window of the player, true if it can be chosen.
     * @param pointsGiven for each cell, the points that the die in hand gives there. Empty if there is none.
     */
    public void askCell(boolean[][] selectable, int[][][] pointsGiven) {
        ask(Request.CELL);
        cells = selectable;
        gains = pointsGiven;
    }

    public void setOptions(TurnOptions options) {
        placeableDice = Set.copyOf(Die.listOf(options.getDice()));
        cardProblems = List.of(options.getCardProblems());
        cardInUse = options.getCardInUse();
        back = options.getBack();
        enough = options.isEnough();
    }

    /**
     * The player has answered: until the server replies there is nothing to choose.
     */
    public void answered() {
        request = Request.NONE;
        notice = Notice.NOTHING;
    }

    public void accepted(String message, boolean backToMoves) {
        notice = Notice.of(message, "Mossa eseguita.", Notice.Kind.INFO);
        if (backToMoves) backToMoves();
    }

    public void rejected(String message, boolean backToMoves) {
        notice = Notice.of(message, "La mossa non è valida.", Notice.Kind.ERROR);
        if (backToMoves) backToMoves();
    }

    private void backToMoves() {
        if (myTurn) request = Request.MOVE;
    }

    //------------------------------------------------------------------------------------------------------------------
    // UPDATES FROM THE MODEL
    //------------------------------------------------------------------------------------------------------------------

    @Override
    public void visit(UpdatePlayerConnectionSetUp event) {
        if (event.isConnected()) lobby.add(event.getNickname());
        else lobby.remove(event.getNickname());
    }

    @Override
    public void visit(UpdatePlayerConnectionDuringGame event) {
        if (event.isConnected()) {
            offline.remove(event.getName());
        } else {
            offline.add(event.getName());
        }
    }

    @Override
    public void visit(UpdateNamePlayers event) {
        String[] names = event.getPlayerNames();
        for (int i = 0; i < names.length; i++) {
            String name = names[i];
            changePlayer(i, player -> player.withName(name));
        }
    }

    @Override
    public void visit(UpdateInitDimRound event) {
        roundTrack.clear();
        for (DiceStack dice : event.getRoundTrack()) roundTrack.add(Die.listOf(dice));
    }

    @Override
    public void visit(UpdateSoloRules event) {
        prices = event.getPrices();
    }

    @Override
    public void visit(UpdateAllToolCard event) {
        toolCards.clear();
        Arrays.stream(event.getToolCard()).map(CardState::of).forEach(toolCards::add);
    }

    @Override
    public void visit(UpdateAllPublicObject event) {
        publicObjectives = Arrays.stream(event.getPublicCards()).map(CardState::of).toList();
    }

    @Override
    public void visit(UpdateSinglePrivateObject event) {
        privateObjective = CardState.of(event.getPrivateCard());
    }

    @Override
    public void visit(UpdateInitialWindowPatternCard event) {
        windowChoices = Arrays.stream(event.getInitialWindowPatternCard()).map(WindowState::of).toList();
    }

    /**
     * When a player comes back the others may not have a window yet.
     */
    @Override
    public void visit(UpdateSingleWindow event) {
        if (event.getWindowPatternCard() == null) return;
        WindowState window = WindowState.of(event.getWindowPatternCard());
        changePlayer(event.getIndexPlayer(), player -> player.withWindow(window));
    }

    @Override
    public void visit(UpdateSinglePlayerHand event) {
        List<Die> hand = Die.listOf(event.getHandPlayer());
        if (event.getIndexPlayer() == me && player(me).hand().isEmpty() && !hand.isEmpty()) taken = hand.getFirst();
        changePlayer(event.getIndexPlayer(), player -> player.withHand(hand));
    }

    @Override
    public void visit(UpdateSingleCell event) {
        if (player(event.getIndexPlayer()).window() == null) return;
        CellState cell = new CellState(Die.of(event.getDice()), event.getValueRestriction(), event.getColorRestriction());
        changePlayer(event.getIndexPlayer(),
                player -> player.withWindow(player.window().with(event.getLine(), event.getColumn(), cell)));
    }

    /**
     * The first dice are drawn when all the windows are chosen.
     */
    @Override
    public void visit(UpdateDicePool event) {
        draftPool = Die.listOf(event.getDicePool());
        if (!draftPool.isEmpty()) started = true;
    }

    /**
     * The round is read from the round track: see {@link #getRound()}.
     */
    @Override
    public void visit(UpdateInfoCurrentTurn event) {
        turn = event.getCurrentTurn();
        round = event.getCurrentRound();
    }

    @Override
    public void visit(UpdateSinglePlayerToken event) {
        changePlayer(event.getIndexInGame(), player -> player.withTokens(event.getFavorToken()));
    }

    @Override
    public void visit(UpdateSingleToolCardCost event) {
        int index = event.getIndexToolCard();
        if (index < toolCards.size()) toolCards.set(index, toolCards.get(index).withAmount(event.getCostToolCard()));
    }

    @Override
    public void visit(UpdateSingleTurnRoundTrack event) {
        while (roundTrack.size() <= event.getIndexRound()) roundTrack.add(List.of());
        roundTrack.set(event.getIndexRound(), Die.listOf(event.getRoundDice()));
    }

    @Override
    public void visit(UpdateCurrentPoint event) {
        points = Points.of(event.getInfo());
        sources = event.getSources();
    }

    @Override
    public void visit(UpdatePublicPoint event) {
        changePlayer(event.getIndexPlayer(), player -> player.withPublicPoints(event.getPoints(), event.getSources()));
    }

    @Override
    public void visit(UpdateStatPodium event) {
        draftPool = List.of(); //the last dice are on the round track
        podium = Podium.of(event.getSortedPlayer(), event::getDescription);
        for (int i = 0; i < event.getPrivateObjects().length; i++) {
            CardState secret = CardState.of(event.getPrivateObjects()[i]);
            int[] cells = event.getPrivateSources()[i];
            changePlayer(i, player -> player.withSecret(secret, cells));
        }
        end();
    }

    private void changePlayer(int index, UnaryOperator<PlayerState> change) {
        while (players.size() <= index) players.add(PlayerState.UNKNOWN);
        players.set(index, change.apply(players.get(index)));
    }

    //------------------------------------------------------------------------------------------------------------------
    // WHAT THE SCENE SHOWS
    //------------------------------------------------------------------------------------------------------------------

    /**
     * @return the only thing the player has to know to go on.
     */
    public String getPrompt() {
        if (ended) return "La partita è finita.";
        if (isOnBreak()) return breakOwner == me ? "Hai messo in pausa la partita."
                : player(breakOwner).name() + " ha messo in pausa la partita.";
        if (!started) return setUpPrompt();
        if (myTurn) return turnPrompt();
        if (currentPlayer < 0) return "Attendi il prossimo turno.";
        if (!isOnline(currentPlayer)) return "Si aspetta il rientro di " + player(currentPlayer).name() + ".";
        return "Tocca a " + player(currentPlayer).name();
    }

    private String setUpPrompt() {
        if (request == Request.WINDOW) return "Scegli la vetrata con cui giocare.";
        if (me().window() != null) return "Vetrata scelta. Attendi che scelgano anche gli altri giocatori.";
        return "Attendi un momento.";
    }

    private String turnPrompt() {
        if (cardInUse != TurnOptions.NO_CARD && request.isMoveInProgress()) {
            String step = stepPrompt();
            return toolCards.get(cardInUse).name() + ": " + step.substring(0, 1).toLowerCase(Locale.ROOT) + step.substring(1);
        }
        return stepPrompt();
    }

    private String stepPrompt() {
        return switch (request) {
            case MOVE -> movePrompt();
            case TOOL_CARD -> "Scegli la carta strumento da usare.";
            case DRAFT_DIE -> allowedDice == null ? "Scegli un dado della riserva."
                    : "Scegli il dado da spendere per la carta.";
            case CELL -> cellPrompt();
            case TRACK_DIE -> "Scegli un dado del tracciato dei round.";
            case VALUE -> "Scegli il valore del dado che hai in mano.";
            case STEP -> "Aumenta o diminuisci di 1 il dado che hai in mano.";
            case NONE, WINDOW -> "Tocca a te. Attendi la risposta del server.";
        };
    }

    private String movePrompt() {
        boolean cards = IntStream.range(0, toolCards.size()).anyMatch(this::canUseCard);
        if (!placeableDice.isEmpty()) return cards ? "Tocca a te: scegli un dado o una carta strumento."
                : "Tocca a te: scegli un dado della riserva.";
        return cards ? "Tocca a te: puoi usare una carta strumento o passare il turno."
                : "Tocca a te: non ci sono altre mosse, passa il turno.";
    }

    /**
     * What a card has done to the die in hand: it can become equal to another one of the draft pool, and it would look
     * like a copy.
     */
    private String placePrompt() {
        Die now = me().hand().getFirst();
        if (taken == null || now.equals(taken)) return "Scegli la casella in cui piazzare il dado.";
        return taken.label() + " ora è " + now.label().toLowerCase(Locale.ROOT) + ". Scegli la casella.";
    }

    private String cellPrompt() {
        boolean emptyHand = me().hand().isEmpty();
        if (Arrays.stream(cells).anyMatch(row -> IntStream.range(0, row.length).anyMatch(i -> row[i])))
            return emptyHand ? "Scegli nella tua vetrata il dado da spostare." : placePrompt();
        if (emptyHand) return "Nella tua vetrata non ci sono dadi da spostare. Torna indietro.";
        return back == TurnOptions.Back.NONE
                ? "Il dado non entra in nessuna casella. Se passi il turno torna nella riserva."
                : "Il dado non entra in nessuna casella. Torna indietro.";
    }

    //------------------------------------------------------------------------------------------------------------------
    // WHAT THE PLAYER CAN CHOOSE
    //------------------------------------------------------------------------------------------------------------------

    public boolean canChooseCell(int row, int column) {
        return request == Request.CELL && row < cells.length && column < cells[row].length && cells[row][column];
    }

    /**
     * @return how the die in hand changes the points in this cell, null if it can't go there.
     */
    public Points getGain(int row, int column) {
        return canChooseCell(row, column) && row < gains.length ? Points.of(gains[row][column]) : null;
    }

    /**
     * @return the most that the die in hand can give, null if there is no die to place.
     */
    public Points getBestGain() {
        return IntStream.range(0, gains.length).boxed()
                .flatMap(row -> IntStream.range(0, gains[row].length).mapToObj(column -> getGain(row, column)))
                .filter(Objects::nonNull).max(Comparator.comparingInt(Points::total)).orElse(null);
    }

    /**
     * @return the place of a player if only the public points counted, from 1. Who has the same points has the same place.
     */
    public int getPosition(int player) {
        return 1 + (int) players.stream().map(PlayerState::publicPoints).filter(Objects::nonNull)
                .filter(other -> players.get(player).publicPoints() != null && other > players.get(player).publicPoints()).count();
    }

    /**
     * The mark of each die that gives points for an objective, by the position of its cell. Alone it has its points,
     * in a group it has the letter of the group.
     *
     * @param player    index of the player: nothing is known about the private objective of the others.
     * @param objective index in {@link #getObjectives()}.
     */
    public Map<Integer, String> getSources(int player, int objective) {
        Map<Integer, String> marks = new TreeMap<>();
        int[][][] known = player == me ? sources : player(player).sources();
        if (!knowsSources(player, objective)) return marks;
        int[][] groups = known[objective];
        CardState card = getObjectives().get(objective);
        for (int group = 0; group < groups.length; group++) {
            for (int cell : groups[group]) {
                Die die = dieAt(player, cell);
                if (die == null) continue; //just taken away, the new points are coming
                marks.put(cell, groups[group].length > 1 ? String.valueOf((char) ('A' + group))
                        : signed(card.isSecret() ? die.value() : card.amount()));
            }
        }
        return marks;
    }

    /**
     * As {@link #getSources}, for the private objective of any player: empty until the end of the game.
     */
    public Map<Integer, String> getSecretSources(int player) {
        Map<Integer, String> marks = new TreeMap<>();
        for (int cell : player(player).secretCells()) marks.put(cell, signed(dieAt(player, cell).value()));
        return marks;
    }

    /**
     * @return false if no objective is looked at, or if it is the private one and the player is another.
     */
    public boolean knowsSources(int player, int objective) {
        return objective >= 0 && objective < (player == me ? sources : player(player).sources()).length;
    }

    private Die dieAt(int player, int position) {
        List<List<CellState>> rows = player(player).window().rows();
        return rows.get(position / rows.getFirst().size()).get(position % rows.getFirst().size()).die();
    }

    /**
     * @return where the points of a die come from.
     */
    public String explain(Points gain) {
        if (gain.objectives().stream().allMatch(points -> points == 0) && gain.emptyCells() != 0)
            return signed(gain.total()) + " per la casella riempita.";
        List<CardState> cards = getObjectives();
        Stream<String> fromCards = IntStream.range(0, Math.min(cards.size(), gain.objectives().size()))
                .filter(i -> gain.objectives().get(i) != 0)
                .mapToObj(i -> signed(gain.objectives().get(i)) + " " + cards.get(i).name());
        Stream<String> fromCell = gain.emptyCells() == 0 ? Stream.of() : Stream.of(signed(-gain.emptyCells()) + " casella riempita");
        return signed(gain.total()) + ": "
                + Stream.concat(fromCards, fromCell).collect(Collectors.joining(", ")) + ".";
    }

    private static String signed(int number) {
        return number > 0 ? "+" + number : Integer.toString(number).replace('-', '\u2212');
    }

    /**
     * While a die is being placed another one can be taken: the first goes back.
     */
    public boolean canTakeDie(Die die) {
        return request == Request.DRAFT_DIE && (allowedDice == null || allowedDice.contains(die)) || isChoosingMove() && placeableDice.contains(die);
    }

    public boolean canUseCard(int card) {
        return (isChoosingMove() || request == Request.TOOL_CARD) && getCardProblem(card).isEmpty();
    }

    private boolean isChoosingMove() {
        return request == Request.MOVE || request == Request.CELL && cardInUse == TurnOptions.NO_CARD;
    }

    /**
     * @return why the card can't be used in this turn, empty if it can or if it is not the turn of the player.
     */
    public String getCardProblem(int card) {
        return myTurn && !isOnBreak() && card < cardProblems.size() ? cardProblems.get(card) : "";
    }

    public boolean isCardInUse(int card) {
        return myTurn && card == cardInUse;
    }

    /**
     * @return true if passing is the only thing left to do.
     */
    public boolean hasOnlyToPass() {
        return request == Request.MOVE && placeableDice.isEmpty()
                && IntStream.range(0, toolCards.size()).noneMatch(this::canUseCard);
    }

    /**
     * @return what going back by one step does, empty if it is not possible.
     */
    public String getBackText() {
        if (!isMoving()) return "";
        return switch (back) {
            case NONE -> "";
            case DIE_TO_POOL -> "Rimetti il dado";
            case DIE_TO_HAND -> "Riprendi il dado";
            case CARD -> "Annulla la carta";
            case QUESTION -> "Torna indietro";
        };
    }

    /**
     * @return true if the rest of the card in use can be left out.
     */
    public boolean isEnough() {
        return isMoving() && enough;
    }

    private boolean isMoving() {
        return myTurn && request != Request.NONE;
    }

    // ---- breaks

    public boolean isOnBreak() {
        return breakOwner != GameBreak.NOBODY;
    }

    /**
     * @return who asked for the break, or {@link GameBreak#NOBODY}.
     */
    public int getBreakOwner() {
        return breakOwner;
    }

    /**
     * Any player can ask for a break, only who asked for it can end it.
     */
    public boolean canChangeBreak() {
        return !ended && !isSolo() && (!isOnBreak() || breakOwner == me);
    }

    // ---- solo mode

    public boolean isSolo() {
        return prices != null;
    }

    /**
     * @return what pays the tool card in that position, only in the solo mode.
     */
    public ToolPrice getPrice(int card) {
        return prices[card];
    }

    /**
     * @return the score to beat in the solo mode: the sum of the values on the round track.
     */
    public int getTarget() {
        return roundTrack.stream().flatMap(List::stream).mapToInt(Die::value).sum();
    }

    /**
     * @return true if the solo game is over with more points than the score to beat.
     */
    public boolean isSoloWon() {
        return isSolo() && podium != null && podium.lines().getFirst().points().getLast() > getTarget();
    }

    /**
     * @return the round being played, from 1: each finished round has left at least a die on the track, except in the
     * solo mode, where all of them can be used.
     */
    public int getRound() {
        if (isSolo()) return Math.min(round + 1, getNumberOfRounds());
        int finished = (int) roundTrack.stream().filter(dice -> !dice.isEmpty()).count();
        return Math.min(finished + 1, getNumberOfRounds());
    }

    public int getNumberOfRounds() {
        return Math.max(roundTrack.size(), 1);
    }

    public int getTurn() {
        return Math.min(turn, getNumberOfTurns());
    }

    public int getNumberOfTurns() {
        return 2 * players.size();
    }

    /**
     * @return the seconds left, nothing if there is no countdown.
     */
    public OptionalInt getSecondsLeft() {
        if (deadline == 0) return OptionalInt.empty();
        long left = Math.max(0, deadline - System.nanoTime());
        return OptionalInt.of((int) Math.ceilDiv(left, TimeUnit.SECONDS.toNanos(1)));
    }

    private PlayerState player(int index) {
        return index < players.size() ? players.get(index) : PlayerState.UNKNOWN;
    }

    public PlayerState me() {
        return player(me);
    }

    public int getMe() {
        return me;
    }

    public List<PlayerState> getPlayers() {
        return List.copyOf(players);
    }

    public boolean isOnline(int player) {
        return !offline.contains(player(player).name());
    }

    public boolean isPlaying(int player) {
        return myTurn ? player == me : player == currentPlayer;
    }

    public List<String> getLobby() {
        return List.copyOf(lobby);
    }

    public List<WindowState> getWindowChoices() {
        return windowChoices;
    }

    public List<CardState> getToolCards() {
        return List.copyOf(toolCards);
    }

    /**
     * @return the public objectives and then the private one, as far as they are known.
     */
    public List<CardState> getObjectives() {
        List<CardState> objectives = new ArrayList<>(publicObjectives);
        if (privateObjective != null) objectives.add(privateObjective);
        return objectives;
    }

    public List<Die> getDraftPool() {
        return draftPool;
    }

    public List<List<Die>> getRoundTrack() {
        return List.copyOf(roundTrack);
    }

    /**
     * @return null before the choice of the window.
     */
    public Points getPoints() {
        return points;
    }

    /**
     * @return null until the end of the game, or if the game ends without a ranking.
     */
    public Podium getPodium() {
        return podium;
    }

    public boolean isStarted() {
        return started;
    }

    public boolean isEnded() {
        return ended;
    }

    public boolean isMyTurn() {
        return myTurn;
    }

    public Request getRequest() {
        return request;
    }

    public Notice getNotice() {
        return tableWrong && notice.kind() != Notice.Kind.ERROR ? WRONG_TABLE : notice;
    }

    //------------------------------------------------------------------------------------------------------------------
    // CHECK OF THE TABLE
    //------------------------------------------------------------------------------------------------------------------

    /**
     * The changes come one by one: at each round the table must be the one of the model.
     */
    public void check(TableCheck event) {
        lastCheck = event;
        tableWrong = !event.getSum().equals(TableText.sum(tableText()));
    }

    /**
     * @return the check of this very moment, null if something else has come after it.
     */
    public TableCheck getCheck() {
        return lastCheck;
    }

    /**
     * To be called when the state has been shown: what comes next is no longer the table of the check.
     */
    public void checkShown() {
        lastCheck = null;
    }

    /**
     * @return what is on the table, as in {@link TableText}.
     */
    public String tableText() {
        return TableText.write(diceText(draftPool), roundTrack.stream().map(GameState::diceText).toList(),
                toolCards.stream().map(CardState::amount).toList(),
                players.stream().map(player -> TableText.player(player.tokens(), cellsText(player.window()))).toList());
    }

    private static String cellsText(WindowState window) {
        return window == null ? "" : window.rows().stream().flatMap(List::stream)
                .map(cell -> cell.die() == null ? TableText.emptyCell() : dieText(cell.die())).collect(Collectors.joining());
    }

    private static String diceText(List<Die> dice) {
        return dice.stream().map(GameState::dieText).collect(Collectors.joining());
    }

    private static String dieText(Die die) {
        return TableText.die(die.color(), die.value());
    }
}
