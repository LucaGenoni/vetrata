package it.polimi.se2018.controller;

import java.time.Duration;

/**
 * @param turn     time for a turn, and for the choice of the window.
 * @param comeBack how long the others wait for who is not connected, when it is his turn.
 */
public record GameTimes(Duration turn, Duration comeBack) {
}
