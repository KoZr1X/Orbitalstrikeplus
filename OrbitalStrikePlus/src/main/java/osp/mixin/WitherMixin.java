package osp.mixin;

import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import osp.OSP;

@Mixin(WitherEntity.class)
public class WitherMixin {
    @Redirect(method = "mobTick", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/world/ServerWorld;breakBlock(Lnet/minecraft/util/math/BlockPos;ZLnet/minecraft/entity/Entity;)Z"))
    private boolean osp$break(ServerWorld world, BlockPos pos, boolean drop, Entity breaker) {
        if (!OSP.breakBlocks) return false;
        OSP.remember(world, List.of(pos));
        return world.breakBlock(pos, drop, breaker);
    }
}
