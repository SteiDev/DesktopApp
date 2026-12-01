package org.ssd.project.logic;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javafx.beans.value.ChangeListener;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Window;

/**
 * Laptop key input for single-keyboard instruments (piano, synth lead). Same two-zone layout as the
 * organ. The top zone starts one octave above the low zone.
 */
public class LaptopKeyboard {

    /** Highest semitone offset reachable from the laptop keys (top zone: 12 + 16). */
    public static final int SPAN = 28;

    private static final List<KeyCode> LOW_ZONE_KEYS =
            List.of(
                    KeyCode.Z,
                    KeyCode.S,
                    KeyCode.X,
                    KeyCode.D,
                    KeyCode.C,
                    KeyCode.V,
                    KeyCode.G,
                    KeyCode.B,
                    KeyCode.H,
                    KeyCode.N,
                    KeyCode.J,
                    KeyCode.M,
                    KeyCode.COMMA,
                    KeyCode.L,
                    KeyCode.PERIOD,
                    KeyCode.SEMICOLON,
                    KeyCode.SLASH);
    private static final List<KeyCode> TOP_ZONE_KEYS =
            List.of(
                    KeyCode.Q,
                    KeyCode.DIGIT2,
                    KeyCode.W,
                    KeyCode.DIGIT3,
                    KeyCode.E,
                    KeyCode.R,
                    KeyCode.DIGIT5,
                    KeyCode.T,
                    KeyCode.DIGIT6,
                    KeyCode.Y,
                    KeyCode.DIGIT7,
                    KeyCode.U,
                    KeyCode.I,
                    KeyCode.DIGIT9,
                    KeyCode.O,
                    KeyCode.DIGIT0,
                    KeyCode.P);

    public interface Listener {
        void keyDown(String sourceId, int semitoneOffset);

        void keyUp(String sourceId);

        void allUp();
    }

    /**
     * Listens for keys while {@code anchor} is on screen. When the screen is replaced, detaches
     * itself and runs {@code onLeave}.
     */
    public static void bind(Node anchor, Listener listener, Runnable onLeave) {
        Set<KeyCode> down = new HashSet<>();

        EventHandler<KeyEvent> pressed =
                ev -> {
                    if (ev.isControlDown() || ev.isAltDown() || ev.isMetaDown()) return;
                    KeyCode code = ev.getCode();

                    if (code == KeyCode.ESCAPE) {
                        down.clear();
                        listener.allUp();
                        ev.consume();
                        return;
                    }

                    int offset;
                    if (TOP_ZONE_KEYS.contains(code)) {
                        offset = 12 + TOP_ZONE_KEYS.indexOf(code);
                    } else if (LOW_ZONE_KEYS.contains(code)) {
                        offset = LOW_ZONE_KEYS.indexOf(code);
                    } else {
                        return;
                    }
                    ev.consume();
                    if (down.add(code))
                        listener.keyDown("key:" + code, offset); // ignores auto-repeat
                };

        EventHandler<KeyEvent> released =
                ev -> {
                    if (down.remove(ev.getCode())) {
                        ev.consume();
                        listener.keyUp("key:" + ev.getCode());
                    }
                };

        // Releases everything if the window loses focus, so no note gets stuck
        ChangeListener<Boolean> focus =
                (obs, was, isFocused) -> {
                    if (!isFocused) {
                        down.clear();
                        listener.allUp();
                    }
                };

        anchor.sceneProperty()
                .addListener(
                        new ChangeListener<Scene>() {
                            private Window window;

                            @Override
                            public void changed(
                                    javafx.beans.value.ObservableValue<? extends Scene> obs,
                                    Scene oldScene,
                                    Scene newScene) {
                                if (oldScene != null) {
                                    oldScene.removeEventFilter(KeyEvent.KEY_PRESSED, pressed);
                                    oldScene.removeEventFilter(KeyEvent.KEY_RELEASED, released);
                                    if (window != null)
                                        window.focusedProperty().removeListener(focus);
                                    window = null;
                                    down.clear();
                                }
                                if (newScene != null) {
                                    newScene.addEventFilter(KeyEvent.KEY_PRESSED, pressed);
                                    newScene.addEventFilter(KeyEvent.KEY_RELEASED, released);
                                    window = newScene.getWindow();
                                    if (window != null) window.focusedProperty().addListener(focus);
                                } else if (oldScene != null) {
                                    onLeave.run();
                                }
                            }
                        });
    }
}
