-- 111 款动漫/阿尔泰全身皮肤上架窗口商城（2026-12-12）
-- 幂等：全部 INSERT ... SELECT ... WHERE NOT EXISTS，可重复执行。
-- 分类沿用 V1.11.17 已建的「动漫皮肤」(legacy_tab=9, legacy_category=1)，无需新建。
-- 参数（用户 2026-12-12 拍板）：price=100000 点券，period=180 天，count=1，gender=0 通用。

-- ---------- items ----------
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008956, 100000, 1, 180, 0, '佩恩', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008956);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008955, 100000, 1, 180, 0, '萨博', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008955);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008953, 100000, 1, 180, 0, '娜美', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008953);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008950, 100000, 1, 180, 0, '哈尔', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008950);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008948, 100000, 1, 180, 0, '圣女贞德', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008948);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008946, 100000, 1, 180, 0, '星见亚砂', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008946);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008960, 100000, 1, 180, 0, '纲', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008960);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008942, 100000, 1, 180, 0, '星', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008942);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008940, 100000, 1, 180, 0, '沢田纲吉', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008940);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008939, 100000, 1, 180, 0, '天使-艾丽莎', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008939);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008933, 100000, 1, 180, 0, '露米', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008933);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008959, 100000, 1, 180, 0, '黑色少女', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008959);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008927, 100000, 1, 180, 0, '天使', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008927);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008926, 100000, 1, 180, 0, '迪达拉', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008926);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008923, 100000, 1, 180, 0, '花江', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008923);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008918, 100000, 1, 180, 0, '黑岩射手', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008918);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008913, 100000, 1, 180, 0, '血月', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008913);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008910, 100000, 1, 180, 0, '潘多拉', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008910);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008901, 100000, 1, 180, 0, '斗笠死灵', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008901);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008900, 100000, 1, 180, 0, '带土', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008900);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008906, 100000, 1, 180, 0, '莉央', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008906);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1008929, 100000, 1, 180, 0, '咖喱柴犬', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1008929);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009911, 100000, 1, 180, 0, '宇智波鼬', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009911);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009912, 100000, 1, 180, 0, '火影四代目', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009912);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009913, 100000, 1, 180, 0, '鸣人发光-最终', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009913);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009914, 100000, 1, 180, 0, '鸣人小新', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009914);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009915, 100000, 1, 180, 0, '佐助3', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009915);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009916, 100000, 1, 180, 0, '雏田', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009916);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009917, 100000, 1, 180, 0, '纲手', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009917);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009918, 100000, 1, 180, 0, '八门夜凯', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009918);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009919, 100000, 1, 180, 0, '小南', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009919);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009920, 100000, 1, 180, 0, '小樱', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009920);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009921, 100000, 1, 180, 0, '迪达拉', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009921);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009923, 100000, 1, 180, 0, '止水', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009923);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009930, 100000, 1, 180, 0, '卡卡西坐下', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009930);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009943, 100000, 1, 180, 0, '蝎', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009943);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009922, 100000, 1, 180, 0, '艾斯', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009922);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009924, 100000, 1, 180, 0, '尼卡路飞', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009924);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009927, 100000, 1, 180, 0, '海贼王大和', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009927);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009937, 100000, 1, 180, 0, '四皇路飞', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009937);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009938, 100000, 1, 180, 0, '威尔', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009938);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009939, 100000, 1, 180, 0, '夏油杰', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009939);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009928, 100000, 1, 180, 0, '黑崎一护', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009928);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009929, 100000, 1, 180, 0, '红发香克斯', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009929);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009931, 100000, 1, 180, 0, '桔梗X犬夜叉', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009931);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009932, 100000, 1, 180, 0, '弗利沙', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009932);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009925, 100000, 1, 180, 0, '不知火舞', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009925);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009926, 100000, 1, 180, 0, '草薙京', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009926);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009934, 100000, 1, 180, 0, '魔人布欧', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009934);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009933, 100000, 1, 180, 0, 'eva明日香', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009933);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009935, 100000, 1, 180, 0, '圣斗士白羊座wu', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009935);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009936, 100000, 1, 180, 0, '手枪+大刀版吴彦祖（最终版 水印）', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009936);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009940, 100000, 1, 180, 0, '自在极意 白悟空', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009940);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009941, 100000, 1, 180, 0, '艾尼路', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009941);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009942, 100000, 1, 180, 0, '阿拉蕾', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009942);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009944, 100000, 1, 180, 0, '帝皇龙甲兽', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009944);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009945, 100000, 1, 180, 0, '粉红幻影大剑 全残影', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009945);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009946, 100000, 1, 180, 0, '杀生丸', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009946);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009947, 100000, 1, 180, 0, '天女兽', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009947);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009948, 100000, 1, 180, 0, '军曹', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009948);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009949, 100000, 1, 180, 0, '杰尼龟', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009949);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009950, 100000, 1, 180, 0, '女帝', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009950);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009951, 100000, 1, 180, 0, '远坂凛', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009951);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009952, 100000, 1, 180, 0, '黑saber', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009952);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009953, 100000, 1, 180, 0, '黑saber2', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009953);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009954, 100000, 1, 180, 0, '高达', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009954);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009955, 100000, 1, 180, 0, '光能使者阿祖', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009955);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009956, 100000, 1, 180, 0, '海绵宝宝', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009956);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009957, 100000, 1, 180, 0, '恐龙小新', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009957);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009958, 100000, 1, 180, 0, '蜡笔小新 黑道', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009958);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009959, 100000, 1, 180, 0, '蜡笔小新', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009959);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009960, 100000, 1, 180, 0, '雷电将军', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009960);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009961, 100000, 1, 180, 0, '墨镜五条悟', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009961);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009962, 100000, 1, 180, 0, '尼卡定制3版本混合（水印）', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009962);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009963, 100000, 1, 180, 0, '尼卡小新', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009963);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009964, 100000, 1, 180, 0, '尼卡小新~(绝版不出售)', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009964);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009965, 100000, 1, 180, 0, '骑车小新', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009965);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009966, 100000, 1, 180, 0, '睡衣小新', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009966);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009967, 100000, 1, 180, 0, '五条悟合体', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009967);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009968, 100000, 1, 180, 0, '星见雅', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009968);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009969, 100000, 1, 180, 0, '星穹1', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009969);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009970, 100000, 1, 180, 0, '一拳超人', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009970);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009971, 100000, 1, 180, 0, '一拳超人1', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009971);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009972, 100000, 1, 180, 0, '泳衣成品', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009972);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009973, 100000, 1, 180, 0, '泳装枪手', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009973);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009974, 100000, 1, 180, 0, '圆神', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009974);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009975, 100000, 1, 180, 0, '天使法', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009975);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009976, 100000, 1, 180, 0, '天使枪', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009976);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009977, 100000, 1, 180, 0, '托尔龙女仆', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009977);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009978, 100000, 1, 180, 0, '家庭教师', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009978);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009979, 100000, 1, 180, 0, '芙莉莲', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009979);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009980, 100000, 1, 180, 0, '麻仓叶', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009980);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009981, 100000, 1, 180, 0, '白贞德', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009981);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009982, 100000, 1, 180, 0, 'ALN4', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009982);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009983, 100000, 1, 180, 0, 'Q版星见雅', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009983);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009984, 100000, 1, 180, 0, '超天酱', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009984);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009985, 100000, 1, 180, 0, '纯爱战神', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009985);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009986, 100000, 1, 180, 0, '独自升级', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009986);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009987, 100000, 1, 180, 0, '独自升级程小雨', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009987);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009988, 100000, 1, 180, 0, '红莲暗影', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009988);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009989, 100000, 1, 180, 0, '瞌睡兔', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009989);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009990, 100000, 1, 180, 0, '莉央完成', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009990);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009991, 100000, 1, 180, 0, '千寻', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009991);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009992, 100000, 1, 180, 0, '蛇女', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009992);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009993, 100000, 1, 180, 0, '水兵月', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009993);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009994, 100000, 1, 180, 0, '死灵姐姐', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009994);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009995, 100000, 1, 180, 0, '妖梦', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009995);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009996, 100000, 1, 180, 0, '小恶魔', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009996);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009997, 100000, 1, 180, 0, '铃仙', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009997);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009998, 100000, 1, 180, 0, '琪露诺', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009998);
INSERT INTO `xy_cashshop_item` (`item_id`, `price`, `count`, `period`, `gender`, `name`, `enabled`)
SELECT 1009999, 100000, 1, 180, 0, '蕾米莉亚', 1
WHERE NOT EXISTS (SELECT 1 FROM `xy_cashshop_item` WHERE `item_id` = 1009999);

