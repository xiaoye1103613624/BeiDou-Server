-- ============================================================
-- V1.11.36 — 扩展突破石档位（2026-11-26）
-- 需求：新增 1000/3000/5000/1w/5w 的 30% 与 100% 共 10 档突破石；
--       已存在则跳过（WHERE NOT EXISTS item_id）。
-- 号段：沿用 s9 私有突破石 26308xx 段（现有 2630800/801/802 为已有 3 档），
--       经 192 一手文本(tools/_192txt)核对这 10 个 id 均无原生占用，不占官方道具 id。
-- 语义：success_rate=30/100；delta=成功时破功值增量（1000/3000/5000/10000/50000），
--       与 197 getScrollLimitBreak 的「成功累加增量」口径一致（s9 BreakthroughStoneHandler:49-51）。
-- 幂等：每条 INSERT ... SELECT ... WHERE NOT EXISTS (item_id)，重复执行安全。
-- 关联：客户端 String/Consume.img name + Item/Consume/0263.img icon；
--       服务端 wz-zh-CN/String.wz/Consume.img.xml name（node 闭环，见 notes）。
-- ============================================================

INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630805,30,1000,NULL,NULL,1,4,'1000突破石30%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630805);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630807,100,1000,NULL,NULL,1,5,'1000突破石100%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630807);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630808,30,3000,NULL,NULL,1,6,'3000突破石30%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630808);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630809,100,3000,NULL,NULL,1,7,'3000突破石100%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630809);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630810,30,5000,NULL,NULL,1,8,'5000突破石30%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630810);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630815,100,5000,NULL,NULL,1,9,'5000突破石100%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630815);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630824,30,10000,NULL,NULL,1,10,'1万突破石30%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630824);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630825,100,10000,NULL,NULL,1,11,'1万突破石100%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630825);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630826,30,50000,NULL,NULL,1,12,'5万突破石30%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630826);
INSERT INTO `xy_breakthrough_tier`
  (`item_id`,`success_rate`,`delta`,`effective_from`,`effective_to`,`enabled`,`sort_order`,`remark`,`create_time`,`update_time`)
SELECT 2630828,100,50000,NULL,NULL,1,13,'5万突破石100%',NOW(),NOW() FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `xy_breakthrough_tier` WHERE item_id=2630828);
