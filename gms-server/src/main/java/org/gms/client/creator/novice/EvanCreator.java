/*
    This file is part of the HeavenMS MapleStory Server
    Copyleft (L) 2016 - 2019 RonanLana

    Extended for BeiDou s9: Evan (龙神) CREATE_CHAR job=3.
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
 * 龙神独立创角：出生 Job.EVAN(2001)，教程图 MapId.EVAN_TUTORIAL_START。
 */
public class EvanCreator extends CharacterFactory {

    private static CharacterFactoryRecipe createRecipe(Job job, int level, int map, int top, int bottom, int shoes, int weapon) {
        CharacterFactoryRecipe recipe = new CharacterFactoryRecipe(job, level, map, top, bottom, shoes, weapon);
        // 无独立龙神指南道具时复用新手指南占位
        giveItem(recipe, ItemId.BEGINNERS_GUIDE, 1, InventoryType.ETC);
        return recipe;
    }

    private static void giveItem(CharacterFactoryRecipe recipe, int itemid, int quantity, InventoryType itemType) {
        recipe.addStartingItem(itemid, quantity, itemType);
    }

    public static int createCharacter(Client c, String name, int face, int hair, int skin, int top, int bottom, int shoes, int weapon, int gender) {
        return createNewCharacter(c, name, face, hair, skin, gender,
                createRecipe(Job.EVAN, 1, MapId.EVAN_TUTORIAL_START, top, bottom, shoes, weapon));
    }
}
