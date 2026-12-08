package org.gms.service.asset;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gms.config.AssetProperties;
import org.gms.server.icon.SharedIconFiles;
import org.gms.util.I18nUtil;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/**
 * Secondary remote provider for booklet / CN mirror icon PNGs when maplestory.io misses.
 * Only attempts categories that the template can express (typically {@code item}).
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class BookletIconProvider implements IconProvider {
    private final AssetProperties assetProperties;
    private final RemoteFailureBreaker breaker;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Override
    public String name() {
        return "booklet";
    }

    @Override
    public boolean enabled() {
        AssetProperties.Booklet booklet = assetProperties.getBooklet();
        return booklet != null && booklet.isEnabled()
                && booklet.getIconUrlTemplate() != null
                && !booklet.getIconUrlTemplate().isBlank();
    }

    public String buildUrl(String category, int objectId) {
        if (!enabled() || objectId <= 0) {
            return "";
        }
        String cat = SharedIconFiles.normalizeCategory(category);
        // 模板可配置：是否支持某分类由模板决定（如模板不含 {category} 则忽略分类差异）。
        // 旧版默认镜像只托管 item，曾在此硬编码跳过 skill/map/quest；现已放开，
        // 由配置里的 icon-url-template 决定能否取到（取不到 provider 会自然返回 empty）。
        String template = assetProperties.getBooklet().getIconUrlTemplate().trim();
        return template
                .replace("{category}", cat)
                .replace("{id}", String.valueOf(objectId));
    }

    @Override
    public Optional<byte[]> fetchPng(String category, int objectId) {
        if (!breaker.allow(name())) {
            return Optional.empty();
        }
        String url = buildUrl(category, objectId);
        if (url.isEmpty()) {
            return Optional.empty();
        }
        int timeout = Math.max(5, assetProperties.getHttpTimeoutSeconds());
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(timeout))
                    .header("User-Agent", "BeiDou-Server-AssetCache/1.0")
                    .GET()
                    .build();
            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                log.debug(I18nUtil.getLogMessage("Asset.booklet.http"), category, objectId, response.statusCode());
                breaker.recordFailure(name());
                return Optional.empty();
            }
            byte[] body = response.body();
            if (!SharedIconFiles.isPng(body)) {
                log.debug(I18nUtil.getLogMessage("Asset.booklet.notPng"), category, objectId);
                breaker.recordFailure(name());
                return Optional.empty();
            }
            breaker.recordSuccess(name());
            return Optional.of(body);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.debug(I18nUtil.getLogMessage("Asset.booklet.fail"), category, objectId, e.toString());
            return Optional.empty();
        } catch (java.net.ConnectException | java.net.http.HttpTimeoutException e) {
            // 2026-12-07：网络不可达/超时属环境问题，降 debug + 熔断。
            log.debug(I18nUtil.getLogMessage("Asset.booklet.fail"), category, objectId, e.toString());
            breaker.recordFailure(name());
            return Optional.empty();
        } catch (Exception e) {
            log.warn(I18nUtil.getLogMessage("Asset.booklet.fail"), category, objectId, e.toString());
            breaker.recordFailure(name());
            return Optional.empty();
        }
    }
}
