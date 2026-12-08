package org.gms.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.model.dto.AssetEnsureReqDTO;
import org.gms.model.dto.AssetEnsureRtnDTO;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 资源批量补齐异步提交层。
 * <p>
 * 提交即返回 taskId，实际补齐在守护线程池中执行；前端通过 status 轮询进度。
 * 这样避免 5000 id × 远程超时把 HTTP 请求挂十几分钟、浏览器断连后 Undertow
 * 写关闭流连锁抛 UT010029 的问题。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssetAsyncService {
    private final AssetService assetService;
    private final AssetEnsureTaskStore taskStore;

    private final ExecutorService pool = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "asset-ensure-submit");
        t.setDaemon(true);
        return t;
    });

    /** 提交批量补齐任务，立即返回 taskId。 */
    public String submit(AssetEnsureReqDTO req) {
        AssetEnsureTaskStore.Task task = taskStore.create();
        pool.submit(() -> {
            try {
                AssetEnsureRtnDTO result = assetService.ensure(req, (progress) -> {
                    task.progress(progress[0], progress[1]);
                });
                task.succeed(result);
            } catch (Throwable t) {
                log.error("asset ensure task {} failed: {}", task.getTaskId(), t.toString());
                task.fail(t);
            }
        });
        return task.getTaskId();
    }

    /** 查询任务状态快照；未知 taskId 返回 empty。 */
    public Optional<Map<String, Object>> status(String taskId) {
        return taskStore.get(taskId).map(AssetEnsureTaskStore::snapshot);
    }
}
