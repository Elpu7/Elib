package dev.elpu7.elib.client.hud;

/**
 * Positions a rectangle relative to the GUI viewport. Dimensions are scaled
 * GUI pixels, not framebuffer pixels. Positive offsets always move right or
 * down, including on the right and bottom edges.
 */
public enum HudAnchor {
    /** Top left. */
    TOP_LEFT(0, 0),
    /** Top center. */
    TOP_CENTER(1, 0),
    /** Top right. */
    TOP_RIGHT(2, 0),
    /** Middle left. */
    MIDDLE_LEFT(0, 1),
    /** Center. */
    CENTER(1, 1),
    /** Middle right. */
    MIDDLE_RIGHT(2, 1),
    /** Bottom left. */
    BOTTOM_LEFT(0, 2),
    /** Bottom center. */
    BOTTOM_CENTER(1, 2),
    /** Bottom right. */
    BOTTOM_RIGHT(2, 2);

    private final int horizontal;
    private final int vertical;

    HudAnchor(int horizontal, int vertical) {
        this.horizontal = horizontal;
        this.vertical = vertical;
    }

    /**
     * Computes the element's left edge in scaled GUI pixels.
     * @param viewportWidth scaled GUI width
     * @param elementWidth element width
     * @param offsetX signed horizontal offset
     * @return left edge
     */
    public int x(int viewportWidth, int elementWidth, int offsetX) {
        return position(viewportWidth - elementWidth, horizontal) + offsetX;
    }

    /**
     * Computes the element's top edge in scaled GUI pixels.
     * @param viewportHeight scaled GUI height
     * @param elementHeight element height
     * @param offsetY signed vertical offset
     * @return top edge
     */
    public int y(int viewportHeight, int elementHeight, int offsetY) {
        return position(viewportHeight - elementHeight, vertical) + offsetY;
    }

    private static int position(int remaining, int alignment) {
        return switch (alignment) {
            case 0 -> 0;
            case 1 -> Math.floorDiv(remaining, 2);
            default -> remaining;
        };
    }
}
