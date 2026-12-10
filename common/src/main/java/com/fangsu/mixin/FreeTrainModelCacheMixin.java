package com.fangsu.mixin;

import com.fangsu.train.Mtr4FreeTrainModels;
import com.fangsu.train.Mtr4KeyframedTrainDoor;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectSet;
import org.mtr.mod.render.DynamicVehicleModel;
import org.mtr.mod.resource.ModelProperties;
import org.mtr.mod.resource.ModelPropertiesPart;
import org.mtr.mod.resource.OptimizedModelWrapper;
import org.mtr.mod.resource.PartCondition;
import org.mtr.mod.resource.PartType;
import org.mtr.mod.resource.PositionDefinitions;
import org.mtr.mod.resource.RenderStage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(value = DynamicVehicleModel.class, remap = false)
public abstract class FreeTrainModelCacheMixin {
    @Shadow @Final
    private Object2ObjectOpenHashMap<PartCondition, Object2ObjectOpenHashMap<RenderStage, ObjectArrayList<OptimizedModelWrapper.ObjModelWrapper>>> objModelsForPartConditionAndRenderStage;
    @Shadow @Final
    private Object2ObjectOpenHashMap<PartCondition, Object2ObjectOpenHashMap<RenderStage, ObjectArrayList<OptimizedModelWrapper.ObjModelWrapper>>> objModelsForPartConditionAndRenderStageDoorsClosed;

    @WrapOperation(method = "<init>(Lorg/mtr/mod/resource/BlockbenchModel;Lorg/mtr/mapping/holder/Identifier;Lorg/mtr/mod/resource/ModelProperties;Lorg/mtr/mod/resource/PositionDefinitions;Ljava/lang/String;)V",
            at = @At(value = "INVOKE", target = "Lorg/mtr/mod/resource/ModelProperties;addPartsIfEmpty(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectSet;)V"))
    private void fangsu$defaultFreeParts(ModelProperties properties, ObjectSet<String> names, Operation<Void> original) {
        var loading = Mtr4FreeTrainModels.current();
        original.call(properties, loading == null || !loading.free() ? names : loading.parts().keySet());
    }

    @WrapOperation(method = "<init>(Lorg/mtr/mod/resource/BlockbenchModel;Lorg/mtr/mapping/holder/Identifier;Lorg/mtr/mod/resource/ModelProperties;Lorg/mtr/mod/resource/PositionDefinitions;Ljava/lang/String;)V",
            at = @At(value = "INVOKE", target = "Lorg/mtr/mod/resource/ModelProperties;iterateParts(Ljava/util/function/Consumer;)V"))
    private void fangsu$cacheFreeParts(ModelProperties properties, Consumer<ModelPropertiesPart> nativeCache,
                                      Operation<Void> original, @Local(argsOnly = true) PositionDefinitions positions) {
        var loading = Mtr4FreeTrainModels.current();
        if (loading == null) {
            original.call(properties, nativeCache);
            return;
        }
        Consumer<ModelPropertiesPart> cache = part -> {
            var access = (TrainModelPartTypeAccessor) (Object) part;
            if (access.fangsu$getType() == PartType.NORMAL) {
                if (Mtr4KeyframedTrainDoor.cache(part, access, positions, properties.getModelYOffset(), loading)) return;
                if (loading.free()) {
                    part.writeCache(loading.parts(), positions, objModelsForPartConditionAndRenderStage,
                            objModelsForPartConditionAndRenderStageDoorsClosed, properties.getModelYOffset());
                    return;
                }
            }
            nativeCache.accept(part);
        };
        original.call(properties, cache);
    }
}
