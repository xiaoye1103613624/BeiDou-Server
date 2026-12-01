package org.gms.server;

import org.gms.client.Skill;
import org.gms.client.SkillFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 2026-12-01：公会技能(9100段)模板加载回归测试。
 * 验证 197 wz/Skill.wz/9100.img.xml 导入后 SkillFactory 能加载技能，
 * 且 StatEffect 的 period/reqGuildLevel/level 从 common 公式正确求值。
 */
class GuildSkillTemplateTest {

    /** 纯 maven test 无 Spring ApplicationContext（I18nUtil/SkillFactory 静态初始化依赖），
     *  加载链只能在完整服务端启动时验证；此处按环境跳过，不伪报失败。 */
    private static void requireSpringContext() {
        Assumptions.assumeTrue(
                org.gms.manager.ServerManager.getApplicationContext() != null,
                "SkillFactory 加载链需完整 Spring 上下文（真机启动服务端），纯单测跳过");
    }

    @Test
    void guildSkill9100LoadedWithTemplateFields() {
        requireSpringContext();
        // 91000000：197 common maxLevel=5 / reqGuildLevel="-1+2*x" / period="60"
        Skill skill = SkillFactory.getSkill(91000000);
        assertNotNull(skill, "9100.img.xml 应已导入且 SkillFactory 放开 9100 段遍历");
        assertTrue(skill.getMaxLevel() >= 5, "maxLevel 应来自 WZ common（>=5）");

        StatEffect e1 = skill.getEffect(1);
        assertNotNull(e1, "getEffect(1) 应有 common 公式生成的 effect");
        assertEquals(1, e1.getLevel(), "effect.level 应为传入等级");
        assertEquals(60, e1.getPeriod(), "91000000 period=60 分钟（197 WZ）");
        // reqGuildLevel="-1+2*x"：level=1 → 1
        assertEquals(1, e1.getReqGuildLevel());

        StatEffect e2 = skill.getEffect(2);
        assertNotNull(e2);
        assertEquals(3, e2.getReqGuildLevel(), "level=2 → -1+2*2=3");
    }

    @Test
    void permanentGuildSkillHasNegativePeriod() {
        requireSpringContext();
        // 91000006：197 common 无 period → getPeriod() 默认 <=0 → 永久（timestamp=-1）
        Skill skill = SkillFactory.getSkill(91000006);
        assertNotNull(skill);
        StatEffect e = skill.getEffect(1);
        assertNotNull(e);
        assertTrue(e.getPeriod() <= 0, "无 period 的技能应为永久（period<=0）");
    }
}
