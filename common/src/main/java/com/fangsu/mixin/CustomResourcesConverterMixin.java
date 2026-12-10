package com.fangsu.mixin;

import com.fangsu.train.VehicleOverride;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.mtr.core.serializer.JsonReader;
import org.mtr.legacy.resource.CustomResourcesConverter;
import org.mtr.libraries.com.google.gson.JsonObject;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.mod.resource.CustomResources;
import org.mtr.mod.resource.ResourceProvider;
import org.mtr.mod.resource.SignResource;
import org.mtr.mod.resource.VehicleResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CustomResourcesConverter.class, remap = false)
public abstract class CustomResourcesConverterMixin {
    @WrapOperation(method = "convert", at = @At(value = "NEW",
            target = "(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;)Lorg/mtr/mod/resource/CustomResources;"))
    private static CustomResources fangsu$mergeFormats(ObjectArrayList<VehicleResource> legacyVehicles,
            ObjectArrayList<SignResource> legacySigns, Operation<CustomResources> original,
            @Local(argsOnly = true) JsonObject root, @Local(argsOnly = true) ResourceProvider provider) {
        var legacy = (CustomResourcesSchemaAccessor) (Object) original.call(legacyVehicles, legacySigns);
        legacy.fangsu$getVehicles().forEach(vehicle -> ((VehicleOverride) (Object) vehicle).fangsu$markLegacy());
        var resources = new CustomResources(new JsonReader(root), provider);
        var lists = (CustomResourcesSchemaAccessor) (Object) resources;
        lists.fangsu$getVehicles().addAll(0, legacy.fangsu$getVehicles());
        lists.fangsu$getSigns().addAll(0, legacy.fangsu$getSigns());
        return resources;
    }
}
