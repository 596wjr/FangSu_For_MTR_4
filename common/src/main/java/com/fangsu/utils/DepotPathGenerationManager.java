package com.fangsu.utils;

import com.fangsu.Main;
import com.fangsu.mixin.DepotDataAccess;
import com.fangsu.mixin.SidingPathFinderAccessorMixin;
import org.mtr.core.data.Data;
import org.mtr.core.data.Depot;
import org.mtr.core.data.PathData;
import org.mtr.core.data.Position;
import org.mtr.core.data.Rail;
import org.mtr.core.data.SavedRailBase;
import org.mtr.core.path.SidingPathFinder;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BiConsumer;

/**
 * 车厂主路径生成的异步调度器：把 TSC 原版「每模拟 tick 最多 5ms」的节流寻路
 * （{@code SidingPathFinder.findPathTick → Utilities.loopUntilTimeout(..., 5)}）
 * 改为方速独立线程全速执行，模拟线程只负责提交任务与回执完成回调。
 * <p>
 * 设计要点：
 * <ul>
 *   <li>单线程 daemon 工作线程串行执行所有车厂任务，不占模拟线程 tick；</li>
 *   <li>工作线程在独立的轨道连接表和跑道表上寻路，关闭车厂界面保存时触发的
 *       {@code Data#sync()} 可以照常重建实时路网；
 *       完成回执在下次 {@link Depot#tick()}（模拟线程）里 apply，等价原版回调所在线程，
 *       写 {@code depot.path}、{@code PathData.writePathCache}、发 S2C 的语义不变；</li>
 *   <li>重按刷新时 {@code generateMainRoute} 会重建 finder 队列，快照首元素引用不同即
 *       判定为新一代任务，旧任务的结果不再应用。</li>
 * </ul>
 * 侧线级寻路（{@code Siding.tick}）仍走原版 5ms 节流，侧线路径短通常 1~3 tick 完成，
 * 非主路径生成瓶颈，不在本类范围。
 */
public final class DepotPathGenerationManager {

