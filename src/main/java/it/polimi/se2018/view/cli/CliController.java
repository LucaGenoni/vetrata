package it.polimi.se2018.view.cli;

import it.polimi.se2018.fair.GameWitness;
import it.polimi.se2018.fair.Verdict;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.ViewVisitor;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.AskLogin;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.ConnectionDown;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.Countdown;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameBreak;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameProof;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LoginResponse;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LuckRequest;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.TableCheck;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.EventClientFromModel;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.ViewModelVisitor;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionDuringGame;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionSetUp;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.*;
import it.polimi.se2018.network.client.AbstractClient;
import it.polimi.se2018.network.client.ClientFactory;
import it.polimi.se2018.network.discovery.FoundServer;
import it.polimi.se2018.network.discovery.ServerFinder;
import it.polimi.se2018.network.discovery.ServerSearch;
import it.polimi.se2018.view.UIInterface;
import org.fusesource.jansi.AnsiConsole;

import java.io.PrintStream;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Command line client.
 * The events are handled at once by the thread of the network that brings them: they update {@link CliGame} and print.
 * What needs an answer becomes a question, and one thread asks the questions one at a time. A new question, or an
 * event that closes the turn, cancels the one that is waiting.
 *
 * @author Matteo Formentin
 */
public class CliController implements UIInterface, ViewVisitor, ViewControllerVisitor, ViewModelVisitor {
    private static final int WINDOW_ROWS = 4;
    private static final int WINDOW_COLUMNS = 5;
    private static final int DICE_FACES = 6;
    private static final String STOP = ", 0 per interrompere): ";

    private final CliParser parser;
    private final PrintStream out;
    private final Runnable exit;
    private final ServerSearch search;
    // platform thread: an interrupt must stop the wait for a line, not close the socket in use
    private final ExecutorService questions = Executors.newSingleThreadExecutor(task -> new Thread(task, "Questions"));

    private final GameWitness witness = new GameWitness(event -> this.client.sendEventToController(event), this::judge);
    private volatile AbstractClient client;
    private volatile CliGame game = new CliGame();
    private Future<?> question;
    private boolean online;
    private boolean reconnecting;
    private boolean over;

    public CliController() {
        this(new CliParser(), AnsiConsole.out(), () -> System.exit(0), new ServerFinder());
    }

    CliController(CliParser parser, PrintStream out, Runnable exit, ServerSearch search) {
        this.parser = parser;
        this.out = out;
        this.exit = exit;
        this.search = search;
    }

    public static void main(String[] args) {
        new CliController().begin();
    }

    synchronized void begin() {
        out.println(CliMessage.splash());
        ask(this::connect);
    }

    void setClient(AbstractClient client) {
        this.client = client;
    }

    //--------------------------
    //  QUESTIONS
    //--------------------------

    private synchronized void ask(Runnable newQuestion) {
        if (over) return;
        cancelQuestion();
        question = questions.submit(() -> run(newQuestion));
    }

    private synchronized void cancelQuestion() {
        if (question != null) question.cancel(true);
    }

    private void run(Runnable newQuestion) {
        try {
            newQuestion.run();
        } catch (CancellationException ex) {
            // the game went on without the answer
        } catch (InputLines.EndOfInputException ex) {
            out.println("\nInput terminato, esco dalla partita.");
            leave();
        } catch (RuntimeException ex) {
            out.println(CliMessage.error("Errore imprevisto, riprova."));
        }
    }

    private int askNumber(String prompt, int min, int max) {
        prompt(prompt);
        return parser.parseInRange(min, max);
    }

    /**
     * Prints something built from the state, after an empty line.
     */
    private void show(Function<CliGame, String> content) {
        out.println("\n" + read(content));
    }

    private void prompt(String text) {
        out.print(text);
        out.flush();
    }

    private void leave() {
        boolean wasOnline;
        synchronized (this) {
            over = true;
            wasOnline = online;
            online = false;
        }
        if (wasOnline) client.shutDownClient();
        questions.shutdown();
        exit.run();
    }

