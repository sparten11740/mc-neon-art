plugins {
    id("dev.kikugie.stonecutter")
}

// The node the IDE shows and runs; switch with the "Set active project to ..." tasks, and back before committing.
stonecutter active "1.21.1-neoforge"

stonecutter parameters {
    // `//? if fabric`, `//? if neoforge` and `//? if forge` in the sources, from the loader half of the node's name.
    val loader = current.project.substringAfterLast('-')
    constants.match(loader, "fabric", "neoforge", "forge")

    // Plain renames, swapped in for the versions from the checked-in node (1.21.1) up that have them. Anything beyond a
    // rename goes in `//? if` blocks or a version tree (version-sources.gradle.kts). Each rule names the earliest
    // release with the new name, has a use, and keeps its new text out of the code as checked in, as switching the
    // active node runs the rules backwards over it.
    fun rename(since: String, from: String, to: String) =
        replacements.string(current.parsed >= since) { replace(from, to) }

    // The same for 1.20.1, older than the checked-in node: each gives the name the shared code's has there.
    fun backport(from: String, to: String) = replacements.string(current.parsed < "1.21.1") { replace(from, to) }

    // Packets' codecs and payloads came after 1.20.1; its version tree has as much of them as the packets use.
    backport("net.minecraft.network.codec.", "dev.neonart.mc.codec.")
    backport("net.minecraft.network.protocol.common.custom.", "dev.neonart.mc.packet.")
    backport("net.minecraft.network.RegistryFriendlyByteBuf;", "dev.neonart.mc.packet.RegistryFriendlyByteBuf;")
    backport("BlockPos.STREAM_CODEC", "ByteBufCodecs.BLOCK_POS")
    backport("level.pathfinder.PathType;", "level.pathfinder.BlockPathTypes;")
    backport(" PathType ", " BlockPathTypes ")
    backport("PathType.", "BlockPathTypes.")

    rename("1.21.11", "resources.ResourceLocation;", "resources.Identifier;")
    rename("1.21.11", "ResourceLocation ", "Identifier ")
    rename("1.21.11", "<ResourceLocation, ", "<Identifier, ")
    rename("1.21.11", "ResourceLocation.", "Identifier.")
    // The game's utilities, its background workers among them, moved into its util package in 1.21.11.
    rename("1.21.11", "import net.minecraft.Util;", "import net.minecraft.util.Util;")
    // A block entity renderer's camera state moved among the level's render states in 26.1.
    rename("26.1", "renderer.state.CameraRenderState;", "renderer.state.level.CameraRenderState;")
    // Full brightness, as a light level a vertex carries, moved from the light texture to a util of its own in 26.1.
    rename("26.1", "net.minecraft.client.renderer.LightTexture;", "net.minecraft.util.LightCoordsUtil;")
    rename("26.1", "LightTexture.FULL_BRIGHT", "LightCoordsUtil.FULL_BRIGHT")
    // The GUI's drawing context became an extractor of render state in 26.1, and its text calls took shorter names.
    rename("26.1", "client.gui.GuiGraphics;", "client.gui.GuiGraphicsExtractor;")
    rename("26.1", "GuiGraphics graphics", "GuiGraphicsExtractor graphics")
    rename("26.1", "graphics.drawString(", "graphics.text(")
    rename("26.1", "graphics.renderItem(", "graphics.item(")
    rename("26.1", "graphics.renderItemDecorations(", "graphics.itemDecorations(")
    // Still water's source, as opposed to falling water's, lost its argument in 26.4.
    rename("26.4", "Fluids.WATER.getSource(false)", "Fluids.WATER.getSource()")
    // A block's sounds became a set in a registry, named by its key, in 26.4.
    rename("26.4", "world.level.block.SoundType;", "world.level.block.sounds.BlockSoundSets;")
    rename("26.4", "SoundType.GLASS", "BlockSoundSets.GLASS")
    // Fabric API split what hands geometry to the frame from what draws in it for 26.4.
    rename("26.4", "LevelRenderContext", "LevelSubmitContext")
}
