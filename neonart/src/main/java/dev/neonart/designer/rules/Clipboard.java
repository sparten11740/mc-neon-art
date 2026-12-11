package dev.neonart.designer.rules;

import dev.neonart.design.rules.Design;
import java.util.Optional;

/**
 * The system's clipboard as the designer reads and writes tubes on it, each version's screen writing them as text
 * (docs/backlog/25-copy-paste-duplicate.md).
 */
public interface Clipboard {
    /** A clipboard holding nothing and taking nothing, as a test's or a screen's before it opens. */
    Clipboard NONE = new Clipboard() {
        @Override
        public Optional<Design> tubes() {
            return Optional.empty();
        }

        @Override
        public boolean write(Design tubes) {
            return false;
        }
    };

    /** The tubes the clipboard holds a clip of, in a design the size they were copied from; none if it holds none. */
    Optional<Design> tubes();

    /** Tubes written to the clipboard as a clip: whether they were, as it may take nothing. */
    boolean write(Design tubes);
}
