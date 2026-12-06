package edu.uic.cs342.client;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * A card drawn with CSS: an empty slot, a face-down card with a polka-dot back, or a face-up card showing
 * a rank and a suit symbol. The suit symbol (not just red/black) tells suits apart.
 */
public class CardView extends StackPane {

    public static final double WIDTH = 76;
    public static final double HEIGHT = 106;

    public enum Mode { EMPTY, BACK, FACE }

    private final Label rankLabel = new Label();
    private final Label suitLabel = new Label();
    private final VBox face = new VBox(0, rankLabel, suitLabel);
    private final DotPattern dots = new DotPattern();
    private Mode mode = Mode.EMPTY;
    private String code;

    public CardView() {
        this(WIDTH, HEIGHT);
    }

    /** A card of a custom size, e.g. the larger dealer cards. */
    public CardView(double width, double height) {
        setMinSize(width, height);
        setPrefSize(width, height);
        setMaxSize(width, height);
        getStyleClass().add("card");
        if (width > WIDTH) {
            getStyleClass().add("card-large");
        }
        rankLabel.getStyleClass().add("card-rank");
        suitLabel.getStyleClass().add("card-suit");
        face.setAlignment(Pos.CENTER);
        getChildren().addAll(dots, face);
        showBack();
    }

    public static CardView back(boolean large) {
        return large ? new CardView(96, 134) : new CardView();
    }

    public static CardView front(String code, boolean large) {
        CardView v = back(large);
        v.showFace(code);
        return v;
    }

    public void showEmpty() {
        apply(Mode.EMPTY, null);
        setAccessibleText("Empty card slot");
    }

    public void showBack() {
        apply(Mode.BACK, null);
        setAccessibleText("Face-down card");
    }

    public void showFace(String cardCode) {
        apply(Mode.FACE, cardCode);
        CardFace f = CardFace.of(cardCode);
        rankLabel.setText(f.rank());
        suitLabel.setText(f.symbol());
        getStyleClass().add(f.isRed() ? "card-red" : "card-black");
        setAccessibleText(f.spoken());
    }

    public Mode getMode() {
        return mode;
    }

    public String getCode() {
        return code;
    }

    private void apply(Mode newMode, String newCode) {
        mode = newMode;
        code = newCode;
        getStyleClass().removeAll("card-empty", "card-back", "card-face", "card-red", "card-black");
        switch (newMode) {
            case EMPTY -> getStyleClass().add("card-empty");
            case BACK -> getStyleClass().add("card-back");
            case FACE -> getStyleClass().add("card-face");
        }
        face.setVisible(newMode == Mode.FACE);
        dots.setVisible(newMode == Mode.BACK);
    }
}
