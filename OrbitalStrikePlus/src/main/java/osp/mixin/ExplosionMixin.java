package osp.mixin;

import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.explosion.ExplosionImpl;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import osp.OSP;

@Mixin(ExplosionImpl.class)
public class ExplosionMixin {
    @Shadow @Final private ServerWorld world;
    @Shadow @Final private Entity entity;

    @Inject(method = "destroyBlocks", at = @At("HEAD"), cancellable = true)
    private void osp$record(List<BlockPos> positions, CallbackInfo ci) {
        if (!(entity instanceof TntEntity || entity instanceof TntMinecartEntity
            || entity instanceof net.minecraft.entity.boss.WitherEntity
            || entity instanceof net.minecraft.entity.projectile.WitherSkullEntity)) return;
        if (!OSP.breakBlocks) ci.cancel();
        else OSP.remember(world, positions);
    }
}
