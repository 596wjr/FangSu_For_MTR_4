package com.fangsu.mixin;

import com.fangsu.train.Mtr4KeyframedTrainDoor;
import com.fangsu.train.TrainDoorKeyframes;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.mtr.core.serializer.ReaderBase;
import org.mtr.legacy.resource.LegacyVehicleResource;
import org.mtr.libraries.com.google.gson.JsonElement;
import org.mtr.libraries.com.google.gson.JsonObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Locale;

@Mixin(value = LegacyVehicleResource.class, remap = false)
public abstract class LegacyTrainDoorAnimationMixin {
    @Unique private boolean fangsu$keyframeDoors;
    @Unique private TrainDoorKeyframes.Clips fangsu$leftClips;
    @Unique private TrainDoorKeyframes.Clips fangsu$rightClips;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void fangsu$readLegacyDoorClips(ReaderBase reader, CallbackInfo callback) {
        fangsu$keyframeDoors = reader.getBoolean(TrainDoorKeyframes.LEGACY_ENABLED, false);
        fangsu$leftClips = new TrainDoorKeyframes.Clips(reader.getString(TrainDoorKeyframes.LEGACY_LEFT, ""),
                reader.getString(TrainDoorKeyframes.LEGACY_LEFT_CLOSE, ""));
        fangsu$rightClips = new TrainDoorKeyframes.Clips(reader.getString(TrainDoorKeyframes.LEGACY_RIGHT, ""),
                reader.getString(TrainDoorKeyframes.LEGACY_RIGHT_CLOSE, ""));
    }

    @WrapOperation(method = "lambda$convert$4", at = @At(value = "INVOKE",
            target = "Lorg/mtr/libraries/com/google/gson/JsonObject;add(Ljava/lang/String;Lorg/mtr/libraries/com/google/gson/JsonElement;)V"))
    private void fangsu$copyLegacyDoorClips(JsonObject converted, String key, JsonElement value, Operation<Void> original) {
        original.call(converted, key, value);
        if (!fangsu$keyframeDoors || !"parts".equals(key)) return;
        converted.addProperty(TrainDoorKeyframes.LEGACY_ENABLED, true);
        converted.addProperty(TrainDoorKeyframes.LEGACY_LEFT, fangsu$leftClips.open());
        converted.addProperty(TrainDoorKeyframes.LEGACY_LEFT_CLOSE, fangsu$leftClips.close());
        converted.addProperty(TrainDoorKeyframes.LEGACY_RIGHT, fangsu$rightClips.open());
        converted.addProperty(TrainDoorKeyframes.LEGACY_RIGHT_CLOSE, fangsu$rightClips.close());
    }

    @WrapOperation(method = "lambda$processModel$6", at = @At(value = "INVOKE",
            target = "Lorg/mtr/libraries/com/google/gson/JsonObject;addProperty(Ljava/lang/String;Ljava/lang/Number;)V"))
    private void fangsu$copyDoorSide(JsonObject converted, String key, Number value, Operation<Void> original,
                                    @Local(argsOnly = true) JsonElement legacyPart) {
        original.call(converted, key, value);
        if (!fangsu$keyframeDoors || !"doorZMultiplier".equals(key)) return;
        JsonObject part = legacyPart.getAsJsonObject();
        for (String field : List.of("door_offset", "door_offset_z", "door_offset_x")) {
            JsonElement entry = part.get(field);
            if (entry == null || !entry.isJsonPrimitive()) continue;
            String side = entry.getAsString().toUpperCase(Locale.ROOT);
            var clips = side.startsWith("LEFT") ? fangsu$leftClips : side.startsWith("RIGHT") ? fangsu$rightClips : TrainDoorKeyframes.Clips.NONE;
            if (!clips.isEmpty()) {
                converted.addProperty(Mtr4KeyframedTrainDoor.ENABLED, true);
                converted.addProperty(Mtr4KeyframedTrainDoor.CLIP, clips.open());
                converted.addProperty(Mtr4KeyframedTrainDoor.CLOSE_CLIP, clips.close());
                return;
            }
        }
    }
}
