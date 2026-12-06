package edu.uic.cs342.client;

import javafx.scene.layout.Pane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

/** A staggered polka-dot pattern that fills whatever it is placed in. Used for the card backs. */
public class DotPattern extends Pane {

    private static final double SPACING = 20;     // distance between dots in a row
    private static final double RADIUS = 4.5;     // dot size
    private static final double ROW_GAP = SPACING * 0.87;

    public DotPattern() {
        setMouseTransparent(true);
        Rectangle clip = new Rectangle();
        clip.setArcWidth(16);
        clip.setArcHeight(16);
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
        widthProperty().addListener((o, a, b) -> rebuild());
        heightProperty().addListener((o, a, b) -> rebuild());
    }

    private void rebuild() {
        getChildren().clear();
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        int row = 0;
        for (double y = RADIUS; y < h + RADIUS; y += ROW_GAP, row++) {
            double startX = (row % 2 == 0) ? SPACING / 2 : 0;
            for (double x = startX; x < w + RADIUS; x += SPACING) {
                Circle dot = new Circle(x, y, RADIUS);
                dot.getStyleClass().add("dot");
                getChildren().add(dot);
            }
        }
    }
}
