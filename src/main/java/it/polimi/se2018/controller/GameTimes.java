package it.polimi.se2018.controller;

import java.time.Duration;

/**
 * @param turn     time for a turn, and for the choice of the window.
 * @param comeBack how long the last connected player waits for the return of another one before winning.
 */
public record GameTimes(Duration turn, Duration comeBack) {
}