    //--------------------------
    //  CONNECTION
    //--------------------------

    private void connect() {
        out.println("Cerco i server nella rete.");
        List<FoundServer> servers = search.find();
        if (servers.isEmpty()) {
            out.println("Nessun server trovato. Se è acceso, puoi scrivere il suo indirizzo.");
            connectByAddress();
            return;
        }
        out.println(CliMessage.servers(servers));
        int choice = askNumber("Scegli il server (0 per scrivere l'indirizzo): ", 0, servers.size());
        if (choice == 0) connectByAddress();
        else {
            FoundServer server = servers.get(choice - 1);
            connect(server.host(), server.port(), server.protocol());
        }
    }

    private void connectByAddress() {
        prompt("Indirizzo del server (Invio per quello predefinito): ");
        String address = parser.parseIp();
        int port = askNumber("Porta del server (0 per quella predefinita): ", 0, 65535);
        int protocol = askNumber("Connessione (0 per RMI, 1 per socket): ", 0, 1);
        connect(address, port, protocol);
    }

    private void connect(String address, int port, int protocol) {
        synchronized (this) {
            reconnecting = false;
        }
        client = new ClientFactory().createClient(this, address, port, protocol);
        client.connectToServer();
    }

    private void login() {
        prompt("Il tuo nome (massimo 20 caratteri; Invio per uno a caso): ");
        client.sendEventToController(new LoginRequest(parser.parseNickname()));
    }

    private void retryOrLeave(String prompt, Runnable retry) {
        if (askNumber(prompt, 0, 1) == 0) retry.run();
        else leave();
    }

    @Override
    public void visit(AskLogin event) {
        online = true;
        game = new CliGame();
        ask(this::login);
    }

    @Override
    public void visit(LoginResponse event) {
        if (event.isLoginSuccessFull()) {
            out.println(CliMessage.success("Ciao, " + event.getNickname() + ". Attendi gli altri giocatori."));
            return;
        }
        out.println(CliMessage.error("Accesso non riuscito: " + event.getCause()));
        ask(() -> retryOrLeave("0 per riprovare, 1 per uscire: ", this::login));
    }

    @Override
    public void visit(ConnectionDown event) {
        online = false;
        // a lost connection can be noticed both by who reads and by who writes
        if (over || reconnecting) return;
        reconnecting = true;
        out.println("\n" + CliMessage.error(event.getCause()));
        if (event.isDisconnectionWasRequested()) ask(this::leave);
        else ask(() -> retryOrLeave("0 per ricollegarti con lo stesso nome, 1 per uscire: ", this::connect));
    }

    //--------------------------
    //  TURN
    //--------------------------

    private void turnMenu() {
        parser.discardTyped();
        while (true) {
            show(CliMessage::turn);
            switch (askNumber(CliMessage.turnMenu(), 1, 10)) {
                case 1 -> {
                    sendEventToNetwork(new ControllerMoveDrawAndPlaceDie());
                    return;
                }
                case 2 -> {
                    sendEventToNetwork(new ControllerMoveUseToolCard());
                    return;
                }
                case 3 -> {
                    sendEventToNetwork(new ControllerEndTurn());
                    return;
                }
                case 4 -> page(CliMessage::objectives);
                case 5 -> page(CliMessage::opponents);
                case 6 -> page(CliMessage::roundTrack);
                case 7 -> page(known -> CliMessage.toolCards(known.toolCards));
                case 8 -> page(_ -> CliMessage.guide());
                case 9 -> {
                    stopMove();
                    return;
                }
                default -> {
                    sendEventToNetwork(new ControllerBreak(true));
                    return;
                }
            }
        }
    }

    private void endBreak() {
        prompt("\nHai messo in pausa la partita. Premi Invio per riprendere.");
        parser.waitEnter();
        sendEventToNetwork(new ControllerBreak(false));
    }

    private void page(Function<CliGame, String> content) {
        show(content);
        prompt("\nPremi Invio per tornare al menu.");
        parser.waitEnter();
    }

