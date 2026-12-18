package dev.neonart.design;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.List;
//? if <1.21.1 {
/*import com.mojang.serialization.DataResult;
import dev.neonart.mc.StrictField;
*///?}

/** The fields a design is saved as, read and refused alike on every version, whose codecs differ in that. */
final class SavedFields {
    private SavedFields() {
    }

    /** A field left out at its default and read as it where missing; one that does not read is refused. */
    static <T> MapCodec<T> optional(Codec<T> codec, String name, T fallback) {
        //? if >=1.21.1 {
        return codec.optionalFieldOf(name, fallback);
        //?} else
        /*return new StrictField<>(codec, name, fallback);*/
    }

    /** A field left out at its default and read as it where missing or where it does not read. */
    static <T> MapCodec<T> lenient(Codec<T> codec, String name, T fallback) {
        //? if >=1.21.1 {
        return codec.lenientOptionalFieldOf(name, fallback);
        //?} else
        /*return codec.optionalFieldOf(name, fallback);*/
    }

    /** A list of so many at most; a longer one is refused. */
    static <T> Codec<List<T>> atMost(Codec<T> codec, int most) {
        //? if >=1.21.1 {
        return codec.listOf(0, most);
        //?} else {
        /*return codec.listOf().comapFlatMap(list -> list.size() <= most ? DataResult.success(list)
            : DataResult.error(() -> "a list of " + list.size() + " where " + most + " fit"), list -> list);
        *///?}
    }
}
