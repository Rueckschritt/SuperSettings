package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

/** Spielsprache von jemandem, der gerade beitritt. */
@Mixin(ServerConfigurationPacketListenerImpl.class)
public interface ConfigurationListenerAccessor {
	@Accessor("clientInformation")
	ClientInformation supersettings$clientInformation();
}
