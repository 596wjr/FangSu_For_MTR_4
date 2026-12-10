package com.fangsu.mixin;

import org.mtr.mapping.holder.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "org.mtr.mod.resource.ModelPropertiesPart$PartDetails", remap = false)
public interface TrainDoorPositionAccessor {
    @Accessor("doorway")
    Box fangsu$getDoorway();

    @Accessor("x")
    double fangsu$getX();

    @Accessor("y")
    double fangsu$getY();

    @Accessor("z")
    double fangsu$getZ();

    @Accessor("flipped")
    boolean fangsu$isFlipped();
}
