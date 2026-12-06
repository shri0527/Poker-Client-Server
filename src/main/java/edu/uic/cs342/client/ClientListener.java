package edu.uic.cs342.client;

/** Notified (on the UI thread) whenever the {@link GameClient} state changes. */
public interface ClientListener {
    void onChange();
}
