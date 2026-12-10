package com.fangsu.mixin;

import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.mod.generated.resource.ModelPropertiesPartSchema;
import org.mtr.mod.resource.PartType;
import org.mtr.mod.resource.RenderStage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ModelPropertiesPartSchema.class, remap = false)
public interface TrainModelPartTypeAccessor {
    @Accessor("type")
    PartType fangsu$getType();

    @Accessor("names")
    ObjectArrayList<String> fangsu$getNames();

    @Accessor("renderStage")
    RenderStage fangsu$getRenderStage();

    @Accessor("flashOnTime")
    long fangsu$getFlashOnTime();

    @Accessor("flashOffTime")
    long fangsu$getFlashOffTime();

    @Accessor("renderFromOpeningDoorTime")
    long fangsu$getRenderFromOpeningDoorTime();

    @Accessor("renderUntilOpeningDoorTime")
    long fangsu$getRenderUntilOpeningDoorTime();

    @Accessor("renderFromClosingDoorTime")
    long fangsu$getRenderFromClosingDoorTime();

    @Accessor("renderUntilClosingDoorTime")
    long fangsu$getRenderUntilClosingDoorTime();
}
