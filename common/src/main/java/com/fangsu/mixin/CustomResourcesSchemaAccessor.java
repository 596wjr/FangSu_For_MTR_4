package com.fangsu.mixin;

import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.mod.generated.resource.CustomResourcesSchema;
import org.mtr.mod.resource.SignResource;
import org.mtr.mod.resource.VehicleResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = CustomResourcesSchema.class, remap = false)
public interface CustomResourcesSchemaAccessor {
    @Accessor("vehicles")
    ObjectArrayList<VehicleResource> fangsu$getVehicles();

    @Accessor("signs")
    ObjectArrayList<SignResource> fangsu$getSigns();
}
