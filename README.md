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
java -cp target/dots-game.jar server.Server 8887
```

Find that machine's LAN IP (Linux: `ip addr`, look for something like
`192.168.x.x`) — the clients need it.

## 3. Run the two clients
On computer A:

```bash
java -cp target/dots-game.jar client.Client Player1 ws://SERVER_IP:8887
```

On computer B:

```bash
java -cp target/dots-game.jar client.Client Player2 ws://SERVER_IP:8887
```

(`SERVER_IP` is the LAN IP from step 2; use `localhost` if testing
everything on one machine.)

Click the window, then use the arrow keys — your dot is **blue**, the other
player's dot is **red**, and it updates live as they move.

## Choose a map
Available maps are `classic` (default), `icefield`, and `ruins`. When starting
from the shell scripts, choose the same map on the server and every client.
You can also select a map with the `game.map` Java system property:

```bash
java "-Dgame.map=icefield" -cp target/dots-game.jar server.Server 8887
java "-Dgame.map=icefield" -cp target/dots-game.jar client.Client Player1 ws://SERVER_IP:8887
```

Replace `Player1` with each client's player name. All clients and the server
must use the same map.

## How it works
- `server.Server` — a `WebSocketServer` that manages connections, parses
  incoming message types, and relays player updates.
- `server.GameMediator` — coordinates gameplay state across combat, artifacts,
  base captures, and scores, then broadcasts game events to connected clients.
- `client.Client` — a `WebSocketClient` + Swing `JFrame`. Arrow keys
  update the local player's `(x, y)`, which is immediately sent as
  `{"id":"Player1","x":123,"y":456}`. Any message received from the server
  (i.e. from the other player) is parsed and stored, then the panel is
  repainted.


## Flyweight demo (separate launch)
After `mvn clean package`, run:

```bash
./startdemo.sh            # Linux / Git Bash
startdemo.bat             # Windows
java -cp target/dots-game.jar client.flyweight.FlyweightDemo 5000   # start straight away with 5000 tanks
```

Pick 100, 1000 or 5000 tanks and press **Run comparison**. The demo loads the same tanks twice:

- **Standard** - every tank gets its own `UnsharedTankSkin`, which loads its own copy of the hull and cannon images.
- **Flyweight** - every tank asks `TankSkinFactory` for its team's `TankSkin`; the factory loads each team's images once.

Both sides draw the same picture. The bottom shows load time, heap used, number of image objects and their pixel data.
Tank images live in `src/main/resources/tanks/` (`red_hull.png`, `red_cannon.png`, `blue_hull.png`, `blue_cannon.png`), facing up.
