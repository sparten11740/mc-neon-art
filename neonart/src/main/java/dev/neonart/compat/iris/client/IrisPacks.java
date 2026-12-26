package dev.neonart.compat.iris.client;

import dev.neonart.NeonArt;
import dev.neonart.client.ClientPlatform;
import dev.neonart.client.ShaderPacks;
import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * Asks Iris, or Oculus, its port to Forge with the same API, whether a shader pack is on. Reached by name, as the one
 * call is the same in every version of both, so no node needs a jar of theirs to compile against.
 */
public final class IrisPacks implements Consumer<ClientPlatform> {
    private final Object iris;
    private final Method packInUse;
    private boolean failed;

    /** Finds the API; where a version has it otherwise, says so by the exception, and Neon Art goes on without. */
    public IrisPacks() throws ReflectiveOperationException {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            iris = api.getMethod("getInstance").invoke(null);
            packInUse = api.getMethod("isShaderPackInUse");
        } catch (ClassNotFoundException e) {
            // Not as it is thrown, which would say that Neon Art was built without this class.
            throw new ReflectiveOperationException("Iris's API is not where it was", e);
        }
    }

    @Override
    public void accept(ClientPlatform platform) {
        ShaderPacks.askedOf(this::packInUse);
    }

    // Whether a pack is on; none from the first time Iris fails to say, as signs only look worse so.
    private boolean packInUse() {
        if (failed) {
            return false;
        }
        try {
            return (boolean) packInUse.invoke(iris);
        } catch (ReflectiveOperationException e) {
            failed = true;
            NeonArt.LOG.warn("Iris could not say whether a shader pack is on, so Neon Art takes it for off", e);
            return false;
        }
    }
}
