package edu.uic.cs342.client;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * Main menu: Start Game (go to the Connection screen), Rules, Quit.
 * When the app first launches it plays the Project 2 intro: a big centered title with a loading bar,
 * then the bar fades out, the title shrinks into its menu position and the menu fades in.
 * Clicking or pressing any key skips it. The intro is off unless ClientApp enables it, so tests are unaffected.
 */
public class MenuController implements ScreenController {

    private static final String[] TIPS = {
            "Tip: the dealer needs Queen-high or better to qualify.",
            "Tip: Pair Plus pays on your hand, even if the dealer wins.",
            "Tip: folding forfeits your Ante and your Pair Plus."
    };
    private static final double LOAD_MILLIS = 2200;
    private static final double BAR_FADE_MILLIS = 400;
    private static final double MOVE_MILLIS = 900;
    private static final double MENU_FADE_MILLIS = 450;
    private static final double START_SCALE = 2.0;
    private static final double TITLE_RAISE = 70;
    private static final double TITLE_NUDGE_X = 5;

    private final GameClient client;
    private final ScreenNavigator nav;

    @FXML private StackPane root;
    @FXML private HBox panel;
    @FXML private VBox titleBox;
    @FXML private Label titleLine1;
    @FXML private Label titleLine2;
    @FXML private Label subtitle;
    @FXML private VBox menuBox;
    @FXML private StackPane cardsPane;
    @FXML private VBox loadingBox;
    @FXML private ProgressBar progress;
    @FXML private Label tipLabel;
    @FXML private Button startButton;

    private Timeline timeline;
    private boolean introDone = true;
    private Scene filteredScene;
    private final EventHandler<KeyEvent> skipOnKey = e -> {
        e.consume();
        finishIntro();
    };

    public MenuController(GameClient client, ScreenNavigator nav) {
        this.client = client;
        this.nav = nav;
    }

    @FXML
    private void initialize() {
        titleBox.setAccessibleText("Three Card Poker");
        if (nav != null && nav.takeIntro() && !nav.isReduceMotion()) {
            startIntro();
        } else {
            Platform.runLater(startButton::requestFocus);
        }
    }

    // ---------------------------------------------------------------- intro

    private void startIntro() {
        introDone = false;
        loadingBox.setVisible(true);
        progress.setAccessibleText("Loading Three Card Poker");
        tipLabel.setText(TIPS[0]);

        titleBox.setOpacity(0);
        for (Node n : fadeInNodes()) {
            n.setOpacity(0);
            n.setMouseTransparent(true);
        }
        menuBox.getChildren().forEach(n -> n.setFocusTraversable(false));
        root.setOnMouseClicked(e -> finishIntro());

        // Wait a moment so the screen has been laid out and positions can be measured.
        PauseTransition wait = new PauseTransition(Duration.millis(60));
        wait.setOnFinished(e -> beginIntro());
        wait.play();
    }

    private Node[] fadeInNodes() {
        return new Node[]{nav.headerNode(), subtitle, menuBox, cardsPane};
    }

