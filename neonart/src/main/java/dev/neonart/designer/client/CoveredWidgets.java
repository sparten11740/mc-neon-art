package dev.neonart.designer.client;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;

/**
 * The widgets a popup lies over, hidden while it is open, as a menu hides what it is over: the screen draws its widgets
 * after the popup, which would otherwise show through it, and clicks reach none of them meanwhile. Only those it hid
 * are shown again once it is off them: a widget hidden for any other reason stays hidden.
 */
final class CoveredWidgets {
    // The widgets hidden, to show again once the popup is off them, and only them.
    private final Set<AbstractWidget> covered = new HashSet<>();

    /** None hidden, as the screen lays its widgets out afresh. */
    void clear() {
        covered.clear();
    }

    /**
     * The widgets among a screen's children that a popup's frame (left, top, right, bottom) lies over hidden, but
     * those kept, the popup's own; null for none open, every widget hidden showing again.
     */
    void hide(List<? extends GuiEventListener> children, @Nullable int[] frame, Predicate<GuiEventListener> kept) {
        for (GuiEventListener child : children) {
            if (child instanceof AbstractWidget widget && !kept.test(widget)) {
                cover(widget, frame != null && overlaps(widget, frame));
            }
        }
    }

    /** The labels of the widgets hidden among a screen's children, in order, for the play tests. */
    String report(List<? extends GuiEventListener> children) {
        return children.stream().filter(covered::contains)
            .map(child -> ((AbstractWidget) child).getMessage().getString()).collect(Collectors.joining(","));
    }

    // A widget hidden as a popup comes over it, and shown again once the popup is off it, if it hid it.
    private void cover(AbstractWidget widget, boolean under) {
        if (under && Widgets.shown(widget)) {
            Widgets.show(widget, false);
            covered.add(widget);
        } else if (!under && covered.remove(widget)) {
            Widgets.show(widget, true);
        }
    }

    private static boolean overlaps(AbstractWidget widget, int[] box) {
        return widget.getX() < box[2] && widget.getX() + widget.getWidth() > box[0] && widget.getY() < box[3]
            && widget.getY() + widget.getHeight() > box[1];
    }
}
