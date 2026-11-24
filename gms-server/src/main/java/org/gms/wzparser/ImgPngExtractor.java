package org.gms.wzparser;

import org.gms.wzparser.properties.WzCanvasProperty;
import org.gms.wzparser.tools.WzMutableKey;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

/**
 * 进程内 .img 图标提取门面（orange-wz 解析库内嵌版）。
 * <p>
 * 取代旧的外部 DumpPoseFrame CLI 子进程：服务端直接解析客户端加密 .img，
 * 定位 nodePath 上的 canvas，导出 PNG 字节。支持三组密钥版本：
 * <ul>
 *   <li>GMS —— 083 国际服低版本，IV {@code 4D 23 C7 2B}；</li>
 *   <li>CMS —— 亚洲服低版本，IV {@code B9 7D 63 E9}；</li>
 *   <li>LATEST —— 新版本客户端，空 IV（数据不加密）。</li>
 * </ul>
 * 三组共用 128 字节 {@link WzAESConstant#DEFAULT_KEY}（{@link WzMutableKey#getTrimmedUserKey()}
 * 只吃前 128B）。{@link #extract} 用 AUTO 时按顺序试三个 IV，第一个 parse 成功即用。
 */
public final class ImgPngExtractor {
    private ImgPngExtractor() {
    }

    /** 三组密钥版本；AUTO 自动探测。 */
    public enum KeySpec {
        AUTO, GMS, CMS, LATEST;

        /** 配置文件里的名字（大小写不敏感）。 */
        public static KeySpec parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return AUTO;
            }
            return switch (raw.trim().toUpperCase(Locale.ROOT)) {
                case "GMS", "083-GMS", "国际服", "1" -> GMS;
                case "CMS", "亚洲服", "2" -> CMS;
                case "LATEST", "新版本", "NEW", "3" -> LATEST;
                default -> AUTO;
            };
        }
    }

    /**
     * 提取图标 PNG 字节。
     *
     * @param imgPath  客户端 .img 绝对路径
     * @param nodePath canvas 节点路径（如 {@code skill/1001003/icon} 或 {@code stand/0}）
     * @param spec     密钥版本；AUTO 时逐个 IV 尝试
     * @return PNG 字节；解析/节点/密钥任一失败返回 empty（由调用方回退公开资源）
     */
    public static Optional<byte[]> extract(Path imgPath, String nodePath, KeySpec spec) {
        if (imgPath == null || !Files.isRegularFile(imgPath) || nodePath == null || nodePath.isBlank()) {
            return Optional.empty();
        }
        if (spec == null || spec == KeySpec.AUTO) {
            for (KeySpec s : new KeySpec[]{KeySpec.GMS, KeySpec.CMS, KeySpec.LATEST}) {
                Optional<byte[]> r = extractWith(imgPath, nodePath, s);
                if (r.isPresent()) {
                    return r;
                }
            }
            return Optional.empty();
        }
        return extractWith(imgPath, nodePath, spec);
    }

    private static Optional<byte[]> extractWith(Path imgPath, String nodePath, KeySpec spec) {
        WzImageFile file = null;
        try {
            byte[] iv = switch (spec) {
                case GMS -> WzAESConstant.WZ_GMS_IV;
                case CMS -> WzAESConstant.WZ_CMS_IV;
                case LATEST -> WzAESConstant.WZ_LATEST_IV;
                default -> WzAESConstant.WZ_GMS_IV;
            };
            file = new WzImageFile(imgPath.getFileName().toString(), imgPath.toString(),
                    spec.name(), iv, WzAESConstant.DEFAULT_KEY);
            if (!file.parse()) {
                return Optional.empty();
            }
            WzImageProperty cur = null;
            for (String seg : nodePath.replace('\\', '/').split("/")) {
                if (seg.isEmpty()) {
                    continue;
                }
                cur = (cur == null) ? file.getChild(seg) : cur.getChild(seg);
                if (cur == null) {
                    return Optional.empty();
                }
            }
            if (!(cur instanceof WzCanvasProperty canvas)) {
                return Optional.empty();
            }
            BufferedImage image = canvas.getPngImage(false);
            if (image == null) {
                return Optional.empty();
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            ImageIO.write(image, "PNG", bos);
            return Optional.of(bos.toByteArray());
        } catch (Exception e) {
            return Optional.empty();
        } finally {
            if (file != null) {
                try {
                    file.unparse();
                } catch (Exception ignored) {
                    // best-effort 释放解析态
                }
            }
        }
    }
}
