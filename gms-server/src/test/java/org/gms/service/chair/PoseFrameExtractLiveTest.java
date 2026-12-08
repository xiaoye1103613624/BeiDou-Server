package org.gms.service.chair;

import org.gms.service.asset.RemoteFailureBreaker;
import org.gms.wzparser.ImgPngExtractor;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 资源补齐本地提图修复验证（2026-12-07）。
 * <p>
 * 直接走进程内 orange-wz 解析核心，用 live 客户端实测 9300572/78/81 三个失败样本：
 * ① 自身 img 只有 info；② info.link 指向基怪；③ 基怪 stand/0 或 fly/0 有 canvas。
 * 客户端路径不存在时跳过（Assumptions），不在 CI 上硬失败。
 */
class PoseFrameExtractLiveTest {
    private static final Path DATA = Path.of("E:/MXD/BeiDou-Client-xy/Data/Mob");
    private static final ImgPngExtractor.KeySpec GMS = ImgPngExtractor.KeySpec.GMS;

    private static Path img(int id) {
        for (int w : new int[]{8, 7, 0}) {
            String name = (w == 0 ? String.valueOf(id) : String.format("%0" + w + "d", id)) + ".img";
            Path p = DATA.resolve(name);
            if (Files.isRegularFile(p)) {
                return p;
            }
        }
        return null;
    }

    @Test
    void failingMobsHaveOnlyInfoAndLinkToBaseMob() {
        Assumptions.assumeTrue(Files.isDirectory(DATA), "live client Mob dir absent");
        int[] ids = {9300572, 9300578, 9300581};
        int[] links = {8800009, 6400003, 8810003};
        for (int i = 0; i < ids.length; i++) {
            Path self = img(ids[i]);
            Assumptions.assumeTrue(self != null, "sample img absent: " + ids[i]);
            List<String> top = ImgPngExtractor.listChildNames(self, "", GMS);
            assertEquals(List.of("info"), top, "9300xxx 自身应只有 info 节点");
            Optional<String> link = ImgPngExtractor.readString(self, "info/link", GMS);
            assertTrue(link.isPresent(), "应有 info.link");
            assertEquals(String.valueOf(links[i]), link.get().trim());
        }
    }

    @Test
    void linkTargetsExposeStandOrFlyCanvas() {
        Assumptions.assumeTrue(Files.isDirectory(DATA), "live client Mob dir absent");
        assertTrue(canExtract(8800009, "stand/0"), "8800009 stand/0 应可提 PNG");
        assertTrue(canExtract(8810003, "stand/0"), "8810003 stand/0 应可提 PNG");
        // 飞行怪 6400003 用 fly/0，原白名单 stand/move 均缺失
        Path flyMob = img(6400003);
        Assumptions.assumeTrue(flyMob != null);
        List<String> top = ImgPngExtractor.listChildNames(flyMob, "", GMS);
        assertTrue(top.contains("fly") && !top.contains("stand") && !top.contains("move"),
                "飞行怪应有 fly 节点且无 stand/move");
        assertTrue(ImgPngExtractor.extract(flyMob, "fly/0", GMS).isPresent(), "fly/0 应可提 PNG");
    }

    private boolean canExtract(int id, String node) {
        Path p = img(id);
        Assumptions.assumeTrue(p != null, "link img absent: " + id);
        return ImgPngExtractor.extract(p, node, GMS).isPresent();
    }

    @Test
    void breakerOpensAfterThresholdAndResetsOnSuccess() {
        RemoteFailureBreaker b = new RemoteFailureBreaker();
        String provider = "test-cdn";
        assertTrue(b.allow(provider));
        for (int i = 0; i < 5; i++) {
            b.recordFailure(provider);
        }
        assertFalse(b.allow(provider), "连续 5 次失败后应熔断");
        b.recordSuccess(provider);
        assertTrue(b.allow(provider), "成功后应复位放行");
    }
}
