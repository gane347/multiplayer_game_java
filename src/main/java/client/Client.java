package client;

import javax.swing.SwingUtilities;

public final class Client {
    private Client() {
    }

    public static void main(String[] args) {
        String playerId = args.length > 0 ? args[0] : "Player" + (int) (Math.random() * 1000);
        String serverUri = args.length > 1 ? args[1] : "ws://localhost:8887";
        SwingUtilities.invokeLater(() -> {
            Session session = Session.getInstance();
            session.setup(playerId, serverUri);
            new VisualGraphics(session);
        });
    }
}
