package com.fangsu.mixin;

import org.mtr.core.data.PathData;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.core.path.SidingPathFinder;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 暴露 TSC {@link SidingPathFinder} 的私有 {@code tick(long)} 方法，供
 * {@link com.fangsu.utils.DepotPathGenerationManager} 的独立工作线程逐段全速寻路。
 * 提交任务前，将该任务的寻路器切换到独立的路网快照。
 * <p>
 * MTR 运行时为官方映射（mojmap），方法名即源码名，故 remap=false。
 * {@code tick} 在类内唯一（javap 复核过）。注意 fastutil 运行期已搬迁为
 * {@code org.mtr.libraries.it.unimi.dsi.fastutil.*}，升级 TSC 时需 javap 复核。
 */
@Mixin(value = SidingPathFinder.class, remap = false)
public interface SidingPathFinderAccessorMixin {

    @Invoker("tick")
    ObjectArrayList<PathData> fangsu$invokeTick(long cruisingAltitude);

    @Mutable
    @Accessor("positionsToRail")
    void fangsu$setPositionsToRail(Object2ObjectOpenHashMap<Position, Object2ObjectOpenHashMap<Position, Rail>> positionsToRail);

    @Mutable
    @Accessor("runwaysInbound")
    void fangsu$setRunwaysInbound(Object2ObjectOpenHashMap<Position, Rail> runwaysInbound);

    @Mutable
    @Accessor("runwaysOutbound")
    void fangsu$setRunwaysOutbound(ObjectOpenHashSet<Position> runwaysOutbound);
}
