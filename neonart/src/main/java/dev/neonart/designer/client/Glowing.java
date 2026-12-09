package dev.neonart.designer.client;

import dev.neonart.designer.rules.Chrome;
import java.util.List;

/**
 * A control that glows round itself while it is selected or lit, its glow drawn by the screen under every control at
 * once, before any is drawn, so that no control's focus ring lies under a neighbor's glow.
 */
interface Glowing {
    /** The glow round the control as it is now, or nothing while it isn't shown, selected or lit. */
    List<Chrome.Fill> glow();
}
