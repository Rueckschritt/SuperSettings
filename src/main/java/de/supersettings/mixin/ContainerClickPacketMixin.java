package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;

/** Höchstzahl an Plätzen, die ein Klick verändern darf: 128 reichen für 12 Reihen plus Inventar nicht. */
@Mixin(ServerboundContainerClickPacket.class)
public class ContainerClickPacketMixin {
	@ModifyConstant(method = "<clinit>", constant = @Constant(intValue = 128))
	private static int supersettings$moreSlots(int vanilla) {
		return 256;
	}
}
