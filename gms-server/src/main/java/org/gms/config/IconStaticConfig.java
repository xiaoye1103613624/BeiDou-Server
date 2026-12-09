package org.gms.config;

import org.gms.server.cashshop.ItemIconFiles;
import org.gms.server.icon.SharedIconFiles;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Maps local icon directories to admin-UI static paths.
 * <ul>
 *   <li>{@code /game-assets/**} → unified {@link SharedIconFiles} cache</li>
 *   <li>{@code /icons/**} → same root (legacy alias)</li>
 *   <li>{@code /item-icons/**} → {@link ItemIconFiles} item-only cache</li>
 * </ul>
 * <p>
 * 2026-12-08：图标是不可变资源（同一 (cat,id) 内容变更须走新 URL / 强制刷新版本参数），
 * 静态缓存由 1 小时提升为 1 年 immutable——浏览器内存/磁盘命中后连协商请求都不发，
 * 实现"多次请求都走前端本地缓存"。强刷靠 URL 版本参数（见前端 S4）绕过。
 */
@Configuration
public class IconStaticConfig implements WebMvcConfigurer {
    /** 1 年 immutable；配合前端 URL 版本参数实现强制刷新。 */
    private static final CacheControl ICON_CACHE = CacheControl
            .maxAge(365, TimeUnit.DAYS)
            .cachePublic()
            .immutable();

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path sharedRoot = SharedIconFiles.resolveOrCreateRoot();
        String sharedLocation = sharedRoot.toUri().toString();

        registry.addResourceHandler("/game-assets/**")
                .addResourceLocations(sharedLocation)
                .setCacheControl(ICON_CACHE);

        registry.addResourceHandler("/icons/**")
                .addResourceLocations(sharedLocation)
                .setCacheControl(ICON_CACHE);

        Path itemIconDir = ItemIconFiles.resolveOrCreateIconDir();
        registry.addResourceHandler("/item-icons/**")
                .addResourceLocations(itemIconDir.toUri().toString())
                .setCacheControl(ICON_CACHE);
    }
}
