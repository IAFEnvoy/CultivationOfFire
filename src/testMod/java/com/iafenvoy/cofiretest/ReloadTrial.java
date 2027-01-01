package com.iafenvoy.cofiretest;

import com.iafenvoy.cofire.registry.CofireResourceKeys;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;

final class ReloadTrial {
    private static int seconds(MinecraftServer s) {
        return s.registryAccess().lookupOrThrow(CofireResourceKeys.BALANCE_PLAN).getValue(Identifier.parse("cofire:buoy_blank")).seconds();
    }

    static void run(GameTestHelper helper) {
        MinecraftServer s = helper.getLevel().getServer();
        try {
            Path root = Path.of("world/datapacks/trial/data/cofire");
            Path plan = root.resolve("cofire/balance_plan/buoy_blank.json");
            Path tag = root.resolve("tags/item/reload_check.json");
            TagKey<Item> key = ItemTags.create(Identifier.parse("cofire:reload_check"));
            int before = seconds(s);
            boolean old = Items.DIAMOND.getDefaultInstance().is(key);
            if (before != (old ? 62 : 61)) throw new IllegalStateException("startup seconds=" + before);
            Files.createDirectories(tag.getParent());
            Files.writeString(tag, old ? "{\"values\":[]}" : "{\"values\":[\"minecraft:diamond\"]}");
            Files.writeString(plan, Files.readString(plan).replace("\"seconds\": " + before, "\"seconds\": " + (123 - before)));
            s.reloadResources(s.getPackRepository().getSelectedIds()).whenCompleteAsync((ignored, error) -> {
                if (error != null) helper.testInfo.fail(Component.literal(error.toString()));
                else if (Items.DIAMOND.getDefaultInstance().is(key) != old) {
                    System.out.println("RELOAD_PASS tag changed, seconds " + before + " -> " + seconds(s));
                    helper.succeed();
                } else helper.testInfo.fail(Component.literal("tag unchanged"));
            }, s);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
