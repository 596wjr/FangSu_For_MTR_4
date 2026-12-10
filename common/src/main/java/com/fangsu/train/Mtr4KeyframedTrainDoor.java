package com.fangsu.train;

import com.fangsu.Main;
import com.fangsu.mixin.MtrGraphicsConsumerAccessor;
import com.fangsu.mixin.TrainDoorPositionAccessor;
import com.fangsu.mixin.TrainModelPartTypeAccessor;
import com.fangsu.render.sowcer.math.Matrix4f;
import com.mojang.blaze3d.vertex.PoseStack;
import org.mtr.core.data.Vehicle;
import org.mtr.core.serializer.ReaderBase;
import org.mtr.core.tool.Utilities;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectDoubleImmutablePair;
import org.mtr.mapping.holder.Box;
import org.mtr.mapping.holder.Vector3d;
import org.mtr.mapping.mapper.GraphicsHolder;
import org.mtr.mapping.mapper.OptimizedModel;
import org.mtr.mod.client.CustomResourceLoader;
import org.mtr.mod.data.VehicleExtension;
import org.mtr.mod.render.StoredMatrixTransformations;
import org.mtr.mod.resource.ModelPropertiesPart;
import org.mtr.mod.resource.OptimizedModelWrapper;
import org.mtr.mod.resource.PositionDefinitions;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record Mtr4KeyframedTrainDoor(List<Door> doors, double yOffset) {
    public static final String ENABLED = "useKeyframeDoorAnimation";
    public static final String CLIP = "doorAnimation";
    public static final String CLOSE_CLIP = "doorCloseAnimation";

    public interface AnimatedPart {
        TrainDoorKeyframes.Clips fangsu$getConfiguredDoorClips();
        void fangsu$setKeyframedDoor(Mtr4KeyframedTrainDoor door);
    }

    public static TrainDoorKeyframes.Clips readClips(ReaderBase reader) {
        return reader.getBoolean(ENABLED, false)
                ? new TrainDoorKeyframes.Clips(reader.getString(CLIP, ""), reader.getString(CLOSE_CLIP, ""))
                : TrainDoorKeyframes.Clips.NONE;
    }

    private record Bone(int index, OptimizedModelWrapper mesh) {}
    private record Door(TrainDoorKeyframes animation, List<Bone> bones) {}

    public static boolean cache(ModelPropertiesPart part, TrainModelPartTypeAccessor properties,
                                PositionDefinitions positions, double yOffset, Mtr4FreeTrainModels.Loading loading) {
        AnimatedPart animated = (AnimatedPart) (Object) part;
        var clips = animated.fangsu$getConfiguredDoorClips();
        List<String> names = properties.fangsu$getNames();
        if (clips.isEmpty() && names.stream().noneMatch(loading.legacyClips()::containsKey)) return false;
        List<TrainDoorKeyframes> animations = names.stream().map(name -> {
            var selected = clips.isEmpty() ? loading.legacyClips().get(name) : clips;
            return loading.doors().get(new Mtr4FreeTrainModels.DoorKey(name, selected));
        }).toList();
        if (animations.isEmpty() || animations.stream().anyMatch(Objects::isNull)) {
            Main.LOGGER.warn("列车部件 {} 的模型组未全部匹配同一套车门配置，沿用原版车门动画", names);
            return false;
        }
        List<Door> doors = new ArrayList<>();
        Map<String, OptimizedModel.ObjModel> closed = new Object2ObjectOpenHashMap<>();
        for (int group = 0; group < names.size(); group++) {
            TrainDoorKeyframes animation = animations.get(group);
            List<Bone> bones = new ArrayList<>();
            var nodes = animation.model().nodes();
            for (int i = 0; i < nodes.size(); i++) {
                var geometry = nodes.get(i).geometry();
                if (geometry == null) continue;
                var model = Mtr4FreeTrainModels.convert(geometry, loading.texture(), loading.flipTextureV());
                model.addTransformation(properties.fangsu$getRenderStage().shaderType, 0, 0, 0, false);
                bones.add(new Bone(i, OptimizedModelWrapper.fromObjModels(
                        ObjectArrayList.of(new OptimizedModelWrapper.ObjModelWrapper(model)))));
            }
            doors.add(new Door(animation, bones));
            closed.put(names.get(group), Mtr4FreeTrainModels.convert(animation.closedMesh(), loading.texture(), loading.flipTextureV()));
        }
        animated.fangsu$setKeyframedDoor(new Mtr4KeyframedTrainDoor(doors, yOffset));
        // 复用原版的车门位置和门洞配对。关键帧门扇由动态渲染提交，主车体缓存不需要重复收录。
        part.writeCache(closed, positions, new Object2ObjectOpenHashMap<>(), new Object2ObjectOpenHashMap<>(), yOffset);
        return true;
    }

    public void render(TrainModelPartTypeAccessor properties, List<?> positions, StoredMatrixTransformations transformations,
                       VehicleExtension vehicle, List<ObjectDoubleImmutablePair<Box>> openDoorways, int light,
                       GraphicsHolder graphics, Vector3d offset) {
        long flashOn = properties.fangsu$getFlashOnTime();
        long flashOff = properties.fangsu$getFlashOffTime();
        if (flashOn + flashOff > 0 && System.currentTimeMillis() % (flashOn + flashOff) <= flashOff) return;
        boolean opening = vehicle != null && vehicle.persistentVehicleData.getAdjustedDoorMultiplier(vehicle.vehicleExtraData) > 0;
        long from = opening ? properties.fangsu$getRenderFromOpeningDoorTime() : properties.fangsu$getRenderFromClosingDoorTime();
        long until = opening ? properties.fangsu$getRenderUntilOpeningDoorTime() : properties.fangsu$getRenderUntilClosingDoorTime();
        PoseStack matrices = ((MtrGraphicsConsumerAccessor) (Object) graphics).fangsu$getMatrixStack();
        transformations.transform(graphics, offset);
        try {
            for (Object item : positions) {
                var position = (TrainDoorPositionAccessor) item;
                double openness = 0;
                if (vehicle != null) {
                    for (var doorway : openDoorways) {
                        if (doorway.left().equals(position.fangsu$getDoorway())) {
                            openness = Math.max(vehicle.persistentVehicleData.getDoorValue(), doorway.rightDouble());
                            break;
                        }
                    }
                    if ((from != 0 || until != 0) && !Utilities.isBetween(openness * Vehicle.DOOR_MOVE_TIME, from, until)) continue;
                }
                graphics.push();
                try {
                    graphics.translate(position.fangsu$getX() / 16, position.fangsu$getY() / 16 - yOffset, position.fangsu$getZ() / 16);
                    if (position.fangsu$isFlipped()) graphics.rotateYDegrees(180);
                    for (Door door : doors) draw(door, openness, opening, matrices, graphics, light);
                } finally {
                    graphics.pop();
                }
            }
        } finally {
            graphics.pop();
        }
    }

    private static void draw(Door door, double openness, boolean opening, PoseStack matrices, GraphicsHolder graphics, int light) {
        Matrix4f[] pose = door.animation().pose(openness, opening);
        for (Bone bone : door.bones()) {
            // GPU 网格已经转换到 MTR 的 X/Y 方向，骨骼矩阵也要使用同一坐标系。
            Matrix4f transform = new Matrix4f();
            transform.scale(-1, -1, 1);
            transform.multiply(pose[bone.index()]);
            transform.scale(-1, -1, 1);
            graphics.push();
            try {
                matrices.mulPoseMatrix(transform.asMoj());
                CustomResourceLoader.OPTIMIZED_RENDERER_WRAPPER.queue(bone.mesh(), graphics, light);
            } finally {
                graphics.pop();
            }
        }
    }
}
