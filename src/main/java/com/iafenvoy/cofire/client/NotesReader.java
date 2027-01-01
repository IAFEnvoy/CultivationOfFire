package com.iafenvoy.cofire.client;

import com.iafenvoy.cofire.registry.CofireItems;
import com.iafenvoy.handbook.MarkdownBook;
import com.iafenvoy.handbook.ReaderScreen;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.io.IOException;

public final class NotesReader {
    public static void open(PlayerInteractEvent.RightClickItem event) {
        if (!event.getLevel().isClientSide()) return;
        ItemStack stack = event.getItemStack();
        if (!stack.is(CofireItems.FIELD_NOTES.get())) {
            // Pre-migration copies carry a translated marker on the first page.
            WrittenBookContent book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (book == null || book.pages().isEmpty()
                    || !(book.pages().getFirst().raw().getContents() instanceof TranslatableContents c)
                    || !"cofire.notes.menu.0".equals(c.getKey())) return;
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        try {
            Minecraft client = Minecraft.getInstance();
            String locale = client.getLanguageManager().getSelected();
            ResourceManager resources = client.getResourceManager();
            Identifier root = Identifier.fromNamespaceAndPath("cofire", "handbook/" + locale);
            if (resources.getResource(root.withSuffix("/index.md")).isEmpty())
                root = Identifier.parse("cofire:handbook/" + (locale.startsWith("zh") ? "zh_cn" : "en_us"));
            client.setScreen(new ReaderScreen(MarkdownBook.load(resources, root)));
        } catch (IOException | RuntimeException ex) {
            LogUtils.getLogger().warn("Could not load Fireside Notes", ex);
            ReaderScreen.reportFailure();
        }
    }
}