    /**
     * Reads the state while no event is changing it.
     */
    private <T> T read(Function<CliGame, T> reader) {
        CliGame known = game;
        synchronized (known) {
            return reader.apply(known);
        }
    }

    private void update(Consumer<CliGame> change) {
        CliGame known = game;
        synchronized (known) {
            change.accept(known);
        }
    }

    private void stopMove() {
        sendEventToNetwork(new ControllerUndoDiceInsert());
    }

    private void sendInfo(int... info) {
        ControllerInfoEffect packet = new ControllerInfoEffect();
        packet.setInfo(info);
        sendEventToNetwork(packet);
    }

    public void sendEventToNetwork(EventController packet) {
        update(known -> {
            packet.setPlayerId(known.myIndex);
            packet.setIdGame(known.id);
        });
        synchronized (witness) {
            witness.sent(packet);
        }
        client.sendEventToController(packet);
    }

    private void judge(Verdict verdict) {
        String text = verdict.title() + ". " + verdict.text();
        out.println("\n" + (verdict.result() == Verdict.Result.FAIR ? CliMessage.success(text) : CliMessage.error(text)));
    }

    private void chooseInitialWindow() {
        int cards = read(known -> known.windowsToChoose.length);
        show(known -> CliMessage.windowsToChoose(known.windowsToChoose) + CliMessage.LEGEND);
        ControllerSelectInitialWindowPatternCard packet = new ControllerSelectInitialWindowPatternCard();
        packet.setSelectedIndex(askNumber("Scegli la tua vetrata (1-" + cards + "): ", 1, cards) - 1);
        sendEventToNetwork(packet);
    }

    private void chooseDiceFromPool() {
        show(known -> "Riserva:  " + CliMessage.diceList(known.dicePool));
        int dice = read(known -> known.dicePool.size());
        int choice = askNumber("Quale dado prendi? (1-" + dice + STOP, 0, dice);
        if (choice == 0) stopMove();
        else sendInfo(choice - 1);
    }

    private void chooseCell() {
        show(known -> CliMessage.window("", known.myWindow()));
        boolean emptyHand = read(known -> known.myHand().isEmpty());
        out.println(emptyHand ? "Scegli la casella con il dado da spostare."
                : "Scegli dove piazzare il dado " + read(known -> CliMessage.hand(known.myHand())) + ".");
        int row = askNumber("Riga (1-" + WINDOW_ROWS + STOP, 0, WINDOW_ROWS);
        int column = row == 0 ? 0 : askNumber("Colonna (1-" + WINDOW_COLUMNS + STOP, 0, WINDOW_COLUMNS);
        if (column == 0) stopMove();
        else sendInfo(row - 1, column - 1);
    }

    private void chooseDiceFromRoundTrack() {
        show(CliMessage::roundTrack);
        int rounds = read(CliGame::filledRounds);
        int round = rounds == 0 ? 0 : askNumber("Quale round? (1-" + rounds + STOP, 0, rounds);
        int dice = round == 0 ? 0 : read(known -> known.roundTrack[round - 1].size());
        int choice = dice == 0 ? 0 : askNumber("Quale dado del round? (1-" + dice + STOP, 0, dice);
        if (choice == 0) stopMove();
        else sendInfo(round - 1, choice - 1);
    }

    private void chooseValue() {
        int value = askNumber("\nDado " + read(known -> CliMessage.hand(known.myHand()))
                + ", quale valore gli dai? (1-" + DICE_FACES + STOP, 0, DICE_FACES);
        if (value == 0) stopMove();
        else sendInfo(value);
    }

    private void chooseIncrement() {
        switch (askNumber("\nDado " + read(known -> CliMessage.hand(known.myHand()))
                + ": 1 per aumentarlo, 2 per diminuirlo, 0 per interrompere: ", 0, 2)) {
            case 1 -> sendInfo(1);
            case 2 -> sendInfo(-1);
            default -> stopMove();
        }
    }

