package com.fangsu.mixin;

import com.fangsu.train.VehicleOverride;
import org.mtr.core.data.TransportMode;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectAVLTreeMap;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectBooleanImmutablePair;
import org.mtr.mod.client.CustomResourceLoader;
import org.mtr.mod.resource.VehicleResource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedHashMap;
import java.util.Map;

@Mixin(value = CustomResourceLoader.class, remap = false)
public abstract class VehicleOverrideReloadMixin {
    @Shadow @Final private static Object2ObjectAVLTreeMap<TransportMode, ObjectArrayList<VehicleResource>> VEHICLES;
    @Shadow @Final private static Object2ObjectAVLTreeMap<TransportMode, Object2ObjectAVLTreeMap<String, ObjectBooleanImmutablePair<VehicleResource>>> VEHICLES_CACHE;
    @Shadow @Final private static Object2ObjectAVLTreeMap<TransportMode, Object2ObjectAVLTreeMap<String, Object2ObjectAVLTreeMap<String, ObjectArrayList<String>>>> VEHICLES_TAGS;

    @Inject(method = "reload()V", at = @At(value = "INVOKE",
            target = "Lorg/mtr/legacy/resource/CustomResourcesConverter;convertRails(Ljava/util/function/Consumer;Lorg/mtr/mod/resource/ResourceProvider;)V"))
    private static void fangsu$applyVehicleOverrides(CallbackInfo callback) {
        // 两批资源都已注册。保留新车节的 ID，并让存档中的旧 ID 指向同一个车节。
        VEHICLES.forEach(VehicleOverrideReloadMixin::fangsu$replaceLegacyVehicles);
    }

    @Unique
    private static void fangsu$replaceLegacyVehicles(TransportMode mode, ObjectArrayList<VehicleResource> vehicles) {
        Map<String, VehicleResource> nativeVehicles = new LinkedHashMap<>();
        for (VehicleResource vehicle : vehicles) {
            if (!((VehicleOverride) (Object) vehicle).fangsu$isLegacy()) nativeVehicles.put(vehicle.getId(), vehicle);
        }

        Map<String, VehicleResource> replacements = new LinkedHashMap<>();
        for (VehicleResource vehicle : vehicles) {
            if (nativeVehicles.get(vehicle.getId()) != vehicle) continue;
            String target = ((VehicleOverride) (Object) vehicle).fangsu$getOverrideTarget();
            if (!target.isEmpty() && (!nativeVehicles.containsKey(target) || nativeVehicles.get(target) == vehicle)) {
                replacements.put(target, vehicle);
            }
        }
        if (replacements.isEmpty()) return;

        vehicles.removeIf(vehicle -> ((VehicleOverride) (Object) vehicle).fangsu$isLegacy()
                && replacements.containsKey(vehicle.getId()));

        var cache = VEHICLES_CACHE.get(mode);
        replacements.forEach((legacyId, vehicle) -> {
            var replacement = new ObjectBooleanImmutablePair<>(vehicle, false);
            cache.put(vehicle.getId(), replacement);
            cache.put(legacyId, replacement);
        });

        var tags = VEHICLES_TAGS.get(mode);
        tags.clear();
        vehicles.forEach(vehicle -> vehicle.collectTags(tags));
    }
}
