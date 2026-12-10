package com.fangsu.mixin;

import com.fangsu.train.Mtr4KeyframedTrainDoor;
import com.fangsu.train.TrainDoorKeyframes;
import org.mtr.core.serializer.ReaderBase;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectDoubleImmutablePair;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectIntImmutablePair;
import org.mtr.mapping.holder.Box;
import org.mtr.mapping.holder.Vector3d;
import org.mtr.mapping.mapper.GraphicsHolder;
import org.mtr.mod.data.VehicleExtension;
import org.mtr.mod.render.QueuedRenderLayer;
import org.mtr.mod.render.StoredMatrixTransformations;
import org.mtr.mod.resource.ModelPropertiesPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ModelPropertiesPart.class, remap = false)
public abstract class FreeTrainDoorRenderMixin implements Mtr4KeyframedTrainDoor.AnimatedPart {
    @Shadow @Final private ObjectArrayList<?> partDetailsList;
    @Unique private Mtr4KeyframedTrainDoor fangsu$keyframedDoor;
    @Unique private TrainDoorKeyframes.Clips fangsu$configuredDoorClips = TrainDoorKeyframes.Clips.NONE;

    @Inject(method = "<init>(Lorg/mtr/core/serializer/ReaderBase;)V", at = @At("RETURN"))
    private void fangsu$readDoorClip(ReaderBase reader, CallbackInfo callback) {
        fangsu$configuredDoorClips = Mtr4KeyframedTrainDoor.readClips(reader);
    }

    @Override
    public TrainDoorKeyframes.Clips fangsu$getConfiguredDoorClips() {
        return fangsu$configuredDoorClips;
    }

    @Override
    public void fangsu$setKeyframedDoor(Mtr4KeyframedTrainDoor door) {
        fangsu$keyframedDoor = door;
    }

    @Inject(method = "isDoor", at = @At("HEAD"), cancellable = true)
    private void fangsu$recognizeKeyframedDoor(CallbackInfoReturnable<Boolean> callback) {
        if (fangsu$keyframedDoor != null) callback.setReturnValue(true);
    }

    @Inject(method = "getOpenDoorBounds", at = @At("HEAD"), cancellable = true)
    private void fangsu$skipNativeMotionTest(ObjectArrayList<Box> boxes, double time, CallbackInfo callback) {
        if (fangsu$keyframedDoor != null) callback.cancel();
    }

    @Inject(method = "renderNormal", at = @At("HEAD"), cancellable = true)
    private void fangsu$renderKeyframedDoor(StoredMatrixTransformations transformations, VehicleExtension vehicle,
            ObjectIntImmutablePair<QueuedRenderLayer> renderProperties, ObjectArrayList<ObjectDoubleImmutablePair<Box>> openDoorways,
            int light, GraphicsHolder graphics, Vector3d offset, CallbackInfo callback) {
        if (fangsu$keyframedDoor == null) return;
        fangsu$keyframedDoor.render((TrainModelPartTypeAccessor) this, partDetailsList, transformations, vehicle,
                openDoorways, light, graphics, offset);
        callback.cancel();
    }
}