-- ---------- category_item 关联到「动漫皮肤」分类 ----------
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008956, 0, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008956);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008955, 1, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008955);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008953, 2, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008953);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008950, 3, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008950);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008948, 4, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008948);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008946, 5, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008946);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008960, 6, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008960);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008942, 7, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008942);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008940, 8, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008940);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008939, 9, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008939);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008933, 10, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008933);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008959, 11, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008959);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008927, 12, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008927);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008926, 13, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008926);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008923, 14, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008923);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008918, 15, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008918);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008913, 16, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008913);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008910, 17, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008910);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008901, 18, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008901);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008900, 19, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008900);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008906, 20, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008906);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1008929, 21, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1008929);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009911, 22, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009911);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009912, 23, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009912);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009913, 24, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009913);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009914, 25, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009914);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009915, 26, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009915);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009916, 27, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009916);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009917, 28, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009917);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009918, 29, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009918);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009919, 30, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009919);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009920, 31, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009920);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009921, 32, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009921);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009923, 33, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009923);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009930, 34, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009930);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009943, 35, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009943);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009922, 36, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009922);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009924, 37, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009924);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009927, 38, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009927);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009937, 39, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009937);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009938, 40, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009938);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009939, 41, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009939);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009928, 42, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009928);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009929, 43, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009929);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009931, 44, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009931);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009932, 45, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009932);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009925, 46, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009925);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009926, 47, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009926);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009934, 48, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009934);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009933, 49, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009933);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009935, 50, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009935);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009936, 51, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009936);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009940, 52, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009940);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009941, 53, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009941);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009942, 54, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009942);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009944, 55, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009944);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009945, 56, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009945);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009946, 57, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009946);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009947, 58, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009947);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009948, 59, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009948);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009949, 60, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009949);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009950, 61, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009950);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009951, 62, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009951);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009952, 63, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009952);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009953, 64, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009953);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009954, 65, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009954);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009955, 66, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009955);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009956, 67, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009956);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009957, 68, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009957);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009958, 69, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009958);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009959, 70, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009959);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009960, 71, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009960);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009961, 72, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009961);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009962, 73, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009962);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009963, 74, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009963);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009964, 75, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009964);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009965, 76, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009965);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009966, 77, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009966);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009967, 78, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009967);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009968, 79, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009968);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009969, 80, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009969);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009970, 81, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009970);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009971, 82, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009971);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009972, 83, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009972);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009973, 84, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009973);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009974, 85, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009974);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009975, 86, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009975);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009976, 87, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009976);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009977, 88, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009977);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009978, 89, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009978);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009979, 90, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009979);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009980, 91, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009980);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009981, 92, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009981);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009982, 93, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009982);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009983, 94, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009983);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009984, 95, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009984);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009985, 96, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009985);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009986, 97, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009986);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009987, 98, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009987);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009988, 99, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009988);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009989, 100, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009989);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009990, 101, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009990);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009991, 102, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009991);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009992, 103, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009992);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009993, 104, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009993);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009994, 105, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009994);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009995, 106, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009995);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009996, 107, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009996);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009997, 108, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009997);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009998, 109, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009998);
INSERT INTO `xy_cashshop_category_item` (`category_id`, `item_id`, `sort`, `enabled`)
SELECT c.`id`, 1009999, 110, 1
FROM `xy_cashshop_category` c
WHERE c.`legacy_tab` = 9 AND c.`legacy_category` = 1
  AND NOT EXISTS (SELECT 1 FROM `xy_cashshop_category_item` ci WHERE ci.`category_id` = c.`id` AND ci.`item_id` = 1009999);
