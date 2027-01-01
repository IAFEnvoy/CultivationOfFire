package com.iafenvoy.cofire.registry;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.cofire.formation.FormationRest;
import com.iafenvoy.cofire.talisman.*;
import com.iafenvoy.mxt.data.talisman.TalismanType;
import com.iafenvoy.mxt.registry.MxtRegistries;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CofireTalismanTypes {
    private CofireTalismanTypes() {
    }

    public static final DeferredRegister<MapCodec<? extends TalismanType>> REGISTRY = DeferredRegister.create(MxtRegistries.TALISMAN_TYPE, CultivationOfFire.MOD_ID);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<BankTrace>> BANK_TRACE = REGISTRY.register("bank_trace", () -> BankTrace.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<Drizzle>> DRIZZLE = REGISTRY.register("drizzle", () -> Drizzle.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Veil>> VEIL = REGISTRY.register("veil", () -> FieldSigns.Veil.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Ward>> WARD = REGISTRY.register("ward", () -> FieldSigns.Ward.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.SandAlarm>> SAND_ALARM = REGISTRY.register("sand_alarm", () -> FieldSigns.SandAlarm.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Skip>> SKIP = REGISTRY.register("skip", () -> FieldSigns.Skip.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Pocket>> POCKET = REGISTRY.register("pocket", () -> FieldSigns.Pocket.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.WallEcho>> WALL_ECHO = REGISTRY.register("wall_echo", () -> FieldSigns.WallEcho.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Smoke>> SIGNAL_SMOKE = REGISTRY.register("signal_smoke", () -> FieldSigns.Smoke.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Shore>> SHORE_MARK = REGISTRY.register("shore_mark", () -> FieldSigns.Shore.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Lamp>> POINT_LAMP = REGISTRY.register("point_lamp", () -> FieldSigns.Lamp.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Seal>> CHEST_SEAL = REGISTRY.register("chest_seal", () -> FieldSigns.Seal.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Pin>> PIN = REGISTRY.register("pin", () -> FieldSigns.Pin.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Ember>> EMBER_SHOT = REGISTRY.register("ember_shot", () -> FieldSigns.Ember.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Chime>> CHIME = REGISTRY.register("chime", () -> FieldSigns.Chime.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Shed>> SHED = REGISTRY.register("shed", () -> FieldSigns.Shed.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldSigns.Undertow>> UNDERTOW = REGISTRY.register("undertow", () -> FieldSigns.Undertow.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FormationProbe>> FORMATION_PROBE = REGISTRY.register("formation_probe", () -> FormationProbe.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FormationRest>> FORMATION_REST = REGISTRY.register("formation_rest", () -> FormationRest.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<FieldRite>> FIELD_RITE = REGISTRY.register("field_rite", () -> FieldRite.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<MudTrace>> MUD_TRACE = REGISTRY.register("mud_trace", () -> MudTrace.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<Preserve>> PRESERVE = REGISTRY.register("preserve", () -> Preserve.CODEC);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<Ward>> SHELL = REGISTRY.register("shell", () -> Ward.SHELL);
    public static final DeferredHolder<MapCodec<? extends TalismanType>, MapCodec<Ward>> GROUND = REGISTRY.register("ground", () -> Ward.GROUND);
}
