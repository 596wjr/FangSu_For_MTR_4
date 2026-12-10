package com.fangsu.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.mtr.core.serializer.ReaderBase;
import org.mtr.legacy.generated.resource.VehicleResourceSchema;
import org.mtr.legacy.resource.LegacyVehicleResource;
import org.mtr.libraries.com.google.gson.stream.JsonReader;
import org.mtr.libraries.com.google.gson.stream.JsonToken;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.mod.resource.CustomResourceTools;
import org.mtr.mod.resource.ResourceProvider;
import org.mtr.mod.resource.VehicleModel;
import org.mtr.mod.resource.VehicleResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.io.IOException;
import java.io.StringReader;

@Mixin(value = LegacyVehicleResource.class, remap = false)
public abstract class LegacyFreeTrainSelectionMixin extends VehicleResourceSchema {
    @Unique private Boolean fangsu$freeTrain;

    protected LegacyFreeTrainSelectionMixin(ReaderBase reader) {
        super(reader);
    }

    @WrapOperation(method = "convert", at = @At(value = "NEW",
            target = "(Lorg/mtr/core/serializer/ReaderBase;Lorg/mtr/mod/resource/VehicleResource$LegacyVehicleSupplier;Lorg/mtr/mod/resource/ResourceProvider;)Lorg/mtr/mod/resource/VehicleResource;"))
    private VehicleResource fangsu$selectFreeCar(ReaderBase reader,
            VehicleResource.LegacyVehicleSupplier<ObjectArrayList<VehicleModel>> models,
            ResourceProvider provider, Operation<VehicleResource> original) {
        String id = reader.getString("id", "");
        // 用旧式过滤器能够表达的位置代表所选车节。双头车节同时匹配首、末两端。
        int selectedCar;
        int selectionSize;
        if (id.endsWith("_trailer")) {
            selectedCar = 1;
            selectionSize = 3;
        } else {
            selectedCar = id.endsWith("_cab_2") ? 1 : 0;
            selectionSize = id.endsWith("_cab_3") ? 1 : 2;
        }
        VehicleResource.LegacyVehicleSupplier<ObjectArrayList<VehicleModel>> selectedModels = (car, total) ->
                fangsu$usesFreeModel(provider) ? models.apply(selectedCar, selectionSize) : models.apply(car, total);
        return original.call(reader, selectedModels, provider);
    }

    @Unique
    private boolean fangsu$usesFreeModel(ResourceProvider provider) {
        if (fangsu$freeTrain != null) return fangsu$freeTrain;
        String[] modelOptions = model.split("\\|", -1);
        for (int i = 0; i < modelOptions.length; i += 2) {
            String path = modelOptions[i];
            if (path.endsWith(".bbmodel") && fangsu$isFreeModel(provider, path)) {
                fangsu$freeTrain = true;
                return true;
            }
        }
        fangsu$freeTrain = false;
        return false;
    }

    @Unique
    private static boolean fangsu$isFreeModel(ResourceProvider provider, String path) {
        try (var json = new JsonReader(new StringReader(provider.get(CustomResourceTools.formatIdentifierWithDefault(path, "bbmodel"))))) {
            json.beginObject();
            while (json.hasNext()) {
                if (!json.nextName().equals("meta") || json.peek() != JsonToken.BEGIN_OBJECT) {
                    json.skipValue();
                    continue;
                }
                json.beginObject();
                while (json.hasNext()) {
                    if (json.nextName().equals("model_format") && json.peek() == JsonToken.STRING) {
                        return json.nextString().equals("free");
                    }
                    json.skipValue();
                }
                return false;
            }
        } catch (IOException | RuntimeException ignored) {
            // 文件缺失或格式损坏时仍由 MTR 的常规模型加载路径报告错误。
        }
        return false;
    }
}
