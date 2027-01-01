package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.cultivation.Concealment;
import com.iafenvoy.cofire.cultivation.Introspection;
import com.iafenvoy.saturn.runtime.keybind.KeybindManager;
import com.iafenvoy.saturn.runtime.keybind.ServerKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public final class CofireServerKeys {
    private CofireServerKeys() {
    }

    public static final ServerKey CONCEAL = new ServerKey(Identifier.parse("cofire:conceal"));
    public static final ServerKey INTROSPECT = new ServerKey(Identifier.parse("cofire:introspect"));

    static void register() {
        KeybindManager.register(INTROSPECT, (sender, pressed) -> {
            if (pressed && sender instanceof ServerPlayer p) Introspection.begin(p);
        });
        KeybindManager.register(CONCEAL, (sender, pressed) -> {
            if (pressed && sender instanceof ServerPlayer p) Concealment.toggle(p);
        });
    }
}
