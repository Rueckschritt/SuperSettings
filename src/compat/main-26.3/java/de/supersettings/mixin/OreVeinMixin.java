package de.supersettings.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import de.supersettings.Live;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.OreVeinRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;

/** Große Eisen- und Kupferadern an/aus (Minecraft 26.3 und 26.4). */
@Mixin(OreVeinRule.class)
public class OreVeinMixin {
	@Inject(method = "compile", at = @At("HEAD"), cancellable = true)
	private void supersettings$veins(MaterialRuleContext context, CallbackInfoReturnable<RuleEvaluator> cir) {
		if (!Live.get().oreVeins) cir.setReturnValue((x, y, z) -> null);
	}
}