    private void chooseToolCard() {
        show(known -> CliMessage.toolCards(known.toolCards));
        out.println("I tuoi segnalini: " + read(known -> known.tokens.getOrDefault(known.myIndex, 0)));
        int cards = read(known -> known.toolCards.length);
        int choice = askNumber("Quale carta usi? (1-" + cards + STOP, 0, cards);
        if (choice == 0) {
            stopMove();
            return;
        }
        ControllerSelectToolCard packet = new ControllerSelectToolCard();
        packet.setIndexToolCard(choice - 1);
        sendEventToNetwork(packet);
    }

    //--------------------------
    //  EVENTS OF THE CONTROLLER
    //--------------------------

    @Override
    public synchronized void showEventView(EventClient event) {
        event.acceptGeneric(this);
        synchronized (witness) {
            witness.receive(event);
        }
    }

    @Override
    public void visit(LuckRequest event) {
        // the witness answers
    }

    @Override
    public void visit(TableCheck event) {
        // the witness has its own table, made with the same changes
    }

    @Override
    public void visit(GameProof event) {
        // the witness plays the game again
    }

    @Override
    public void visit(EventClientFromController event) {
        event.acceptControllerEvent(this);
    }

    @Override
    public void visit(EventClientFromModel event) {
        update(known -> known.id = event.getIdGame());
        event.acceptModelEvent(this);
    }

    @Override
    public void visit(Countdown event) {
        update(known -> known.setCountdown(event.getSeconds()));
        if (event.getSeconds() > 0 && read(known -> known.names.length) == 0)
            out.println("\nLa partita comincia fra " + event.getSeconds() + " secondi.");
    }

    @Override
    public void visit(GameBreak event) {
        cancelQuestion();
        if (event.getOwner() == GameBreak.NOBODY) out.println("\nLa partita riprende.");
        else if (event.getOwner() == read(known -> known.myIndex)) ask(this::endBreak);
        else show(known -> known.name(event.getOwner()) + " ha messo in pausa la partita.");
    }

    @Override
    public void visit(StartGame event) {
        show(CliMessage::gameStarted);
    }

    @Override
    public void visit(ShowAllCards event) {
        show(CliMessage::objectives);
        show(known -> CliMessage.toolCards(known.toolCards));
    }

    @Override
    public void visit(SelectInitialWindowPatternCard event) {
        ask(this::chooseInitialWindow);
    }

    @Override
    public void visit(InitialEnded event) {
        cancelQuestion();
        out.println("\nTutti hanno la loro vetrata, si gioca.");
    }

    @Override
    public void visit(WaitYourTurn event) {
        cancelQuestion();
        show(known -> "Tocca a " + known.name(event.getIndexCurrentPlayer()) + ", attendi il tuo turno.");
    }

    @Override
    public void visit(StartPlayerTurn event) {
        ask(this::turnMenu);
    }

    /**
     * The menus of the terminal ask for the move first: what can't be done is explained by the error.
     */
    @Override
    public void visit(TurnOptions event) {
    }

    @Override
    public void visit(MoveTimeoutExpired event) {
        cancelQuestion();
        out.println("\n" + CliMessage.error("Tempo scaduto!"));
    }

    @Override
    public void visit(EndGame event) {
        ask(() -> {
            prompt("\nPartita terminata, grazie per aver giocato. Premi Invio per uscire.");
            parser.discardTyped();
            parser.waitEnter();
            leave();
        });
        over = true;
    }

    @Override
    public void visit(MessageError event) {
        out.println("\n" + CliMessage.error(event.getMessage()));
        if (event.isShowMenuTurn()) ask(this::turnMenu);
    }

    @Override
    public void visit(MessageOk event) {
        out.println("\n" + CliMessage.success(event.getMessageConfirm()));
        if (event.isShowTurnMenu()) ask(this::turnMenu);
    }

    @Override
    public void visit(SelectDiceFromDraftPool event) {
        ask(this::chooseDiceFromPool);
    }

    @Override
    public void visit(SelectCellOfWindow event) {
        ask(this::chooseCell);
    }

    @Override
    public void visit(SelectDiceFromRoundTrack event) {
        ask(this::chooseDiceFromRoundTrack);
    }

