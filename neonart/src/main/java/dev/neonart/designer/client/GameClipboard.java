package dev.neonart.designer.client;

import dev.neonart.design.DesignClips;
import dev.neonart.design.rules.Design;
import dev.neonart.designer.rules.Clipboard;
import java.util.Optional;
import net.minecraft.client.Minecraft;

/**
 * The system's clipboard, as the game's keyboard reads and writes it, holding tubes copied in the designer as one line
 * of text ({@link DesignClips}).
 */
final class GameClipboard implements Clipboard {
    @Override
    public Optional<Design> tubes() {
        return DesignClips.unclip(text());
    }

    /** Tubes written as a clip: whether the clipboard holds it after, as a system may take nothing. */
    @Override
    public boolean write(Design tubes) {
        String clip = DesignClips.clip(tubes);
        Minecraft.getInstance().keyboardHandler.setClipboard(clip);
        return clip.equals(text());
    }

    /** The clipboard's text: empty where it holds none, or no text. */
    String text() {
        String text = Minecraft.getInstance().keyboardHandler.getClipboard();
        return text == null ? "" : text;
    }
}
