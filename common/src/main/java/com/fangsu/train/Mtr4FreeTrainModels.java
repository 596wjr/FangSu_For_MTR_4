package com.fangsu.train;

import com.fangsu.mixin.TrainObjModelFactory;
import com.fangsu.render.sowcerext.model.RawModel;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectAVLTreeMap;
import org.mtr.mapping.holder.Identifier;
import org.mtr.mapping.holder.Vector3f;
import org.mtr.mapping.mapper.OptimizedModel;
import org.mtr.mapping.render.batch.MaterialProperties;
import org.mtr.mapping.render.model.Face;
import org.mtr.mapping.render.model.RawMesh;
import org.mtr.mapping.render.vertex.Vertex;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class Mtr4FreeTrainModels {
    public record DoorKey(String group, TrainDoorKeyframes.Clips clips) {}
    public record Loading(boolean free, Object2ObjectAVLTreeMap<String, OptimizedModel.ObjModel> parts,
                          Map<DoorKey, TrainDoorKeyframes> doors, Map<String, TrainDoorKeyframes.Clips> legacyClips,
                          Identifier texture, boolean flipTextureV) {}

    private static final ThreadLocal<Loading> LOADING = new ThreadLocal<>();
    private Mtr4FreeTrainModels() {}

    public static Loading current() {
        return LOADING.get();
    }

    public static <T> T withParts(boolean free, Map<String, RawModel> source, Map<DoorKey, TrainDoorKeyframes> doors,
                                  Map<String, TrainDoorKeyframes.Clips> legacyClips, Identifier texture, boolean flipTextureV, Supplier<T> create) {
        Object2ObjectAVLTreeMap<String, OptimizedModel.ObjModel> meshes = new Object2ObjectAVLTreeMap<>();
        source.forEach((name, mesh) -> meshes.put(name, convert(mesh, texture, flipTextureV)));
        Loading previous = LOADING.get();
        LOADING.set(new Loading(free, meshes, doors, legacyClips, texture, flipTextureV));
        try {
            return create.get();
        } finally {
            if (previous == null) LOADING.remove();
            else LOADING.set(previous);
        }
    }

    public static OptimizedModel.ObjModel convert(RawModel source, Identifier texture, boolean flipTextureV) {
        List<RawMesh> meshes = new ArrayList<>();
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        for (var backing : source.meshList.values()) {
            Identifier materialTexture = backing.materialProp.texture == null ? texture : new Identifier(backing.materialProp.texture);
            RawMesh mesh = new RawMesh(new MaterialProperties(OptimizedModel.ShaderType.CUTOUT, materialTexture, null));
            for (var point : backing.vertices) {
                // 与 MTR 方块模型一致，X、Y 反向，保持列车正面与车门的局部坐标。
                float x = -point.position.x(), y = -point.position.y(), z = point.position.z();
                Vertex vertex = new Vertex();
                vertex.position = new Vector3f(x, y, z);
                vertex.normal = new Vector3f(-point.normal.x(), -point.normal.y(), point.normal.z());
                vertex.u = point.u;
                vertex.v = 1 - point.v;
                vertex.color = -1;
                mesh.vertices.add(vertex);
                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                minZ = Math.min(minZ, z);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
                maxZ = Math.max(maxZ, z);
            }
            backing.faces.forEach(face -> mesh.faces.add(new Face(face.vertices.clone())));
            meshes.add(mesh);
        }
        return TrainObjModelFactory.fangsu$create(meshes, flipTextureV, minX, minY, minZ, maxX, maxY, maxZ);
    }
}
