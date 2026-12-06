package edu.uic.cs342.client;

import org.testfx.util.WaitForAsyncUtils;

/** Waits until all queued JavaFX work (Platform.runLater from the fake server) has run. */
final class WaitForAsyncUtilsShim {
    private WaitForAsyncUtilsShim() { }

    static void waitForFx() {
        WaitForAsyncUtils.waitForFxEvents();
    }
}
