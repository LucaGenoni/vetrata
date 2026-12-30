# The server of the game, without Java or Maven on the computer. See "Run" in the README.
#   docker build -t vetrata .                           the server
#   docker build --target test .                        all the tests
#   docker build --target page --output docs/game .     the game of the web page, compiled again

FROM maven:3.9-eclipse-temurin-25 AS source
WORKDIR /build
COPY pom.xml .
COPY scripts scripts
COPY docs docs
COPY src src

FROM source AS test
# without these the tests of the window are skipped
RUN apt-get update -qq && apt-get install -y -qq libpangoft2-1.0-0 fontconfig fonts-dejavu-core
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package

FROM source AS web
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -q -Pweb process-classes

FROM scratch AS page
COPY --from=web /build/docs/game /

FROM source AS jar
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -q package -DskipTests

FROM eclipse-temurin:25-jre
RUN useradd --create-home player
USER player
WORKDIR /home/player
COPY --from=jar /build/target/vetrata-2.0-SNAPSHOT.jar vetrata.jar
# From inside a container the address of the computer is unknown: who runs it gives it to play from other devices too.
# RMI also calls the players back, and the search of the servers uses broadcast: they do not go through the published ports.
# Docker can show the players as one address, so the limit for an address is the one of the whole server.
ENV VETRATA_PUBLIC_ADDRESS=127.0.0.1 VETRATA_RMI_PORT=-1 VETRATA_DISCOVERY_PORT=-1 \
    VETRATA_CONNECTIONS_PER_ADDRESS=200
EXPOSE 8080 16180
ENTRYPOINT ["java", "-jar", "vetrata.jar"]
CMD ["server"]
