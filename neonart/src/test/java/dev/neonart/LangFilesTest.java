package dev.neonart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.neonart.design.rules.Backing;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Speed;
import dev.neonart.design.rules.Switching;
import dev.neonart.design.rules.Thickness;
import dev.neonart.designer.rules.DayDial;
import dev.neonart.designer.rules.Editor.Tool;
import dev.neonart.designer.rules.Palette;
import dev.neonart.designer.rules.Palette.Swatch;
import dev.neonart.lettering.rules.Lettering.Fit;
import dev.neonart.lettering.rules.Lettering.Style;
import dev.neonart.shapes.rules.Frames;
import dev.neonart.shapes.rules.Shape;
import dev.neonart.templates.rules.Templates;
import dev.neonart.templates.rules.Templates.Template;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The lang files the generator writes from tools/resources, English and German: they hold the same keys, each German
 * line takes as many arguments as its English one, and every key the code names is in both. The code names a key as
 * the first argument of {@code Component.translatable}, or of a helper handing its first argument on to one under a
 * prefix of its own (as the designer's {@code label}); each file's string constants and the mod's id are filled in.
 * Where part of a key is worked out as the game runs (an effect's name, a reason), {@link #RANGES} says what that part
 * may be, and a key named in any other way fails the test until it says so too.
 */
class LangFilesTest {
    private static final String LANG = "/assets/" + NeonArt.MOD_ID + "/lang/";
    private static final String TRANSLATABLE = "Component.translatable(";
    private static final Pattern CONSTANT = Pattern.compile("static final String (\\w+) = ([^;]+);");
    /** A method taking a string first, the body it opens after its parameters. */
    private static final Pattern STRING_FIRST = Pattern.compile("\\b(\\w+)\\(String (\\w+)[,)][^{;]*\\{");
    /** What a helper hands on: a prefix and its parameter, lowercased or as it is. */
    private static final Pattern HANDED_ON =
        Pattern.compile("\"([^\"]*)\" \\+ (\\w+)(\\.toLowerCase\\(Locale\\.ROOT\\))?");
    private static final Pattern MOD_ID = Pattern.compile("\\b(?:NeonArt\\.)?MOD_ID\\b");
    private static final Pattern ENUM_NAME = Pattern.compile("\\b[A-Z]\\w*\\.([A-Z][A-Z0-9_]*)\\.name\\(\\)");
    private static final Pattern JOINED = Pattern.compile("\"([^\"]*)\" \\+ \"([^\"]*)\"");
    private static final Pattern LITERAL = Pattern.compile("\"([^\"]*)\"");
    private static final Pattern EITHER = Pattern.compile("[^\"]*\\? \"([^\"]*)\" : \"([^\"]*)\"");
    private static final Pattern LEADING = Pattern.compile("\"([^\"]*)\" \\+ (.+)");
    private static final Pattern TRAILING = Pattern.compile("(.+) \\+ \"([^\"]*)\"");
    private static final Pattern ARGUMENT = Pattern.compile("%(\\d+\\$)?[sd]");

    /**
     * What each part of a key worked out as the game runs may be, by its file and its code with constants filled in, as
     * the code has it before any helper lowercases it.
     */
    private static final Map<String, Supplier<List<String>>> RANGES = Map.ofEntries(
        Map.entry("SettingMenus.java: effect.name()", () -> names(Effect.values())),
        Map.entry("SettingMenus.java: style.name()", () -> names(Style.values())),
        Map.entry("SettingMenus.java: style.name().toLowerCase(Locale.ROOT)",
            () -> names(Style.values()).stream().map(name -> name.toLowerCase(Locale.ROOT)).toList()),
        Map.entry("SettingMenus.java: switching.name()", () -> names(Switching.values())),
        Map.entry("SettingMenus.java: backing.name()", () -> names(Backing.values())),
        Map.entry("DesignerScreen.java: backing.name()", () -> names(Backing.values())),
        Map.entry("ToolbarPart.java: host.gestures().editor().design().backing().name()",
            () -> names(Backing.values())),
        Map.entry("SettingWords.java: effect.name()", () -> names(Effect.values())),
        Map.entry("SettingWords.java: style.name()", () -> names(Style.values())),
        Map.entry("DesignerScreen.java: template.id()", () -> Templates.NAMED.stream().map(Template::id).toList()),
        Map.entry("InspectorPart.java: thickness.name()", () -> names(Thickness.values())),
        Map.entry("InspectorPart.java: host.gestures().editor().effect().name()", () -> names(Effect.values())),
        Map.entry("DesignerScreen.java: switching.name()", () -> names(Switching.values())),
        Map.entry("InspectorPart.java: speed.name()", () -> names(Speed.values())),
        Map.entry("ToolbarPart.java: host.gestures().editor().design().switching().name()",
            () -> names(Switching.values())),
        Map.entry("HintLine.java: tool.name()", () -> names(Tool.values())),
        Map.entry("InspectorPart.java: host.gestures().editor().line().style().name()", () -> names(Style.values())),
        // A line set says nothing; every other fit says why the line isn't set.
        Map.entry("TypingPart.java: fit.name()",
            () -> Arrays.stream(Fit.values()).filter(fit -> fit != Fit.SET).map(Enum::name).toList()),
        Map.entry("DesignerScreen.java: shape.name()", () -> names(Shape.values())),
        Map.entry("DesignerScreen.java: swatch.name()", () -> Palette.SWATCHES.stream().map(Swatch::name).toList()),
        // drops: under size.drops as a size is under the mouse, size.dropped once picked; one tube or more, the
        // frame left off with them or alone.
        Map.entry("SizePickerPart.java: which", LangFilesTest::sizeDrops),
        Map.entry("SizePickerPart.java: key + frame + count", LangFilesTest::sizeDrops),
        Map.entry("FramePart.java: frame.name()", () -> names(Frames.Style.values())),
        // libraryHints: everything said of the library, for the room it takes.
        Map.entry("LibraryShelf.java: said", () -> List.of("saved", "replace", "replaced", "not_saved", "no_name",
            "no_library", "deleted", "not_deleted", "template_kept", "hint.template", "hint.saved", "hint.asking",
            "hint.tab.templates", "hint.tab.saved", "opened", "wrong_size")),
        Map.entry("LibraryPanel.java: about", () -> List.of("template", "asking", "saved")),
        // clipWords: what a clipboard key or a float came to, counting one tube or more.
        Map.entry("ClipPart.java: clipping.clip().name().toLowerCase(Locale.ROOT) + counted",
            () -> Stream.of("copied", "cut", "floating", "pasted")
                .flatMap(clip -> Stream.of(clip + ".one", clip + ".many")).toList()),
        Map.entry("BillRow.java: item.why()",
            () -> List.of("copper", "glass", "glass.acrylic", "concrete", "redstone", "dye")),
        Map.entry("DesignPackets.java: key", () -> List.of("edit_refused.gone", "edit_refused.changed",
            "edit_refused.too_far", "refused.not_allowed", "refused.chunk_full")),
        // The day's dial: its presets by name and what each does, and its arc's two ends.
        Map.entry("DayDialPart.java: presetKey(preset)", () -> presets("")),
        Map.entry("DayDialPart.java: presetKey(preset) + \".about\"", () -> presets(".about")),
        Map.entry("DayDialPart.java: endKey(end)", () -> Arrays.stream(DayDial.End.values())
            .map(end -> "hours." + end.name().toLowerCase(Locale.ROOT)).toList()));

    // What a resize may say it drops, under the mouse and once picked.
    private static List<String> sizeDrops() {
        return Stream.of("size.drops", "size.dropped").flatMap(key -> Stream.of(".one", ".many", ".frame",
            ".frame.one", ".frame.many").map(end -> key + end)).toList();
    }

    // The day's dial's presets' keys, each with an ending.
    private static List<String> presets(String ending) {
        return Arrays.stream(DayDial.Preset.values())
            .map(preset -> "hours." + preset.name().toLowerCase(Locale.ROOT) + ending).toList();
    }

    /** A Java file of the code: its name and class's, its code without comments, and its string constants. */
    private record Source(String file, String type, String code, Map<String, String> constants) {
    }

    /**
     * A method of a file handing its first argument on as a key: its name, the prefix it puts before it, whether it
     * lowercases it, and the argument of its own call to {@code Component.translatable}, filled in.
     */
    private record Helper(Source source, String name, String prefix, boolean lowered, String handedOn) {
    }

    @Test
    void bothLanguagesHoldTheSameKeys() throws IOException {
        Map<String, String> english = lang("en_us");
        Map<String, String> german = lang("de_de");
        assertTrue(english.size() > 100, "en_us.json holds " + english.size() + " keys");
        assertEquals(List.of(), missing(english.keySet(), german), "keys en_us.json has and de_de.json lacks");
        assertEquals(List.of(), missing(german.keySet(), english), "keys de_de.json has and en_us.json lacks");
    }

    @Test
    void eachGermanLineTakesAsManyArgumentsAsItsEnglishOne() throws IOException {
        Map<String, String> english = lang("en_us");
        Map<String, String> german = lang("de_de");
        assertEquals(List.of(), english.keySet().stream().filter(german::containsKey)
            .filter(key -> takes(english.get(key)) != takes(german.get(key))).sorted().toList(),
            "keys whose German takes another number of arguments than their English");
    }

    @Test
    void everyKeyTheCodeNamesIsInBothLangFiles() throws IOException {
        List<Source> sources = sources();
        List<Helper> helpers = sources.stream().flatMap(source -> helpers(source).stream()).toList();
        Set<String> named = new TreeSet<>();
        List<String> unread = new ArrayList<>();
        for (Source source : sources) {
            named.addAll(keysIn(source, helpers, unread));
        }
        assertEquals(List.of(), unread, "keys named in a way this test can't read: say in RANGES what they may be");
        // Each way of naming a key, seen read: whole, through a helper, by an enum's constant or a range, with an end.
        assertTrue(named.containsAll(List.of("item.neonart.neon_sign.blank", "neonart.sign.copied",
            "neonart.designer.undo",
            "neonart.sign.refused.no_wall", "neonart.designer.draw", "neonart.designer.backing.acrylic",
            "neonart.designer.effect.write_on.about", "neonart.designer.library.hint.asking",
            "neonart.designer.bill.dye", "neonart.designer.color.rose")), "keys read from the code: " + named);
        for (String locale : List.of("en_us", "de_de")) {
            assertEquals(List.of(), missing(named, lang(locale)), "keys the code names that " + locale + ".json lacks");
        }
    }

    // The keys a file names: in its calls to Component.translatable but its helpers' own, and in its calls to any
    // helper; the code of each it can't read added to those unread.
    private static List<String> keysIn(Source source, List<Helper> helpers, List<String> unread) {
        List<String> keys = new ArrayList<>();
        Set<String> handedOn = new TreeSet<>(helpers.stream().filter(helper -> helper.source() == source)
            .map(Helper::handedOn).toList());
        for (String argument : arguments(source.code(), Pattern.quote(TRANSLATABLE))) {
            String key = filledIn(source, argument);
            if (!handedOn.contains(key)) {
                keys.addAll(values(source, key, unread));
            }
        }
        for (Helper helper : helpers) {
            keys.addAll(keysThrough(helper, source, unread));
        }
        return keys;
    }

    // The keys a file names through a helper: called by its name alone in its own file, by its class's elsewhere.
    private static List<String> keysThrough(Helper helper, Source source, List<String> unread) {
        String call = helper.source() == source ? "(?<![\\w.])" + helper.name() + "\\("
            : "\\b" + helper.source().type() + "\\." + helper.name() + "\\(";
        return arguments(source.code(), call).stream().filter(argument -> !argument.startsWith("String "))
            .flatMap(argument -> values(source, filledIn(source, argument), unread).stream())
            .map(value -> helper.prefix() + (helper.lowered() ? value.toLowerCase(Locale.ROOT) : value)).toList();
    }

    // What a key's code, filled in, may come to: a string, either of two, or a range's each with what stands before
    // and after it; nothing where RANGES doesn't say, the code added to those unread.
    private static List<String> values(Source source, String code, List<String> unread) {
        Matcher whole = LITERAL.matcher(code);
        Matcher either = EITHER.matcher(code);
        if (whole.matches() || either.matches()) {
            return whole.matches() ? List.of(whole.group(1)) : List.of(either.group(1), either.group(2));
        }
        Matcher leading = LEADING.matcher(code);
        String before = leading.matches() ? leading.group(1) : "";
        String rest = leading.matches() ? leading.group(2) : code;
        Matcher trailing = TRAILING.matcher(rest);
        String after = trailing.matches() ? trailing.group(2) : "";
        String middle = trailing.matches() ? trailing.group(1) : rest;
        Supplier<List<String>> range = RANGES.get(source.file() + ": " + middle);
        if (range == null) {
            unread.add(source.file() + ": " + code);
            return List.of();
        }
        return range.get().stream().map(part -> before + part + after).toList();
    }

    // The methods of a file that hand their first argument on as a key, under a prefix.
    private static List<Helper> helpers(Source source) {
        List<Helper> helpers = new ArrayList<>();
        Matcher method = STRING_FIRST.matcher(source.code());
        while (method.find()) {
            String body = source.code().substring(method.end() - 1, closing(source.code(), method.end() - 1));
            arguments(body, Pattern.quote(TRANSLATABLE)).stream().map(argument -> filledIn(source, argument))
                .map(HANDED_ON::matcher).filter(Matcher::matches).filter(hand -> hand.group(2).equals(method.group(2)))
                .findFirst().ifPresent(hand -> helpers.add(new Helper(source, method.group(1), hand.group(1),
                    hand.group(3) != null, hand.group())));
        }
        return helpers;
    }

    // A key's code with the mod's id, the file's string constants and enum constants' names filled in, and strings
    // side by side joined.
    private static String filledIn(Source source, String code) {
        String filled = MOD_ID.matcher(code).replaceAll(Matcher.quoteReplacement("\"" + NeonArt.MOD_ID + "\""));
        for (Map.Entry<String, String> constant : source.constants().entrySet()) {
            filled = filled.replaceAll("(?<![\\w.])" + constant.getKey() + "\\b",
                Matcher.quoteReplacement("\"" + constant.getValue() + "\""));
        }
        filled = ENUM_NAME.matcher(filled).replaceAll("\"$1\"");
        String before = "";
        while (!filled.equals(before)) {
            before = filled;
            filled = JOINED.matcher(filled).replaceFirst("\"$1$2\"");
        }
        return filled;
    }

    // The first argument of each call in some code, found by a pattern ending at its opening parenthesis.
    private static List<String> arguments(String code, String call) {
        List<String> found = new ArrayList<>();
        Matcher calls = Pattern.compile(call).matcher(code);
        while (calls.find()) {
            found.add(firstArgument(code, calls.end()));
        }
        return found;
    }

    // The first argument of a call, from just past its opening parenthesis: up to a comma or the closing parenthesis
    // outside any other parentheses and strings.
    private static String firstArgument(String code, int from) {
        int depth = 0;
        for (int at = from; at < code.length(); at = endOfToken(code, at)) {
            char next = code.charAt(at);
            if (depth == 0 && (next == ',' || next == ')')) {
                return code.substring(from, at).strip();
            }
            depth += next == '(' ? 1 : next == ')' ? -1 : 0;
        }
        throw new AssertionError("a call without its end: " + code.substring(from, Math.min(code.length(), from + 80)));
    }

    // Where the brace opening at a place closes, past it.
    private static int closing(String code, int open) {
        int depth = 0;
        for (int at = open; at < code.length(); at = endOfToken(code, at)) {
            depth += code.charAt(at) == '{' ? 1 : code.charAt(at) == '}' ? -1 : 0;
            if (depth == 0) {
                return at + 1;
            }
        }
        throw new AssertionError("a brace never closed");
    }

    // Where the token at a place ends: a comment, a string or character, or a character of code.
    private static int endOfToken(String text, int at) {
        if (text.startsWith("//", at)) {
            int end = text.indexOf('\n', at);
            return end < 0 ? text.length() : end;
        }
        if (text.startsWith("/*", at)) {
            return text.indexOf("*/", at + 2) + 2;
        }
        char quote = text.charAt(at);
        if (quote != '"' && quote != '\'') {
            return at + 1;
        }
        int end = at + 1;
        while (text.charAt(end) != quote) {
            end += text.charAt(end) == '\\' ? 2 : 1;
        }
        return end + 1;
    }

    /** The Java of the code's trees, each file without its comments, on one line, with its string constants. */
    private static List<Source> sources() throws IOException {
        List<Source> sources = new ArrayList<>();
        for (Path file : Sources.javaFiles(Sources.codeTrees())) {
            String code = withoutComments(Files.readString(file)).replaceAll("\\s+", " ");
            String name = file.getFileName().toString();
            Source bare = new Source(name, name.substring(0, name.length() - ".java".length()), code, Map.of());
            sources.add(new Source(bare.file(), bare.type(), code, constants(bare)));
        }
        return sources;
    }

    // The string constants of a file whose values are strings once the mod's id and those before are filled in.
    private static Map<String, String> constants(Source source) {
        Map<String, String> constants = new HashMap<>();
        Matcher constant = CONSTANT.matcher(source.code());
        while (constant.find()) {
            Source sofar = new Source(source.file(), source.type(), source.code(), Map.copyOf(constants));
            Matcher value = LITERAL.matcher(filledIn(sofar, constant.group(2).strip()));
            if (value.matches()) {
                constants.put(constant.group(1), value.group(1));
            }
        }
        return Map.copyOf(constants);
    }

    // Java with its comments left out, its strings kept.
    private static String withoutComments(String text) {
        StringBuilder code = new StringBuilder();
        int at = 0;
        while (at < text.length()) {
            int end = endOfToken(text, at);
            code.append(text.startsWith("//", at) || text.startsWith("/*", at) ? " " : text.substring(at, end));
            at = end;
        }
        return code.toString();
    }

    // A language's lines, as the build put its lang file on the class path.
    private static Map<String, String> lang(String locale) throws IOException {
        try (InputStream in = LangFilesTest.class.getResourceAsStream(LANG + locale + ".json")) {
            assertTrue(in != null, "no " + locale + ".json on the class path");
            Map<String, String> lines = new HashMap<>();
            for (Map.Entry<String, JsonElement> line : JsonParser.parseString(
                new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
                lines.put(line.getKey(), line.getValue().getAsString());
            }
            return lines;
        }
    }

    // The keys of some that a language's lines lack, in order.
    private static List<String> missing(Set<String> keys, Map<String, String> lines) {
        return keys.stream().filter(key -> !lines.containsKey(key)).sorted().toList();
    }

    // How many arguments a line takes.
    private static long takes(String line) {
        return ARGUMENT.matcher(line).results().count();
    }

    // An enum's constants' names.
    private static List<String> names(Enum<?>[] constants) {
        return Arrays.stream(constants).map(Enum::name).toList();
    }
}
