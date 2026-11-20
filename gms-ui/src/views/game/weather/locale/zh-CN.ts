export default {
  // 菜单
  'menu.game.weather': '天气管理',

  // 状态条 / 通用
  'weather.status.clock': '游戏时刻',
  'weather.status.sky': '天空',
  'weather.status.season': '季节',
  'weather.status.skyOverridden': '天空被覆盖',
  'weather.status.timeOverridden': '时刻被覆盖',
  'weather.status.bareSky': '无天空',
  'weather.button.refreshState': '刷新状态',
  'weather.button.reload': '重载天气',

  // 季节
  'weather.season.SPRING': '春',
  'weather.season.SUMMER': '夏',
  'weather.season.AUTUMN': '秋',
  'weather.season.WINTER': '冬',

  // 快捷时刻（override）
  'weather.override.quick.dawn': '黎明',
  'weather.override.quick.day': '白天',
  'weather.override.quick.dusk': '黄昏',
  'weather.override.quick.night': '夜晚',

  // 页签
  'weather.tab.region': '区域配置',
  'weather.tab.seasonWeight': '季节权重',
  'weather.tab.mapRegion': '地图区域',
  'weather.tab.override': '临时覆盖',
  'weather.tab.timing': '时钟频率',

  // 通用列 / 文案
  'weather.column.remark': '备注',
  'weather.column.operate': '操作',
  'weather.enabled.yes': '启用',
  'weather.enabled.no': '停用',
  'weather.confirm.delete': '确认删除该记录？',

  // 占位提示
  'weather.placeholder.filterRegion': '搜索区域名 / 备注',
  'weather.placeholder.filterSeasonWeight': '搜索季节 / 天空 / 权重',
  'weather.placeholder.filterMapRegion': '搜索地图ID / 区域名 / 备注',

  // 区域
  'weather.region.column.id': 'ID',
  'weather.region.column.regionName': '区域名',
  'weather.region.column.forcedProfile': '强制天空',
  'weather.region.column.tintRgb': '夜间染色',
  'weather.region.column.biasCsv': '权重偏移',
  'weather.region.column.enabled': '启用',
  'weather.region.addTitle': '新增区域',
  'weather.region.editTitle': '编辑区域',
  'weather.region.rollRandom': '随机 roll',
  'weather.region.biasHint': '9 个天空的权重倍数，逗号分隔；留空表示不覆盖',

  // 季节权重
  'weather.seasonWeight.column.id': 'ID',
  'weather.seasonWeight.column.season': '季节',
  'weather.seasonWeight.column.profileId': '天空',
  'weather.seasonWeight.column.weight': '权重',
  'weather.seasonWeight.addTitle': '新增季节权重',
  'weather.seasonWeight.editTitle': '编辑季节权重',

  // 地图区域
  'weather.mapRegion.column.id': 'ID',
  'weather.mapRegion.column.mapId': '地图ID',
  'weather.mapRegion.column.regionName': '区域名',
  'weather.mapRegion.addTitle': '新增地图区域',
  'weather.mapRegion.editTitle': '编辑地图区域',

  // 临时覆盖
  'weather.override.remaining': '剩余时长',
  'weather.override.set': '设置覆盖',
  'weather.override.clearAll': '清除全部',
  'weather.override.confirmClear': '确认清除全部覆盖？',
  'weather.override.column.id': 'ID',
  'weather.override.column.scope': '范围',
  'weather.override.column.profileId': '天空',
  'weather.override.column.timeMinute': '游戏时刻',
  'weather.override.column.bareSky': '无天空',
  'weather.override.column.expireAt': '到期时间',
  'weather.override.column.holdMs': '保持时长(毫秒)',
  'weather.override.quickTime': '快捷时刻',
  'weather.override.noChange': '不修改',
  'weather.override.timePlaceholder': 'HH:MM，例如 12:30',
  'weather.override.timeHint': '输入 00:00-23:59 的游戏时刻，或点击下方快捷时刻',
  'weather.override.holdHint': '覆盖保持的毫秒数，默认 3600000（1 小时）',
  'weather.override.bareSky.true': '是',
  'weather.override.bareSky.false': '否',

  // 时钟频率
  'weather.timing.title': '时钟频率设置',
  'weather.timing.dayLength': '一天时长(分钟)',
  'weather.timing.dayLengthHint': '游戏昼夜循环总时长，范围 10-1440',
  'weather.timing.rollInterval': '天空刷新间隔(分钟)',
  'weather.timing.rollIntervalHint': '区域天空随机 roll 的间隔，范围 1-720',
  'weather.timing.broadcastInterval': '广播周期(秒)',
  'weather.timing.broadcastIntervalHint': '在线玩家天气广播间隔，范围 10-600',
  'weather.timing.restartHint': '注意：广播周期的改动将在下次重启后生效。',

  // 消息
  'weather.message.reloadSuccess': '天气已重载',
  'weather.message.created': '创建成功',
  'weather.message.updated': '保存成功',
  'weather.message.deleted': '删除成功',
  'weather.message.setSuccess': '覆盖已设置',
  'weather.message.clearSuccess': '覆盖已清除',
  'weather.message.regionNameRequired': '请选择区域名',
  'weather.message.tintInvalid': '染色值无效，请输入 6 位十六进制',
  'weather.message.biasInvalid': '偏移值无效，需要 9 个数字',
  'weather.message.seasonRequired': '请选择季节',
  'weather.message.profileRequired': '请选择天空',
  'weather.message.weightInvalid': '权重无效',
  'weather.message.mapIdInvalid': '地图ID无效',
  'weather.message.timeInvalid': '时刻格式无效，请输入 HH:MM',
  'weather.message.holdInvalid': '保持时长无效，至少 1000 毫秒',
    'weather.tab.intensity': '天气强度',
    'weather.intensity.title': '现实化天气强度（0=轻 / 1=中 / 2=强）',
    'weather.intensity.light': '轻微',
    'weather.intensity.medium': '中等',
    'weather.intensity.heavy': '强',
    'weather.intensity.remark': '备注',
    'weather.intensity.hint': '强度影响粒子密度/速度/风偏/云量与积水生长；保存后在线玩家即时生效，无需重启。',
    'weather.intensity.saved': '强度配置已保存并广播',
    'weather.intensity.reset': '恢复默认',
    'weather.intensity.resetConfirm': '恢复参考语义默认档？',
    'weather.intensity.resetDone': '已恢复默认档',
    'weather.sky.rain': '雨',
    'weather.sky.snow': '雪',
    'weather.sky.storm': '风暴',
    'weather.sky.blizzard': '暴雪',
    'weather.sky.leaves': '落叶',
    'weather.sky.blossom': '樱花',
    'weather.sky.sandstorm': '沙暴',
    'weather.sky.overcast': '阴',
};
