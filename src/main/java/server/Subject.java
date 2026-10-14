package server;

import shared.IObserver;

public interface Subject {
    void attach(IObserver observer);

    void detach(IObserver observer);

    void notifyAll(String message);

    void receiveFromClient(IObserver observer, String message);
}
