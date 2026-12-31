# Vetrata

A game of dice and stained glass windows in Java, for 1 to 6 players, from computers and phones.

**[Play it in the browser](https://lucagenoni.github.io/vetrata/)**, alone or with others: there is nothing to install.

![The table of a game for four on a computer: your window with its dice, the draft pool, the tool cards, the objectives and the windows of the others](images/table.png)

## Why this repository exists

Matteo Formentin, Luca Genoni and Davide Mammarella wrote this game together in 2018, for the final project of Software
Engineering at Politecnico di Milano, inspired by the board game Sagrada. The code was revised in 2026, and it is
published so that anyone can play, also from a phone, and read how it works. The history of the commits starts in 2018.
If a term is unfamiliar, the [glossary](#glossary) explains it.

## What it does

The server runs many games at the same time. The players of a game can use different clients, command line, graphic
(JavaFX) or web page, and different protocols, RMI, socket or WebSocket. The texts for the players are in Italian.

## How it works

The web page in `docs` also plays without a server: the same Java code, compiled to WebAssembly, runs in the page of
who opens the room, and the others connect directly to it with WebRTC. A public MQTT broker carries the first
contact, encrypted with a key that is in the invitation link. Some networks do not allow direct connections: after a
few seconds the messages go through the broker too, encrypted with a key that only the two devices know.
The public STUN servers of Google and Cloudflare tell each device its own address; who plays together can see the
address of the others.

Who hosts could cheat with a modified program, so at the end every client checks the game (`docs/fair.mjs` for the
page, the package `fair` for the others): the dice come from a number of each player, and the whole list of moves is
played again with the same Java code and compared with what the client saw. At the beginning of each round the table is
compared too, so a change lost on the way is found and repaired. Nobody can find out who looks at the hidden cards on
his own device.

## Run

To play there is nothing to install: open the [web page](https://lucagenoni.github.io/vetrata/). To run the program from
its code, download it:

    git clone https://github.com/LucaGenoni/vetrata.git
    cd vetrata

Then choose one of these three ways, they do not depend on each other:

| | It needs | It runs |
|---|---|---|
| [1. Docker Compose](#1-docker-compose) | Docker with Compose | server and web page |
| [2. Docker](#2-docker) | Docker | server and web page |
| [3. Java and Maven](#3-java-and-maven) | Java 25 and Maven | server and web page, window, command line |

With Docker nothing else is installed on the computer, and the game is played in the browser. In every case the page is
at `http://localhost:8080`.

### 1. Docker Compose

    docker compose up --build

`Ctrl+C` stops it. To play also from the phones of the same Wi-Fi, write the address of the computer in a file named
`.env` next to `compose.yaml`, for example:

    VETRATA_PUBLIC_ADDRESS=192.168.1.20

and start it again: the server shows a QR code for the phones.

### 2. Docker

    docker build -t vetrata .
    docker run --rm -it -p 8080:8080 -p 16180:16180 vetrata

To play also from the phones, with the address of the computer:

    docker run --rm -it -p 8080:8080 -p 16180:16180 -e VETRATA_PUBLIC_ADDRESS=192.168.1.20 vetrata

In a container the window does not open, and the server is not in the list of the other programs: they connect by
writing its address.

### 3. Java and Maven

Java must be at least the update 25.0.5.1: the ones before have a serious flaw (CVE-2026-114938).

    mvn package
    java -jar target/vetrata-2.0-SNAPSHOT.jar

`mvn package` also runs the tests, a few minutes; with `-DskipTests` it is faster. The JAR contains JavaFX for the
operating system where it is built.

A window opens. "Ospita una partita" starts a server inside the program and enters; the others find it in their list,
or play from a phone with one of the QR codes in the waiting room. From a terminal add `server` for the server with the
web page, `cli` to play, or `menu` to choose:

    java -jar target/vetrata-2.0-SNAPSHOT.jar server

### During the game

The game starts when 6 players are in the room, or 30 seconds after the last one enters, if they are at least 2; the
first player can start it before from the window or from the page.

A player who loses the connection can come back with the same name, from a browser in the same tab. The others go on,
and wait for one minute only when it is the turn of who is missing. Anyone can stop the time for a break, for at most
5 minutes.

The browsers of the same network play in the same games of the other clients, through a WebSocket. Only the page served
by the program itself can connect. For who is on another network, `http://localhost:8080/#bridge` makes an invitation;
it works as long as that tab stays open.

### Settings

They are in `src/main/resources/configurations`, and each one can be changed without compiling, with an environment
variable. For Docker Compose they can be written in the file `.env`, except the two that are closed in a container. A
wrong value stops the program with the name of its variable.

| Variable | Default | Default in a container | |
|---|---|---|---|
| `VETRATA_PUBLIC_ADDRESS` | the one of the network card | 127.0.0.1 | address of the server for the others |
| `VETRATA_WEB_PORT` | 8080 | the same | web page |
| `VETRATA_SOCKET_PORT` | 16180 | the same | window and command line, with sockets |
| `VETRATA_RMI_PORT` | 31415 | closed | window and command line, with RMI |
| `VETRATA_DISCOVERY_PORT` | 16181, UDP | closed | the list of the servers of the network |
| `VETRATA_ROOM_TIMEOUT` | 30 | the same | seconds from the last player who enters to the start |
| `VETRATA_TURN_TIMEOUT` | 90 | the same | seconds for a turn |
| `VETRATA_COME_BACK_TIMEOUT` | 60 | the same | seconds to wait for who has lost the connection |
| `VETRATA_CONNECTIONS_PER_ADDRESS` | 50 | 200 | connections open at the same time from one address |

The port -1 closes that entrance; with Compose remove also its line under `ports`. If a port is taken the program tries
the next ones, but a container only publishes the one that was asked. If 8080 is taken on the computer, choose another
`VETRATA_WEB_PORT`; with `docker run` write it also in `-p`, for example `-p 8090:8090 -e VETRATA_WEB_PORT=8090`.

### Windows of your own

Put their JSON files in a folder named `custom_window_pattern_card` where you start the server. The format is the one of
the files in `src/main/resources/json_window_pattern_card`, which are made by `scripts/make-windows.py`, that also
measures how difficult they are. With `docker run`, add `-v "<folder>:/home/player/custom_window_pattern_card:ro"`.

## Players

With 5 or 6 players the bag holds 22 or 26 dice of each color instead of 18, and the deck adds six secret objectives
based on positions and twelve more windows.

In the web page "Gioca da solo" starts a game for one, with no room and no connection. The difficulty is the number of
tool cards, from 1 (hardest) to 5. There are no tokens and no time limit: each tool card is used once and paid with a
die of the draft pool, of the color or value written on it, which leaves the game. Four dice are drawn in each round.
At the end each empty cell costs 3 points, and you win only with more points than the sum of the round track.

## Code

| Package | Content |
|---|---|
| `model` | The game board, the rules, the cards, the dice, the points |
| `model.effect` | The steps of the moves and of the tool cards |
| `controller` | Turns, time, players that leave and come back |
| `list_event` | The messages between client and server |
| `network` | Server, rooms, settings, RMI, socket and web page |
| `fair` | The check of the game at the end |
| `web` | The game for the browsers: rooms inside a page, views in JSON |
| `view` | Command line and graphic clients |

`docs` is the web page. `docs/p2p` connects the phones, `docs/pictures.json` holds the drawings of the cards, used by the
page and by the Java window. `docs/game` is the Java code compiled for the browsers, apart from `host.mjs`; after a change
to the game it is made again with one of these:

    docker build --target page --output docs/game .
    mvn -Pweb process-classes

Patterns: MVC for the whole program, Visitor for the events, Command for the effects of the tool cards, Observer from
the game board to the players, Factory for the dice and the clients.

## Tests

    docker build --target test .
    mvn test

Either one runs 493 tests in a few minutes. One of them plays 300 random games, with right and wrong moves, and
after each move checks that every die is there once, that dice with the same color or value never touch, and that every
client sees the same game as the server. The points are counted a second time in another way. Another test plays two
games at the same time through RMI and sockets, and another one mixes them with two web pages. For more random games:
`mvn test -Dtest=RandomGamesTest -DargLine=-Dgames=5000`.

The scripts for the web page need Node 24: `scripts/web-test.mjs` plays whole games in WebAssembly,
`scripts/solo-test.mjs` the solo ones, `scripts/fair-test.mjs` cheats in many ways, `scripts/p2p-test.mjs` tries the
connections between browsers.

## Glossary

- **Draft pool**: the dice rolled at the beginning of a round, from which the players choose in turn.
- **Round track**: where the dice left at the end of each round go. In the solo mode their sum is the score to beat.
- **Tool card**: a card that allows an exception, for example to move a die or to roll it again.
- **Objective**: what gives points at the end. The public ones are the same for everybody, the secret one is of one player.
- **Client, server**: the server holds the game and applies the rules; the clients show it and send the moves.
- **Socket**: a connection between two programs that carries a stream of data in both directions.
- **RMI**: Remote Method Invocation, the way of Java to call a method of an object that is in another program.
- **WebSocket**: a connection that stays open between a web page and a server.
- **WebRTC**: lets two browsers send data directly to each other. A **STUN** server tells each one its public address.
- **MQTT broker**: a server that passes messages between who is connected to it. Here it introduces the devices to each other.
- **WebAssembly**: a format that lets compiled code run in the browser. **TeaVM** is the tool that makes it from Java.
- **JavaFX**: the library that draws the window of the Java program.
- **JAR**: a Java program packed in one file.
- **Docker, container**: runs a program with all it needs, without installing it. **Compose** starts it with one command.

## Status

Course project of 2018, revised in 2026 and complete. The rules, the web page, the window and the command line work and
are tested. The window and the command line do not have the solo mode.

## Credits

Matteo Formentin, Luca Genoni and Davide Mammarella. The libraries and the font are in
[docs/licenses](docs/licenses/README.md).

## License

All rights reserved, except for the third-party parts, that have [their own licenses](docs/licenses/README.md). The code
is published for reference. This is a university project, not connected with the authors or the publisher of Sagrada.
