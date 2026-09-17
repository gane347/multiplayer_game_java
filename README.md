## Requirements
- JDK 17+ (`java -version`)
- Maven 3.6+ (`mvn -version`)
- Both computers on the same network, with port `8887` reachable
  (open it in the firewall on the machine that runs the server, e.g.
  `sudo ufw allow 8887/tcp` on Linux)

## 1. Build
From the project root (this builds ONE fat jar containing the
`Java-WebSocket` dependency, so the same file can be copied to both
machines):

```bash
mvn clean package
```

This produces `target/dots-game.jar`.

## 2. Run the server
Pick one computer to act as the server (it also works to run the server
and one client on the same machine for a quick local test):

```bash
java -cp target/dots-game.jar server.GameServer 8887
```

Find that machine's LAN IP (Linux: `ip addr`, look for something like
`192.168.x.x`) — the clients need it.

## 3. Run the two clients
On computer A:

```bash
java -cp target/dots-game.jar client.GameClient Player1 ws://SERVER_IP:8887
```

On computer B:

```bash
java -cp target/dots-game.jar client.GameClient Player2 ws://SERVER_IP:8887
```

(`SERVER_IP` is the LAN IP from step 2; use `localhost` if testing
everything on one machine.)

Click the window, then use the arrow keys — your dot is **blue**, the other
player's dot is **red**, and it updates live as they move.

## How it works
- `server.GameServer` — a `WebSocketServer` that keeps a set of open
  connections and simply re-broadcasts every JSON message it receives to
  every *other* connected client. It doesn't need to know anything about
  "players" — it's a dumb relay.
- `client.GameClient` — a `WebSocketClient` + Swing `JFrame`. Arrow keys
  update the local player's `(x, y)`, which is immediately sent as
  `{"id":"Player1","x":123,"y":456}`. Any message received from the server
  (i.e. from the other player) is parsed and stored, then the panel is
  repainted.

