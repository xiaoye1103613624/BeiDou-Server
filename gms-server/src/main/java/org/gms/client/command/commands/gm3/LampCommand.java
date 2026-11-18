/*
    s9 port (2026-11-18): package org.gms.*.
*/
package org.gms.client.command.commands.gm3;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.command.Command;
import org.gms.server.lamp.LampCatalog;
import org.gms.server.lamp.LampPackets;

/** {@code !lamp} - preview a street lamp where you are standing, print its coordinates. */
public class LampCommand extends Command {
    {
        setDescription("Preview a street lamp here and print its coordinates.");
    }

    @Override
    public void execute(Client c, String[] params) {
        Character player = c.getPlayer();
        if (params.length < 1) {
            list(player);
            return;
        }

        if (params[0].equalsIgnoreCase("clear")) {
            LampPackets.clear(player);
            player.dropMessage(6, "Cleared the preview lamps on this map.");
            return;
        }

        final int id;
        try {
            id = Integer.parseInt(params[0]);
        } catch (NumberFormatException e) {
            player.dropMessage(6, "!lamp <id> | !lamp clear. Use !lamp with no argument to list them.");
            return;
        }
        if (!LampCatalog.isValid(id)) {
            player.dropMessage(6, "No lamp " + id + ". Valid ids are 0.." + (LampCatalog.size() - 1) + ".");
            return;
        }

        final int x = player.getPosition().x;
        final int y = player.getPosition().y;
        final int mapId = player.getMapId();

        LampPackets.sendTo(player, id, mapId, x, y);

        player.dropMessage(6, "Lamp " + id + " (" + LampCatalog.NAMES[id] + ") at map "
                + mapId + "  (" + x + ", " + y + ")");
        player.dropMessage(6, "    { " + mapId + ", " + x + ", " + y + ", " + id + " },");
    }

    private void list(Character player) {
        player.dropMessage(6, "!lamp <id> - preview a lamp here.  !lamp clear - remove them.  "
                + LampCatalog.size() + " available:");
        for (int i = 0; i < LampCatalog.size(); i++) {
            final int lights = LampCatalog.LIGHTS[i];
            player.dropMessage(6, "  " + i + "  " + LampCatalog.NAMES[i]
                    + "  (" + lights + (lights == 1 ? " light" : " lights") + ")  "
                    + LampCatalog.WHERE[i]);
        }
    }
}
