package com.fangsu.mixin;

import com.fangsu.train.Mtr4FreeTrainModels;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.mtr.mapping.mapper.OptimizedModel;
import org.mtr.mod.resource.OptimizedModelWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = OptimizedModelWrapper.ObjModelWrapper.class, remap = false)
public abstract class FreeTrainModelPositionMixin {
    @WrapOperation(method = "addTransformation", at = @At(value = "INVOKE",
            target = "Lorg/mtr/mapping/mapper/OptimizedModel$ObjModel;addTransformation(Lorg/mtr/mapping/mapper/OptimizedModel$ShaderType;DDDZ)V"))
    private void fangsu$positionFlippedMesh(OptimizedModel.ObjModel model, OptimizedModel.ShaderType shader,
                                           double x, double y, double z, boolean flipped, Operation<Void> original) {
        var loading = Mtr4FreeTrainModels.current();
        if (flipped && loading != null && loading.free()) {
            // OBJ 先平移再旋转。预先反转 X/Z 位移，得到与原生 BBModel 先旋转模型再平移相同的位置。
            x = -x;
            z = -z;
        }
        original.call(model, shader, x, y, z, flipped);
    }
}