    /** 单任务超时上限：防寻路死循环拖住工作线程（30 分钟），超时按失败回执。 */
    private static final long TASK_TIMEOUT_MS = 30 * 60 * 1000L;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        final Thread thread = new Thread(r, "fangsu-depot-pathgen");
        thread.setDaemon(true);
        return thread;
    });

    /** 进行中的任务，按车厂对象为键（多维度多 Simulator 场景互不冲突）。 */
    private static final ConcurrentHashMap<Depot, Task> TASKS = new ConcurrentHashMap<>();

    private DepotPathGenerationManager() {
    }

    /** 工作线程池是否可用；executor 被关闭（服务器停机）时调用方应走原版节流路径。 */
    public static boolean isAvailable() {
        return !WORKER.isShutdown();
    }

    /**
     * 由 {@code Depot.tick()} 注入点（{@link com.fangsu.mixin.DepotTickAsyncGenerationMixin}）
     * 每次 tick 调用：无任务则提交，任务完成则在模拟线程 apply 回调。
     */
    public static void handleDepotTick(Depot depot, ObjectArrayList<PathData> path, ObjectArrayList<?> sidingPathFinders,
                                       long cruisingAltitude, Runnable callbackSuccess, BiConsumer<?, ?> callbackFail) {
        if (sidingPathFinders.isEmpty()) {
            final Task task = TASKS.remove(depot);
            if (task != null) task.discard();
            return;
        }
        Task task = TASKS.get(depot);
        if (task == null || task.isDiscarded()
                || task.firstFinder != sidingPathFinders.get(0)) {
            // 新任务 / 重按刷新后的新一代（generateMainRoute 重建 finder，首元素引用不同）。
            // 注意：不能读 task.snapshot（worker 线程全速 remove 中的可变队列，读它存在
            // 「worker 已 remove 空、尚未置 finished」的竞态窗口，会 IndexOutOfBounds 崩服）
            if (task != null) {
                task.discard();
            }
            final Data data = ((DepotDataAccess) (Object) depot).fangsu$getData();
            task = new Task(data, sidingPathFinders, cruisingAltitude, callbackSuccess, callbackFail);
            TASKS.put(depot, task);
            try {
                WORKER.submit(task::run);
            } catch (RejectedExecutionException e) {
                // executor 正在关闭：跳过本次提交，finders 队列仍由原版消费
                TASKS.remove(depot);
                return;
            }
        }
        // 回执：任务已完成 → 在模拟线程（原版回调所在线程）apply
        task = TASKS.get(depot);
        if (task != null && task.isFinished()) {
            if (!task.isDiscarded()) {
                path.clear();
                path.addAll(task.getResultPath());
                sidingPathFinders.clear();
                if (task.isSuccess()) {
                    task.getSuccessCallback().run();
                } else {
                    task.getFailCallback().accept(task.getFailStart(), task.getFailEnd());
                }
            }
            TASKS.remove(depot);
        }
    }

    /** 单个车厂的寻路任务：worker 线程全速执行，回执状态用 volatile 发布给模拟线程。 */
    private static final class Task {

        /** finder 队列快照：worker 只碰快照，模拟线程的队列由原版语义继续消费/重建。 */
        final ObjectArrayList<?> snapshot;
        /** 提交时刻快照首元素（不可变引用）：模拟线程据此检测重按刷新，绝不并发读可变快照。 */
        final Object firstFinder;
        private final long cruisingAltitude;
        private final Runnable successCallback;
        private final BiConsumer<Object, Object> failCallback;
        /** 本地累积结果路径：完成后由模拟线程回填进 depot.path。 */
        private final ObjectArrayList<PathData> resultPath = new ObjectArrayList<>();
        private final long startTime = System.currentTimeMillis();
        private volatile boolean finished;
        private volatile boolean success;
        private volatile boolean discarded;
        private volatile SavedRailBase<?, ?> failStart;
        private volatile SavedRailBase<?, ?> failEnd;

        Task(Data data, ObjectArrayList<?> snapshot, long cruisingAltitude, Runnable successCallback, BiConsumer<?, ?> failCallback) {
            this.snapshot = new ObjectArrayList<>(snapshot);
            this.firstFinder = this.snapshot.get(0);
            this.cruisingAltitude = cruisingAltitude;
            this.successCallback = successCallback;
            // 捕获通配符无法直接传参，raw cast 后按 Object 存储（运行时类型擦除，accept 桥接语义不变）
            @SuppressWarnings("unchecked")
            final BiConsumer<Object, Object> castedFailCallback = (BiConsumer<Object, Object>) failCallback;
            this.failCallback = castedFailCallback;

            // 在模拟线程完整复制连接表。同一次刷新中的各段共用这一份快照。
            final var connections = new Object2ObjectOpenHashMap<Position, Object2ObjectOpenHashMap<Position, Rail>>(
                    data.positionsToRail.size());
            data.positionsToRail.forEach((position, rails) ->
                    connections.put(position, new Object2ObjectOpenHashMap<>(rails)));
            final var inbound = new Object2ObjectOpenHashMap<>(data.runwaysInbound);
            final var outbound = new ObjectOpenHashSet<>(data.runwaysOutbound);
            for (final Object finder : this.snapshot) {
                final var access = (SidingPathFinderAccessorMixin) finder;
                access.fangsu$setPositionsToRail(connections);
                access.fangsu$setRunwaysInbound(inbound);
                access.fangsu$setRunwaysOutbound(outbound);
            }
        }

        /** worker 线程入口：等价 findPathTick 的循环体，但无 5ms 节流，全速逐段寻路。 */
        void run() {
            while (!snapshot.isEmpty()) {
                if (discarded) {
                    return; // 新一代任务已接管，静默放弃
                }
                if (System.currentTimeMillis() - startTime > TASK_TIMEOUT_MS) {
                    Main.LOGGER.warn("[方速] 车厂寻路超时（>{} 分钟），按失败回执", TASK_TIMEOUT_MS / 60000);
                    fail((SidingPathFinder<?, ?, ?, ?>) snapshot.get(0));
                    return;
                }
                final SidingPathFinder<?, ?, ?, ?> finder = (SidingPathFinder<?, ?, ?, ?>) snapshot.get(0);
                final ObjectArrayList<PathData> tempPath;
                try {
                    tempPath = ((SidingPathFinderAccessorMixin) (Object) finder).fangsu$invokeTick(cruisingAltitude);
                } catch (Throwable exception) {
                    if (!discarded) {
                        Main.LOGGER.warn("[方速] 车厂寻路段异常: {} -> {}", finder.startSavedRail, finder.endSavedRail, exception);
                        fail(finder);
                    }
                    return;
                }
                if (tempPath == null) {
                    continue; // 该段仍在迭代，全速旋转至出结果
                }
                if (tempPath.size() < 2) {
                    fail(finder);
                    return;
                }
                if (SidingPathFinder.overlappingPaths(resultPath, tempPath)) {
                    tempPath.remove(0);
                }
                resultPath.addAll(tempPath);
                snapshot.remove(0);
            }
            success();
        }

        private void success() {
            success = true;
            finished = true; // volatile 写：resultPath 对模拟线程可见（happens-before）
        }

        private void fail(SidingPathFinder<?, ?, ?, ?> finder) {
            failStart = finder.startSavedRail;
            failEnd = finder.endSavedRail;
            finished = true;
        }

        void discard() {
            discarded = true;
        }

        boolean isDiscarded() {
            return discarded;
        }

        boolean isFinished() {
            return finished;
        }

        boolean isSuccess() {
            return success;
        }

        ObjectArrayList<PathData> getResultPath() {
            return resultPath;
        }

        Runnable getSuccessCallback() {
            return successCallback;
        }

        BiConsumer<Object, Object> getFailCallback() {
            return failCallback;
        }

        SavedRailBase<?, ?> getFailStart() {
            return failStart;
        }

        SavedRailBase<?, ?> getFailEnd() {
            return failEnd;
        }
    }
}
