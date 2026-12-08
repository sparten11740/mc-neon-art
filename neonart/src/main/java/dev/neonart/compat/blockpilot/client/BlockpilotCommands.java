package dev.neonart.compat.blockpilot.client;

import dev.blockpilot.api.BlockpilotApi;
import dev.blockpilot.api.CommandSpec;
import dev.blockpilot.api.Fields;
import dev.blockpilot.api.Result;
import dev.neonart.NeonArt;
import dev.neonart.client.ClientPlatform;
import dev.neonart.light.client.SignHalos;
import java.util.function.Consumer;

/**
 * Neon Art's commands for Blockpilot, which plays the development client in the play tests: what the eye cannot tell
 * from a frame. {@code neonart:halos} says what the last frame wrote of the signs' halos over a light renderer's light,
 * so a play test can tell a halo giving way to its light from one stuck whole. Run on the client thread, as the halos
 * are written. Entered by {@link dev.neonart.compat.Compat}'s client table where Blockpilot is loaded.
 */
public final class BlockpilotCommands implements Consumer<ClientPlatform> {
    @Override
    public void accept(ClientPlatform platform) {
        BlockpilotApi.register(NeonArt.MOD_ID, CommandSpec.query("halos", (context, args) -> halos())
            .help("what the last frame wrote of the signs' halos over a light renderer's light")
            .field("drawn", "signs drawn with their glow left out of the frame's pass, for their halo over the light")
            .field("whole", "the quads those halos hold, whole")
            .field("written", "the quads written, at any strength: none once every light shows whole")
            .field("crowded", "signs whose halos found no room, drawing their glow in the pass"));
    }

    private static Result halos() {
        SignHalos.Frame frame = SignHalos.lastFrame();
        return Result.ok(new Fields().put("drawn", frame.drawn()).put("whole", frame.whole())
            .put("written", frame.written()).put("crowded", frame.crowded()));
    }
}
