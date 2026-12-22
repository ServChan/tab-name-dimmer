package org.lts.tablens.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.lts.tablens.TabLensClient;
import org.lts.tablens.TabLensConfig;
import org.lts.tablens.LineOfSightCache;
import org.lts.tablens.ServerScopeTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityGlowingMixin {

    @org.spongepowered.asm.mixin.Unique
    private TabLensConfig.Match tabNameDimmer$glowingMatch(Player player, TabLensConfig config) {
        TabLensConfig.Match match = config.findMatch(player.getGameProfile().name(), ServerScopeTracker.currentScope());
        if (!config.enabled || match == null || !match.group().glowingEnabled) {
            return null;
        }
        if (player.isSpectator() || player.isInvisible() || player.isCrouching()) {
            return null;
        }
        return LineOfSightCache.INSTANCE.canSee(player) ? match : null;
    }

    @Inject(method = "isCurrentlyGlowing", at = @At("RETURN"), cancellable = true)
    private void tabNameDimmer$onIsCurrentlyGlowing(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && (Object) this instanceof Player player) {
            if (TabLensClient.isActivationActive() && TabLensClient.isTabListOpen()) {
                TabLensConfig config = TabLensConfig.current();
                if (tabNameDimmer$glowingMatch(player, config) != null) {
                    cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void tabNameDimmer$onGetTeamColor(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this instanceof Player player) {
            if (TabLensClient.isActivationActive() && TabLensClient.isTabListOpen()) {
                TabLensConfig config = TabLensConfig.current();
                TabLensConfig.Match match = tabNameDimmer$glowingMatch(player, config);
                if (match != null) {
                    cir.setReturnValue(match.group().color);
                }
            }
        }
    }

}
