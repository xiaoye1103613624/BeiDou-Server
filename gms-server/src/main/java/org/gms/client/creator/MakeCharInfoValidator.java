package org.gms.client.creator;

import org.gms.client.Character;
import org.gms.provider.Data;
import org.gms.provider.DataProviderFactory;
import org.gms.provider.wz.WZFiles;

public class MakeCharInfoValidator {
    private static final MakeCharInfo charFemale;
    private static final MakeCharInfo charMale;
    private static final MakeCharInfo orientCharFemale;
    private static final MakeCharInfo orientCharMale;
    private static final MakeCharInfo premiumCharFemale;
    private static final MakeCharInfo premiumCharMale;

    static {
        Data data = DataProviderFactory.getDataProvider(WZFiles.ETC).getData("MakeCharInfo.img");
        charFemale = new MakeCharInfo(data.getChildByPath("Info/CharFemale"));
        charMale = new MakeCharInfo(data.getChildByPath("Info/CharMale"));
        orientCharFemale = new MakeCharInfo(data.getChildByPath("OrientCharFemale"));
        orientCharMale = new MakeCharInfo(data.getChildByPath("OrientCharMale"));
        premiumCharFemale = new MakeCharInfo(data.getChildByPath("PremiumCharFemale"));
        premiumCharMale = new MakeCharInfo(data.getChildByPath("PremiumCharMale"));
    }

    private static MakeCharInfo getMakeCharInfo(Character character) {
        return switch (character.getJob()) {
            case BEGINNER, WARRIOR, MAGICIAN, BOWMAN, THIEF, PIRATE -> character.isMale() ? charMale : charFemale;
            // 龙神(EVAN)出生 Job.EVAN(2001)。其脸/发/肤/装外观在精简 WZ 中与冒险家共用
            // Info/CharMale|CharFemale 池（客户端 MakeCharInfo.img 无 evan 专属池），
            // 走 charMale/charFemale 校验；verifyCharacter 对非 BEGINNER/NOBLESSE/LEGEND
            // 不校验装备，故不会因武器白名单二次拒绝。
            case EVAN -> character.isMale() ? charMale : charFemale;
            case NOBLESSE -> character.isMale() ? premiumCharMale : premiumCharFemale;
            case LEGEND -> character.isMale() ? orientCharMale : orientCharFemale;
            // 192 创角职业：其脸/发/肤在精简 WZ 中同样与冒险家共用 Info/CharMale|CharFemale 池；
            // verifyCharacter 对非 BEGINNER/NOBLESSE/LEGEND 不校验装备，故不会因武器池二次拒绝。
            case RESISTANCE_LEGIONNAIRE, WIND_ARCHER_BEGINNER, DEMON_SLAYER, PHANTOM, MIHILE,
                 LUMINOUS, KAISER, ANGELIC_BUSTER, XENON, ZERO, SHADE, PINK_BEAN, KINESIS,
                 CADENA, ILLIUM, ARK, HOYOUNG, ADELE, KAIN, YETI, LARA, MOXUAN, HAYATO,
                 KANNA, CHASE -> character.isMale() ? charMale : charFemale;
            default -> null;
        };
    }

    /** 192 建角标记：192 外观 id 不在 s9 的 083 MakeCharInfo WZ 池内，需跳过 083 池校验。 */
    private static final ThreadLocal<Boolean> SKIP_083_POOL = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public static void begin192() { SKIP_083_POOL.set(Boolean.TRUE); }
    public static void end192() { SKIP_083_POOL.set(Boolean.FALSE); }

    public static boolean isNewCharacterValid(Character character) {
        // 192 模式：CreateCharHandler.handle192 已做通用外观不变量校验，
        // 且 s9 无 192 MakeCharInfo 池，跳过 083 池校验（否则 30 职业全被拒）。
        if (Boolean.TRUE.equals(SKIP_083_POOL.get())) {
            return true;
        }
        MakeCharInfo makeCharInfo = getMakeCharInfo(character);
        if (makeCharInfo == null) return false;

        return makeCharInfo.verifyCharacter(character);
    }
}
