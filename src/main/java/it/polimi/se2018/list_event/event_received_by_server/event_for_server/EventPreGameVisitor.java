package it.polimi.se2018.list_event.event_received_by_server.event_for_server;

import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LuckAnswer;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.StartRequest;

public interface EventPreGameVisitor {
    //for the init game choice
    void visit(LoginRequest event);

    void visit(StartRequest event);

    void visit(LuckAnswer event);
}