    @Override
    public void visit(SelectValueDice event) {
        ask(this::chooseValue);
    }

    @Override
    public void visit(SelectIncrementOrDecreaseDice event) {
        ask(this::chooseIncrement);
    }

    @Override
    public void visit(SelectToolCard event) {
        ask(this::chooseToolCard);
    }

    //--------------------------
    //  EVENTS OF THE MODEL
    //--------------------------

    @Override
    public void visit(UpdateNamePlayers event) {
        update(known -> {
            known.myIndex = event.getPlayerId();
            known.names = event.getPlayerNames();
        });
    }

    @Override
    public void visit(UpdateInfoCurrentTurn event) {
        update(known -> {
            known.round = event.getCurrentRound();
            known.turn = event.getCurrentTurn();
        });
    }

    @Override
    public void visit(UpdateInitialWindowPatternCard event) {
        update(known -> known.windowsToChoose = event.getInitialWindowPatternCard());
    }

    @Override
    public void visit(UpdateAllToolCard event) {
        update(known -> known.toolCards = event.getToolCard());
    }

    @Override
    public void visit(UpdateAllPublicObject event) {
        update(known -> known.publicCards = event.getPublicCards());
    }

    @Override
    public void visit(UpdateSinglePrivateObject event) {
        update(known -> {
            if (event.getIndexPlayer() == known.myIndex) known.privateCard = event.getPrivateCard();
        });
    }

    @Override
    public void visit(UpdateInitDimRound event) {
        update(known -> known.roundTrack = event.getRoundTrack());
    }

    @Override
    public void visit(UpdateSingleTurnRoundTrack event) {
        update(known -> {
            if (event.getIndexRound() < known.roundTrack.length)
                known.roundTrack[event.getIndexRound()] = event.getRoundDice();
        });
    }

    @Override
    public void visit(UpdateSingleToolCardCost event) {
        update(known -> {
            if (event.getIndexToolCard() < known.toolCards.length)
                known.toolCards[event.getIndexToolCard()].setFavorToken(event.getCostToolCard());
        });
    }

    @Override
    public void visit(UpdateDicePool event) {
        update(known -> known.dicePool = event.getDicePool());
    }

    @Override
    public void visit(UpdateSinglePlayerHand event) {
        update(known -> known.hands.put(event.getIndexPlayer(), event.getHandPlayer()));
    }

    @Override
    public void visit(UpdateSinglePlayerToken event) {
        update(known -> known.tokens.put(event.getIndexInGame(), event.getFavorToken()));
    }

    @Override
    public void visit(UpdateSingleWindow event) {
        update(known -> known.windows.put(event.getIndexPlayer(), event.getWindowPatternCard()));
    }

    @Override
    public void visit(UpdateSingleCell event) {
        update(known -> {
            int player = event.getIndexPlayer();
            // without the window the update is useless: the window will come with the die in it
            if (!known.windows.containsKey(player)) return;
            known.windows.get(player).getCell(event.getLine(), event.getColumn()).setDice(event.getDice());
            if (player != known.myIndex) out.println("\n"
                    + CliMessage.opponentMove(known, player, event.getLine(), event.getColumn(), event.getDice()));
        });
    }

    @Override
    public void visit(UpdatePublicPoint event) {
        update(known -> known.publicPoints.put(event.getIndexPlayer(), event.getPoints()));
    }

    @Override
    public void visit(UpdateCurrentPoint event) {
        update(known -> known.points = event.getInfo(event.getInfo().length - 1));
    }

    @Override
    public void visit(UpdateStatPodium event) {
        show(known -> CliMessage.ranking(known, event.getSortedPlayer(), event::getDescription));
    }

    @Override
    public void visit(UpdatePlayerConnectionSetUp event) {
        out.println("\n" + event.getNickname()
                + (event.isConnected() ? ": in attesa nella stanza." : ": fuori dalla stanza."));
    }

    @Override
    public void visit(UpdatePlayerConnectionDuringGame event) {
        out.println("\n" + event.getName()
                + (event.isConnected() ? ": di nuovo in partita." : ": connessione persa."));
    }
}
