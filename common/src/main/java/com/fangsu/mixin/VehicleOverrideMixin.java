package com.fangsu.mixin;

import com.fangsu.train.VehicleOverride;
import org.mtr.core.serializer.ReaderBase;
import org.mtr.mod.resource.ResourceProvider;
import org.mtr.mod.resource.VehicleResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Locale;

@Mixin(value = VehicleResource.class, remap = false)
public abstract class VehicleOverrideMixin implements VehicleOverride {
    @Unique private String fangsu$overrideTarget = "";
    @Unique private boolean fangsu$legacy;

    @Inject(method = "<init>(Lorg/mtr/core/serializer/ReaderBase;Lorg/mtr/mod/resource/ResourceProvider;)V", at = @At("RETURN"))
    private void fangsu$readOverride(ReaderBase reader, ResourceProvider provider, CallbackInfo callback) {
        String target = reader.getString("overrides", "").strip().toLowerCase(Locale.ROOT);
        if (target.startsWith("mtr_custom_train_")) fangsu$overrideTarget = target;
    }

    @Override
    public String fangsu$getOverrideTarget() {
        return fangsu$overrideTarget;
    }

    @Override
    public void fangsu$markLegacy() {
        fangsu$legacy = true;
    }

    @Override
    public boolean fangsu$isLegacy() {
        return fangsu$legacy;
    }
}
