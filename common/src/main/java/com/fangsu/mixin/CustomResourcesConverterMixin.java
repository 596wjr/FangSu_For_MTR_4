package com.fangsu.mixin;

import com.fangsu.train.VehicleOverride;
import org.mtr.core.serializer.JsonReader;
import org.mtr.legacy.resource.CustomResourcesConverter;
import org.mtr.libraries.com.google.gson.JsonObject;
import org.mtr.mod.resource.CustomResources;
import org.mtr.mod.resource.ResourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CustomResourcesConverter.class, remap = false)
public abstract class CustomResourcesConverterMixin {
    @Inject(method = "convert", at = @At("RETURN"), cancellable = true)
    private static void fangsu$mergeFormats(JsonObject root, ResourceProvider provider,
            CallbackInfoReturnable<CustomResources> callback) {
        if (!root.has("custom_trains") && !root.has("custom_signs")) {
            return;
        }

        // MTR 返回旧格式转换结果后，从同一文件补齐原生资源。
        var legacy = (CustomResourcesSchemaAccessor) (Object) callback.getReturnValue();
        legacy.fangsu$getVehicles().forEach(vehicle -> ((VehicleOverride) (Object) vehicle).fangsu$markLegacy());
        var resources = new CustomResources(new JsonReader(root), provider);
        var lists = (CustomResourcesSchemaAccessor) (Object) resources;
        lists.fangsu$getVehicles().addAll(0, legacy.fangsu$getVehicles());
        lists.fangsu$getSigns().addAll(0, legacy.fangsu$getSigns());
        callback.setReturnValue(resources);
    }
}
