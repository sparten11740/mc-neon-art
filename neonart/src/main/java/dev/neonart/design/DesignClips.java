package dev.neonart.design;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.neonart.design.rules.Design;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import javax.annotation.Nullable;

/**
 * Tubes copied in the designer, as text on the system's clipboard (docs/backlog/25-copy-paste-duplicate.md): one line,
 * {@link #PREFIX} and the design holding them, of the size they were copied from, as {@link DesignCodecs#CODEC} writes
 * it in JSON, deflated and in base64, so it survives a restart, another sign's designer and a message. It is read back
 * from anywhere in the clipboard's text, as a message may wrap it in words or quotes. Text that holds none, holds more
 * than {@link #MOST_CHARACTERS}, inflates past {@link #MOST_INFLATED} or to a design the codec refuses, as one past the
 * limits or off its grid, reads as none: a clip is trusted no more than a saved design.
 */
public final class DesignClips {
    /** What a clip starts with: the mod, and the version of what follows. */
    public static final String PREFIX = "neonart:1:";
    /** The most characters of clipboard text read for a clip. */
    static final int MOST_CHARACTERS = 64 * 1024;
    /** The most bytes a clip's JSON may inflate to. */
    static final int MOST_INFLATED = 64 * 1024;
    // A clip within any text: the prefix, then standard base64, which a message's markdown leaves as it is.
    private static final Pattern CLIP = Pattern.compile(Pattern.quote(PREFIX) + "([A-Za-z0-9+/]+={0,2})");

    private DesignClips() {
    }

    /** The clip of a design holding the tubes copied. */
    public static String clip(Design tubes) {
        JsonElement json = DesignCodecs.CODEC.encodeStart(JsonOps.INSTANCE, tubes)
            .getOrThrow(IllegalStateException::new);
        return wrapped(json.toString());
    }

    /** The design a clipboard's text holds a clip of, if it holds one that reads. */
    public static Optional<Design> unclip(@Nullable String text) {
        if (text == null || text.length() > MOST_CHARACTERS) {
            return Optional.empty();
        }
        Matcher found = CLIP.matcher(text);
        if (!found.find()) {
            return Optional.empty();
        }
        try {
            Optional<String> json = inflated(Base64.getDecoder().decode(found.group(1)));
            return json.flatMap(read -> DesignCodecs.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(read))
                .result());
        } catch (IllegalArgumentException | JsonParseException | DataFormatException e) {
            return Optional.empty();
        }
    }

    /** A clip of JSON as given, deflated and in base64 after the prefix: what {@link #clip} writes, for tests. */
    static String wrapped(String json) {
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        deflater.setInput(json.getBytes(StandardCharsets.UTF_8));
        deflater.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        while (!deflater.finished()) {
            out.write(chunk, 0, deflater.deflate(chunk));
        }
        deflater.end();
        return PREFIX + Base64.getEncoder().encodeToString(out.toByteArray());
    }

    // The text deflated bytes inflate to; none past the most, or cut short.
    private static Optional<String> inflated(byte[] deflated) throws DataFormatException {
        Inflater inflater = new Inflater();
        inflater.setInput(deflated);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        try {
            while (!inflater.finished() && out.size() <= MOST_INFLATED) {
                int got = inflater.inflate(chunk);
                if (got == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    return Optional.empty();
                }
                out.write(chunk, 0, got);
            }
            return out.size() > MOST_INFLATED ? Optional.empty()
                : Optional.of(out.toString(StandardCharsets.UTF_8));
        } finally {
            inflater.end();
        }
    }
}
