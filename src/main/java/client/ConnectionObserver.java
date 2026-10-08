package client;

public interface ConnectionObserver {
    void onConnected();

    void onDisconnected(String reason);

    void onError(Exception exception);

    void onUsernameTaken();

    void onPlayerConnected(String playerId);

    void onPlayerDisconnected(String playerId);
}
