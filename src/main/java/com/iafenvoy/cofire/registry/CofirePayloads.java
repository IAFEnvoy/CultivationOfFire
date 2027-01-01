package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.cultivation.Whisper;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.MainThreadPayloadHandler;

public final class CofirePayloads {
    private CofirePayloads() {
    }

    static void register(IEventBus modEventBus) {
        modEventBus.addListener(RegisterPayloadHandlersEvent.class, e -> e.registrar("1").playToServer(Whisper.Request.TYPE,
                ByteBufCodecs.stringUtf8(128).map(Whisper.Request::new, Whisper.Request::input),
                new MainThreadPayloadHandler<>(Whisper::receive)));
    }
}
