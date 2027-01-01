package net.ena.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.PathType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(Mob.class)
public interface MobPathfindingMalusAccessor {
    @Accessor("pathfindingMalus")
    Map<PathType, Float> ena$getLocalPathfindingMalus();
}