    private void beginIntro() {
        if (introDone) {
            return;
        }
        root.applyCss();
        root.layout();

        Bounds title = titleBox.localToScene(titleBox.getLayoutBounds());
        Bounds area = panel.localToScene(panel.getLayoutBounds());
        double dx = area.getCenterX() - title.getCenterX() + TITLE_NUDGE_X;
        double dy = (area.getCenterY() - TITLE_RAISE) - title.getCenterY();
        double pokerShift = (titleLine1.getWidth() - titleLine2.getWidth()) / 2;

        titleBox.setTranslateX(dx);
        titleBox.setTranslateY(dy);
        titleBox.setScaleX(START_SCALE);
        titleBox.setScaleY(START_SCALE);
        titleLine2.setTranslateX(pokerShift);
        titleBox.setOpacity(1);

        filteredScene = root.getScene();
        if (filteredScene != null) {
            filteredScene.addEventFilter(KeyEvent.KEY_PRESSED, skipOnKey);
        }

        Interpolator ease = Interpolator.EASE_BOTH;
        double moveStart = LOAD_MILLIS;
        double moveEnd = LOAD_MILLIS + MOVE_MILLIS;
        double menuStart = moveStart + MOVE_MILLIS * 0.55;
        double menuEnd = menuStart + MENU_FADE_MILLIS;

        List<KeyFrame> frames = new ArrayList<>();
        frames.add(new KeyFrame(Duration.ZERO, new KeyValue(progress.progressProperty(), 0)));
        frames.add(new KeyFrame(Duration.millis(LOAD_MILLIS), new KeyValue(progress.progressProperty(), 1)));
        frames.add(new KeyFrame(Duration.millis(LOAD_MILLIS), new KeyValue(loadingBox.opacityProperty(), 1)));
        frames.add(new KeyFrame(Duration.millis(LOAD_MILLIS + BAR_FADE_MILLIS),
                new KeyValue(loadingBox.opacityProperty(), 0, ease)));
        for (int i = 1; i < TIPS.length; i++) {
            final String tip = TIPS[i];
            frames.add(new KeyFrame(Duration.millis(LOAD_MILLIS * i / TIPS.length), e -> tipLabel.setText(tip)));
        }
        frames.add(new KeyFrame(Duration.millis(moveStart),
                new KeyValue(titleBox.translateXProperty(), dx),
                new KeyValue(titleBox.translateYProperty(), dy),
                new KeyValue(titleBox.scaleXProperty(), START_SCALE),
                new KeyValue(titleBox.scaleYProperty(), START_SCALE),
                new KeyValue(titleLine2.translateXProperty(), pokerShift)));
        frames.add(new KeyFrame(Duration.millis(moveEnd),
                new KeyValue(titleBox.translateXProperty(), 0, ease),
                new KeyValue(titleBox.translateYProperty(), 0, ease),
                new KeyValue(titleBox.scaleXProperty(), 1, ease),
                new KeyValue(titleBox.scaleYProperty(), 1, ease),
                new KeyValue(titleLine2.translateXProperty(), 0, ease)));
        for (Node n : fadeInNodes()) {
            frames.add(new KeyFrame(Duration.millis(menuStart), new KeyValue(n.opacityProperty(), 0)));
            frames.add(new KeyFrame(Duration.millis(menuEnd), new KeyValue(n.opacityProperty(), 1, ease)));
        }

        timeline = new Timeline();
        timeline.getKeyFrames().addAll(frames);
        timeline.setOnFinished(e -> finishIntro());
        timeline.play();
    }

    /** Ends the intro (finished or skipped) and puts everything in its final state. */
    private void finishIntro() {
        if (introDone) {
            return;
        }
        introDone = true;
        if (timeline != null) {
            timeline.stop();
        }
        if (filteredScene != null) {
            filteredScene.removeEventFilter(KeyEvent.KEY_PRESSED, skipOnKey);
        }
        root.setOnMouseClicked(null);

        titleBox.setOpacity(1);
        titleBox.setTranslateX(0);
        titleBox.setTranslateY(0);
        titleBox.setScaleX(1);
        titleBox.setScaleY(1);
        titleLine2.setTranslateX(0);
        loadingBox.setVisible(false);
        for (Node n : fadeInNodes()) {
            n.setOpacity(1);
            n.setMouseTransparent(false);
        }
        menuBox.getChildren().forEach(n -> n.setFocusTraversable(true));
        startButton.requestFocus();
    }

    // ---------------------------------------------------------------- menu actions

    @FXML private void handleStart() { client.startGame(); }
    @FXML private void handleRules() { nav.showRules(); }
    @FXML private void handleQuit() { nav.quit(); }

    @Override
    public void refresh() { }
}
