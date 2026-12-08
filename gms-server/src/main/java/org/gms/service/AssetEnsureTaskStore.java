package org.gms.service;

import org.gms.model.dto.AssetEnsureRtnDTO;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * 资源批量补齐异步任务表（内存，进程内）。
 * <p>
 * 提交即返回 taskId；前端轮询 status。任务结果保留 TTL 后清理，避免无界增长。
 * 仅用于管理端批量补齐，进程重启后任务丢失属可接受（重新开始即可）。
 */
@Component
public class AssetEnsureTaskStore {
    /** 完成后结果保留 30 分钟。 */
    private static final long TTL_MS = 30L * 60 * 1000;

    public enum Status { RUNNING, SUCCEEDED, FAILED }

    public static final class Task {
        private final String taskId = UUID.randomUUID().toString();
        private volatile Status status = Status.RUNNING;
        private volatile int done;
        private volatile int total;
        private volatile String message = "";
        private volatile AssetEnsureRtnDTO result;
        private final long createdAt = System.currentTimeMillis();
        private volatile long finishedAt;

        public String getTaskId() { return taskId; }
        public Status getStatus() { return status; }
        public int getDone() { return done; }
        public int getTotal() { return total; }
        public String getMessage() { return message; }
        public AssetEnsureRtnDTO getResult() { return result; }
        public long getFinishedAt() { return finishedAt; }

        void progress(int done, int total) {
            this.done = done;
            this.total = total;
        }

        void succeed(AssetEnsureRtnDTO r) {
            this.result = r;
            this.done = r.getRequested();
            this.total = r.getRequested();
            this.message = "done";
            this.finishedAt = System.currentTimeMillis();
            this.status = Status.SUCCEEDED;
        }

        void fail(Throwable t) {
            this.message = String.valueOf(t == null ? "" : t.getMessage());
            this.finishedAt = System.currentTimeMillis();
            this.status = Status.FAILED;
        }

        boolean expired(long now) {
            return finishedAt > 0 && now - finishedAt > TTL_MS;
        }
    }

    private final Map<String, Task> tasks = new LinkedHashMap<>();

    public synchronized Task create() {
        evictExpired();
        Task t = new Task();
        tasks.put(t.getTaskId(), t);
        return t;
    }

    public synchronized Optional<Task> get(String taskId) {
        evictExpired();
        return Optional.ofNullable(tasks.get(taskId));
    }

    private void evictExpired() {
        long now = System.currentTimeMillis();
        tasks.values().removeIf(t -> t.expired(now));
    }

    /** 任务状态快照（不含 details，避免大响应）。 */
    public static Map<String, Object> snapshot(Task t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("taskId", t.getTaskId());
        m.put("status", t.getStatus().name());
        m.put("done", t.getDone());
        m.put("total", t.getTotal());
        m.put("message", t.getMessage());
        m.put("result", t.getResult());
        return m;
    }
}
