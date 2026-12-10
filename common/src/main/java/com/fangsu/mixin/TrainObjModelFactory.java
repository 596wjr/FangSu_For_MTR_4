package com.fangsu.mixin;

import org.mtr.mapping.mapper.OptimizedModel;
import org.mtr.mapping.render.model.RawMesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Mixin(value = OptimizedModel.ObjModel.class, remap = false)
public interface TrainObjModelFactory {
    @Invoker("<init>")
    static OptimizedModel.ObjModel fangsu$create(List<RawMesh> meshes, boolean flipTextureV,
                                                float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        throw new AssertionError();
    }
}
