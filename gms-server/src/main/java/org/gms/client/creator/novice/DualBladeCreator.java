/*
    This file is part of the HeavenMS MapleStory Server
    Copyleft (L) 2016 - 2019 RonanLana

    Extended for BeiDou s9: Dual Blade (双刀) CREATE_CHAR job=4.
*/
package org.gms.client.creator.novice;

import org.gms.client.Client;
import org.gms.client.Job;
import org.gms.client.creator.CharacterFactory;
import org.gms.client.creator.CharacterFactoryRecipe;
import org.gms.client.inventory.InventoryType;
import org.gms.constants.id.ItemId;
import org.gms.constants.id.MapId;

/**
 * 双刀独立创角：出生仍为新手 Job.BEGINNER(0)，落在双刀教程/隐秘花园图；
 * 首转由原生 NPC 改为 BLADE_RECRUIT(430)。
 */
public class DualBladeCreator extends CharacterFactory {

    private static CharacterFactoryRecipe createRecipe(Job job, int level, int map, int top, int bottom, int shoes, int weapon) {
        CharacterFactoryRecipe recipe = new CharacterFactoryRecipe(job, level, map, top, bottom, shoes, weapon);
        giveItem(recipe, ItemId.BEGINNERS_GUIDE, 1, InventoryType.ETC);
        return recipe;
    }

    private static void giveItem(CharacterFactoryRecipe recipe, int itemid, int quantity, InventoryType itemType) {
        recipe.addStartingItem(itemid, quantity, itemType);
    }

    public static int createCharacter(Client c, String name, int face, int hair, int skin, int top, int bottom, int shoes, int weapon, int gender) {
        return createNewCharacter(c, name, face, hair, skin, gender,
                createRecipe(Job.BEGINNER, 1, MapId.DUALBLADE_TUTORIAL_START, top, bottom, shoes, weapon));
    }
}
