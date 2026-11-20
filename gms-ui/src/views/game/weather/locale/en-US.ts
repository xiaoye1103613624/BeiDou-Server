export default {
  // menu
  'menu.game.weather': 'Weather',

  // status bar / common
  'weather.status.clock': 'Game Time',
  'weather.status.sky': 'Sky',
  'weather.status.season': 'Season',
  'weather.status.skyOverridden': 'Sky Overridden',
  'weather.status.timeOverridden': 'Time Overridden',
  'weather.status.bareSky': 'Bare Sky',
  'weather.button.refreshState': 'Refresh State',
  'weather.button.reload': 'Reload Weather',

  // seasons
  'weather.season.SPRING': 'Spring',
  'weather.season.SUMMER': 'Summer',
  'weather.season.AUTUMN': 'Autumn',
  'weather.season.WINTER': 'Winter',

  // quick times (override)
  'weather.override.quick.dawn': 'Dawn',
  'weather.override.quick.day': 'Day',
  'weather.override.quick.dusk': 'Dusk',
  'weather.override.quick.night': 'Night',

  // tabs
  'weather.tab.region': 'Regions',
  'weather.tab.seasonWeight': 'Season Weights',
  'weather.tab.mapRegion': 'Map Regions',
  'weather.tab.override': 'Overrides',
  'weather.tab.timing': 'Timing',

  // shared columns / text
  'weather.column.remark': 'Remark',
  'weather.column.operate': 'Operations',
  'weather.enabled.yes': 'Enabled',
  'weather.enabled.no': 'Disabled',
  'weather.confirm.delete': 'Delete this record?',

  // placeholders
  'weather.placeholder.filterRegion': 'Search region / remark',
  'weather.placeholder.filterSeasonWeight': 'Search season / sky / weight',
  'weather.placeholder.filterMapRegion': 'Search map id / region / remark',

  // region
  'weather.region.column.id': 'ID',
  'weather.region.column.regionName': 'Region',
  'weather.region.column.forcedProfile': 'Forced Sky',
  'weather.region.column.tintRgb': 'Night Tint',
  'weather.region.column.biasCsv': 'Weight Bias',
  'weather.region.column.enabled': 'Enabled',
  'weather.region.addTitle': 'Add Region',
  'weather.region.editTitle': 'Edit Region',
  'weather.region.rollRandom': 'Random roll',
  'weather.region.biasHint': 'Weight multipliers for 9 profiles, comma separated; blank = no override',

  // season weight
  'weather.seasonWeight.column.id': 'ID',
  'weather.seasonWeight.column.season': 'Season',
  'weather.seasonWeight.column.profileId': 'Sky',
  'weather.seasonWeight.column.weight': 'Weight',
  'weather.seasonWeight.addTitle': 'Add Season Weight',
  'weather.seasonWeight.editTitle': 'Edit Season Weight',

  // map region
  'weather.mapRegion.column.id': 'ID',
  'weather.mapRegion.column.mapId': 'Map ID',
  'weather.mapRegion.column.regionName': 'Region',
  'weather.mapRegion.addTitle': 'Add Map Region',
  'weather.mapRegion.editTitle': 'Edit Map Region',

  // override
  'weather.override.remaining': 'Remaining',
  'weather.override.set': 'Set Override',
  'weather.override.clearAll': 'Clear All',
  'weather.override.confirmClear': 'Clear all overrides?',
  'weather.override.column.id': 'ID',
  'weather.override.column.scope': 'Scope',
  'weather.override.column.profileId': 'Sky',
  'weather.override.column.timeMinute': 'Game Time',
  'weather.override.column.bareSky': 'Bare Sky',
  'weather.override.column.expireAt': 'Expire At',
  'weather.override.column.holdMs': 'Hold (ms)',
  'weather.override.quickTime': 'Quick Time',
  'weather.override.noChange': 'Unchanged',
  'weather.override.timePlaceholder': 'HH:MM, e.g. 12:30',
  'weather.override.timeHint': 'Enter a game time 00:00-23:59, or pick a quick time below',
  'weather.override.holdHint': 'Hold duration in milliseconds, default 3600000 (1 hour)',
  'weather.override.bareSky.true': 'Yes',
  'weather.override.bareSky.false': 'No',

  // timing
  'weather.timing.title': 'Timing Settings',
  'weather.timing.dayLength': 'Day Length (min)',
  'weather.timing.dayLengthHint': 'Game day/night cycle length, 10-1440',
  'weather.timing.rollInterval': 'Sky Roll Interval (min)',
  'weather.timing.rollIntervalHint': 'Region sky random roll interval, 1-720',
  'weather.timing.broadcastInterval': 'Broadcast Interval (s)',
  'weather.timing.broadcastIntervalHint': 'Online player weather broadcast interval, 10-600',
  'weather.timing.restartHint': 'Note: changes to the broadcast interval take effect after the next restart.',

  // messages
  'weather.message.reloadSuccess': 'Weather reloaded',
  'weather.message.created': 'Created successfully',
  'weather.message.updated': 'Saved successfully',
  'weather.message.deleted': 'Deleted successfully',
  'weather.message.setSuccess': 'Override set',
  'weather.message.clearSuccess': 'Overrides cleared',
  'weather.message.regionNameRequired': 'Please select a region',
  'weather.message.tintInvalid': 'Invalid tint, enter 6 hex digits',
  'weather.message.biasInvalid': 'Invalid bias, 9 numbers required',
  'weather.message.seasonRequired': 'Please select a season',
  'weather.message.profileRequired': 'Please select a sky profile',
  'weather.message.weightInvalid': 'Invalid weight',
  'weather.message.mapIdInvalid': 'Invalid map id',
  'weather.message.timeInvalid': 'Invalid time format, enter HH:MM',
  'weather.message.holdInvalid': 'Invalid hold duration, at least 1000 ms',
    'weather.tab.intensity': 'Intensity',
    'weather.intensity.title': 'Realistic weather intensity (0=light / 1=medium / 2=heavy)',
    'weather.intensity.light': 'Light',
    'weather.intensity.medium': 'Medium',
    'weather.intensity.heavy': 'Heavy',
    'weather.intensity.remark': 'Remark',
    'weather.intensity.hint': 'Intensity scales particle density/speed/drift/cloud and puddle growth; changes broadcast live, no restart needed.',
    'weather.intensity.saved': 'Intensity saved and broadcast',
    'weather.intensity.reset': 'Reset',
    'weather.intensity.resetConfirm': 'Restore reference-semantic defaults?',
    'weather.intensity.resetDone': 'Defaults restored',
    'weather.sky.rain': 'Rain',
    'weather.sky.snow': 'Snow',
    'weather.sky.storm': 'Storm',
    'weather.sky.blizzard': 'Blizzard',
    'weather.sky.leaves': 'Leaves',
    'weather.sky.blossom': 'Blossom',
    'weather.sky.sandstorm': 'Sandstorm',
    'weather.sky.overcast': 'Overcast',
};
