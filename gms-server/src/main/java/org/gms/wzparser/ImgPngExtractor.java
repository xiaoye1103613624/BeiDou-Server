package org.gms.wzparser;

import org.gms.wzparser.properties.WzCanvasProperty;
import org.gms.wzparser.properties.WzStringProperty;
import org.gms.wzparser.tools.WzMutableKey;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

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
 * <p>
 * 2026-12-07 扩展（资源补齐本地提图）：新增 {@link #readString} / {@link #listChildNames}
 * 两个只读 API，供上层解析怪物 {@code info.link} 与动态动作节点，避免想象节点路径。
 * 三者共用同一个 IV 探测 + parse + {@code finally unparse()} 收口。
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
        if (nodePath == null || nodePath.isBlank()) {
            return Optional.empty();
        }
        return withParsed(imgPath, spec, file -> {
            WzImageProperty cur = resolve(file, nodePath);
            if (!(cur instanceof WzCanvasProperty canvas)) {
                return Optional.empty();
            }
            BufferedImage image = canvas.getPngImage(false);
            if (image == null) {
                return Optional.empty();
            }
            try {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                ImageIO.write(image, "PNG", bos);
                return Optional.of(bos.toByteArray());
            } catch (Exception e) {
                return Optional.empty();
            }
        });
    }

    /**
     * 读取一个字符串属性节点（如 {@code info/link}）。AUTO 时逐个 IV 尝试。
     * 只读；失败返回 empty，不抛异常。
     */
    public static Optional<String> readString(Path imgPath, String nodePath, KeySpec spec) {
        if (nodePath == null || nodePath.isBlank()) {
            return Optional.empty();
        }
        return withParsed(imgPath, spec, file -> {
            WzImageProperty cur = resolve(file, nodePath);
            if (cur instanceof WzStringProperty s && s.getValue() != null) {
                return Optional.of(s.getValue());
            }
            return Optional.empty();
        });
    }

    /**
     * 列出某 LIST 节点的直接子节点名；parentNodePath 为空/null 表示 img 根节点。
     * 用于动态探测怪物动作节点（stand/move/fly/attack…），避免硬编码白名单漏项。
     */
    public static List<String> listChildNames(Path imgPath, String parentNodePath, KeySpec spec) {
        return withParsed(imgPath, spec, file -> {
            WzImageProperty parent = (parentNodePath == null || parentNodePath.isBlank())
                    ? null : resolve(file, parentNodePath);
            List<WzImageProperty> kids = (parent == null)
                    ? file.getChildren()
                    : parent.getChildren();
            if (kids == null) {
                return Optional.of(List.<String>of());
            }
            List<String> names = new ArrayList<>();
            for (WzImageProperty k : kids) {
                names.add(k.getName());
            }
            return Optional.of(names);
        }).orElse(List.of());
    }

    /** 沿 nodePath 从 img 根逐级 getChild；任一级缺失返回 null。 */
    private static WzImageProperty resolve(WzImageFile file, String nodePath) {
        WzImageProperty cur = null;
        for (String seg : nodePath.replace('\\', '/').split("/")) {
            if (seg.isEmpty()) {
                continue;
            }
            cur = (cur == null) ? file.getChild(seg) : cur.getChild(seg);
            if (cur == null) {
                return null;
            }
        }
        return cur;
    }

    /**
     * 探测某个 .img 使用的密钥版本（技能修改器导入用）。
     * 逐个 IV 尝试 parse，第一个成功即返回其 KeySpec；全部失败返回 empty（由上层回退手填）。
     * 复用 {@link #withParsedWith} 的同一套 parse 判定，避免探测与实际解析口径漂移。
     *
     * @param imgPath 客户端 .img 绝对路径
     * @return 识别到的 KeySpec（GMS/CMS/LATEST），无法识别返回 empty
     */
    public static Optional<KeySpec> detectKeySpec(Path imgPath) {
        if (imgPath == null || !Files.isRegularFile(imgPath)) {
            return Optional.empty();
        }
        for (KeySpec s : new KeySpec[]{KeySpec.GMS, KeySpec.CMS, KeySpec.LATEST}) {
            Optional<Boolean> ok = withParsedWith(imgPath, s,
                    file -> Optional.of(Boolean.TRUE));
            if (ok.isPresent()) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    /** AUTO 逐个 IV 尝试；第一个成功（fn 返回非空）即用。 */
    private static <T> Optional<T> withParsed(Path imgPath, KeySpec spec,
                                              Function<WzImageFile, Optional<T>> fn) {
        if (imgPath == null || !Files.isRegularFile(imgPath)) {
            return Optional.empty();
        }
        if (spec == null || spec == KeySpec.AUTO) {
            for (KeySpec s : new KeySpec[]{KeySpec.GMS, KeySpec.CMS, KeySpec.LATEST}) {
                Optional<T> r = withParsedWith(imgPath, s, fn);
                if (r.isPresent()) {
                    return r;
                }
            }
            return Optional.empty();
        }
        return withParsedWith(imgPath, spec, fn);
    }

    private static <T> Optional<T> withParsedWith(Path imgPath, KeySpec spec,
                                                  Function<WzImageFile, Optional<T>> fn) {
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
            return fn.apply(file);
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
