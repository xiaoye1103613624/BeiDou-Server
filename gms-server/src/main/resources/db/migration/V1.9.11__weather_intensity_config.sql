-- 天气现实化强度配置（单行）：9 个天空各自的强度档 0=轻 / 1=中 / 2=强。
-- 参考 sky 语义默认：clear=1 / rain=1 / snow=1 / overcast=1 / storm=2 /
-- blizzard=2 / leaves=1 / blossom=1 / sandstorm=2。
-- enabled=0 时服务端下发全 1（中）作为中性默认，客户端仍可按 profile 语义自行兜底。

CREATE TABLE IF NOT EXISTS weather_intensity_config (
    id                     BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    clear_intensity        INT         NOT NULL DEFAULT 1,
    rain_intensity         INT         NOT NULL DEFAULT 1,
    snow_intensity         INT         NOT NULL DEFAULT 1,
    overcast_intensity     INT         NOT NULL DEFAULT 1,
    storm_intensity        INT         NOT NULL DEFAULT 2,
    blizzard_intensity     INT         NOT NULL DEFAULT 2,
    leaves_intensity       INT         NOT NULL DEFAULT 1,
    blossom_intensity      INT         NOT NULL DEFAULT 1,
    sandstorm_intensity    INT         NOT NULL DEFAULT 2,
    enabled                INT         NOT NULL DEFAULT 0,
    remark                 VARCHAR(255) DEFAULT NULL,
    create_time            DATETIME    DEFAULT CURRENT_TIMESTAMP,
    update_time            DATETIME    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='天气强度档位配置（0轻/1中/2强）';

INSERT INTO weather_intensity_config
    (clear_intensity, rain_intensity, snow_intensity, overcast_intensity,
     storm_intensity, blizzard_intensity, leaves_intensity, blossom_intensity,
     sandstorm_intensity, enabled, remark)
SELECT 1,1,1,1,2,2,1,1,2,0,'weather realism default (disabled)'
WHERE NOT EXISTS (SELECT 1 FROM weather_intensity_config);
