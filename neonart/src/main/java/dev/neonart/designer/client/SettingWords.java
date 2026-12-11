package dev.neonart.designer.client;

import dev.neonart.design.rules.Effect;
import dev.neonart.designer.rules.Words;
import dev.neonart.lettering.rules.Lettering;
import java.util.Arrays;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;

/**
 * The words a setting's button and menu show beside its icon: an effect's or a font's name alone, its label's words
 * after what every one of its set's labels begins with ("Effect: " for the effects in English), which they leave out.
 */
final class SettingWords {
    private SettingWords() {
    }

    /** An effect's name alone. */
    static String effect(Effect effect) {
        String shared = prefix(Arrays.stream(Effect.values()).map(SettingWords::effectLabel));
        return effectLabel(effect).getString().substring(shared.length());
    }

    /** A font's name alone. */
    static String font(Lettering.Style style) {
        String shared = prefix(Arrays.stream(Lettering.Style.values()).map(SettingWords::fontLabel));
        return fontLabel(style).getString().substring(shared.length());
    }

    // An effect's label, its name after what every effect's begins with.
    private static Component effectLabel(Effect effect) {
        return Labels.of("effect." + effect.name());
    }

    // A font's label, as an effect's.
    private static Component fontLabel(Lettering.Style style) {
        return Labels.of("font." + style.name());
    }

    // The words every label of a set begins with ("Effect: " for the effects in English), which a button showing one
    // of them leaves out beside its icon ({@link Words#shared}).
    private static String prefix(Stream<Component> set) {
        return Words.shared(set.map(Component::getString).toList());
    }

}
