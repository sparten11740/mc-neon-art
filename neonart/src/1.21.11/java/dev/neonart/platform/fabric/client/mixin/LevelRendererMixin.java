//? if fabric {
/*package dev.neonart.platform.fabric.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.neonart.platform.fabric.client.FabricClientPlatform;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=26.1 {
/^import net.minecraft.client.renderer.state.level.CameraRenderState;
^///?} else {
import net.minecraft.client.Camera;
import org.joml.Matrix4f;
//?}

/^* The moment the level is drawn, a shader pack's picture finished: each Fabric event for the level is earlier. ^/
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    //? if >=26.2 {
    /^@Inject(method = "render", require = 0, at = @At("RETURN"))
    ^///?} else
    @Inject(method = "renderLevel", require = 0, at = @At("RETURN"))
    //? if >=26.1 {
    /^private void neonart$afterLevel(CallbackInfo callback, @Local(argsOnly = true) CameraRenderState camera) {
        FabricClientPlatform.levelDrawn(camera.viewRotationMatrix, camera.pos);
    }
    ^///?} else {
    private void neonart$afterLevel(CallbackInfo callback, @Local(argsOnly = true, ordinal = 0) Matrix4f view,
        @Local(argsOnly = true) Camera camera) {
        FabricClientPlatform.levelDrawn(view, camera.position());
    }
    //?}
}
*///?}
