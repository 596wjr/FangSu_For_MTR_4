package com.fangsu.mixin;

import com.fangsu.render.sowcerext.model.RawModel;
import com.fangsu.render.sowcerext.model.loader.TrainBlockbenchModel;
import com.fangsu.train.Mtr4FreeTrainModels;
import com.fangsu.train.Mtr4KeyframedTrainDoor;
import com.fangsu.train.TrainDoorKeyframes;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.mtr.core.serializer.JsonReader;
import org.mtr.core.serializer.ReaderBase;
import org.mtr.mapping.holder.Identifier;
import org.mtr.mod.generated.resource.VehicleModelSchema;
import org.mtr.mod.render.DynamicVehicleModel;
import org.mtr.mod.resource.BlockbenchModel;
import org.mtr.mod.resource.CustomResourceTools;
import org.mtr.mod.resource.ModelProperties;
import org.mtr.mod.resource.PositionDefinitions;
import org.mtr.mod.resource.ResourceProvider;
import org.mtr.mod.resource.VehicleModel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Mixin(value = VehicleModel.class, remap = false)
public abstract class VehicleBlockbenchModelMixin extends VehicleModelSchema {
    @Shadow @Final private JsonReader modelPropertiesJsonReader;

    protected VehicleBlockbenchModelMixin(ReaderBase reader, ResourceProvider resources) {
        super(reader, resources);
    }

    @WrapOperation(method = "createModel", at = @At(value = "INVOKE",
            target = "Lorg/mtr/core/tool/Utilities;parseJson(Ljava/lang/String;)Lorg/mtr/libraries/com/google/gson/JsonObject;"))
    private org.mtr.libraries.com.google.gson.JsonObject fangsu$readFreeGeometry(String json,
            Operation<org.mtr.libraries.com.google.gson.JsonObject> original, @Share("free") LocalRef<JsonObject> free) {
        var root = original.call(json);
        boolean freeModel = false;
        if (root.has("meta") && root.get("meta").isJsonObject()) {
            var format = root.getAsJsonObject("meta").get("model_format");
            freeModel = format != null && format.isJsonPrimitive() && "free".equals(format.getAsString());
        }
        if (freeModel || root.has("animations") && fangsu$hasKeyframedDoorConfig()) {
            JsonObject tree = TrainBlockbenchModel.groupTree(JsonParser.parseString(json).getAsJsonObject());
            free.set(tree);
            // 原版模型还负责从方块辅助组建立地板、门洞和显示面。
            if (freeModel) return original.call(TrainBlockbenchModel.cubes(tree).toString());
        }
        return root;
    }

    @Unique
    private boolean fangsu$hasKeyframedDoorConfig() {
        if (modelPropertiesJsonReader.getBoolean(TrainDoorKeyframes.LEGACY_ENABLED, false)) return true;
        boolean[] enabled = {false};
        modelPropertiesJsonReader.iterateReaderArray("parts", () -> {}, part -> {
            if (!Mtr4KeyframedTrainDoor.readClips(part).isEmpty()) enabled[0] = true;
        });
        return enabled[0];
    }

    @WrapOperation(method = "createModel", at = @At(value = "NEW", ordinal = 0,
            target = "(Lorg/mtr/mod/resource/BlockbenchModel;Lorg/mtr/mapping/holder/Identifier;Lorg/mtr/mod/resource/ModelProperties;Lorg/mtr/mod/resource/PositionDefinitions;Ljava/lang/String;)Lorg/mtr/mod/render/DynamicVehicleModel;"))
    private DynamicVehicleModel fangsu$createFreeModel(BlockbenchModel model, Identifier texture, ModelProperties properties,
            PositionDefinitions positions, String id, Operation<DynamicVehicleModel> original, @Share("free") LocalRef<JsonObject> free) {
        JsonObject tree = free.get();
        if (tree == null) return original.call(model, texture, properties, positions, id);
        Identifier location = CustomResourceTools.formatIdentifierWithDefault(modelResource, "bbmodel");
        var manager = Minecraft.getInstance().getResourceManager();
        ResourceLocation path = new ResourceLocation(location.getNamespace(), location.getPath());
        boolean freeModel = TrainBlockbenchModel.isFree(tree);
        Map<String, RawModel> meshes = freeModel ? TrainBlockbenchModel.loadGroups(manager, path, tree) : Map.of();
        if (freeModel && meshes.isEmpty()) throw new IllegalArgumentException("Empty free train model: " + location);

        Set<Mtr4FreeTrainModels.DoorKey> requested = new LinkedHashSet<>();
        modelPropertiesJsonReader.iterateReaderArray("parts", () -> {}, part -> {
            var clips = Mtr4KeyframedTrainDoor.readClips(part);
            if (!clips.isEmpty()) part.iterateStringArray("names", () -> {}, name -> requested.add(new Mtr4FreeTrainModels.DoorKey(name, clips)));
        });
        Map<String, TrainDoorKeyframes.Clips> legacyClips = new LinkedHashMap<>();
        if (modelPropertiesJsonReader.getBoolean(TrainDoorKeyframes.LEGACY_ENABLED, false)) {
            var left = new TrainDoorKeyframes.Clips(modelPropertiesJsonReader.getString(TrainDoorKeyframes.LEGACY_LEFT, ""),
                    modelPropertiesJsonReader.getString(TrainDoorKeyframes.LEGACY_LEFT_CLOSE, ""));
            var right = new TrainDoorKeyframes.Clips(modelPropertiesJsonReader.getString(TrainDoorKeyframes.LEGACY_RIGHT, ""),
                    modelPropertiesJsonReader.getString(TrainDoorKeyframes.LEGACY_RIGHT_CLOSE, ""));
            var leftGroups = TrainDoorKeyframes.groups(tree, left);
            var rightGroups = TrainDoorKeyframes.groups(tree, right);
            leftGroups.forEach(name -> {
                if (!rightGroups.contains(name) || left.equals(right)) legacyClips.put(name, left);
            });
            rightGroups.forEach(name -> {
                if (!leftGroups.contains(name)) legacyClips.put(name, right);
            });
            legacyClips.forEach((name, clip) -> requested.add(new Mtr4FreeTrainModels.DoorKey(name, clip)));
        }
        Map<Mtr4FreeTrainModels.DoorKey, TrainDoorKeyframes> doors = new LinkedHashMap<>();
        requested.forEach(key -> {
            TrainDoorKeyframes animation = TrainDoorKeyframes.load(manager, path, tree, key.group(), key.clips());
            if (animation != null) doors.put(key, animation);
        });
        if (!freeModel && doors.isEmpty()) return original.call(model, texture, properties, positions, id);
        return Mtr4FreeTrainModels.withParts(freeModel, meshes, doors, legacyClips, texture, flipTextureV,
                () -> original.call(model, texture, properties, positions, id));
    }
}
