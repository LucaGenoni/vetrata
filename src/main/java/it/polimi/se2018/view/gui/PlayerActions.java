package it.polimi.se2018.view.gui;

/**
 * What the player can do from the scene. The components know only this, not the network.
 */
public interface PlayerActions {

    /**
     * @param ip         address of the server, empty for the default one.
     * @param port       port of the server, 0 for the default one.
     * @param rmi0socket1 0 to use RMI, 1 to use a socket.
     */
    void connect(String ip, int port, int rmi0socket1);

    /**
     * Starts a server inside this program and enters.
     */
    void hostGame();

    void login(String nickname);

    /**
     * Starts the game without waiting for the countdown. Only for the first player of the room.
     */
    void startNow();

    /**
     * Leaves the server and goes back to the first screen.
     */
    void disconnect();

    /**
     * Leaves the game, after asking for a confirmation if it is still being played.
     */
    void leaveGame();

    void showGuide();

    /**
     * Prepares the link for who is on another network. Only for who hosts the game.
     */
    void prepareRemoteInvite();

    /**
     * Opens in the browser the page that lets in who is on another network. Only for who hosts the game.
     */
    void inviteFromAnotherNetwork();

    void chooseWindow(int index);

    /**
     * Chooses a die of the draft pool, for a new move or for the card in use.
     */
    void takeDie(int index);

    void selectToolCard(int index);

    /**
     * Answers to the last request of the server.
     *
     * @param info a position (row and column, or round and index), an index or a value.
     */
    void answer(int... info);

    /**
     * Goes back by one step.
     */
    void cancelMove();

    /**
     * Leaves out the rest of the card in use.
     */
    void stopCard();

    /**
     * Stops the time for everyone, or starts it again.
     */
    void changeBreak(boolean start);

    void endTurn();
}
