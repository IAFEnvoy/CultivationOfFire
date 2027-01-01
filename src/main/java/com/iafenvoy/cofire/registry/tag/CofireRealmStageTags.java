package com.iafenvoy.cofire.registry.tag;

import com.iafenvoy.cofire.CultivationOfFire;
import com.iafenvoy.mxt.data.cultivation.RealmStage;
import com.iafenvoy.mxt.registry.MxtResourceKeys;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;

public final class CofireRealmStageTags {
    private CofireRealmStageTags() {
    }

    public static final TagKey<RealmStage> ANCHOR_BOOTS = create("anchor_boots");
    public static final TagKey<RealmStage> CONCEALMENT = create("concealment");
    public static final TagKey<RealmStage> FASTING = create("fasting");
    public static final TagKey<RealmStage> FINAL_PRACTICE = create("final_practice");
    public static final TagKey<RealmStage> INTROSPECTION = create("introspection");
    public static final TagKey<RealmStage> MIND_PAGODA = create("mind_pagoda");
    public static final TagKey<RealmStage> MOORING = create("mooring");
    public static final TagKey<RealmStage> QUIET_HANDS = create("quiet_hands");
    public static final TagKey<RealmStage> ROUTE_MARKER = create("route_marker");
    public static final TagKey<RealmStage> SECOND_MEAL = create("second_meal");
    public static final TagKey<RealmStage> SILENCE_BANNER = create("silence_banner");
    public static final TagKey<RealmStage> SLOW_WALK = create("slow_walk");
    public static final TagKey<RealmStage> SPIDER_BOW = create("spider_bow");
    public static final TagKey<RealmStage> STANDING = create("standing");
    public static final TagKey<RealmStage> WHISPER = create("whisper");
    public static final TagKey<RealmStage> WHISPER_ECHO = create("whisper_echo");
    public static final TagKey<RealmStage> WHISPER_FAR = create("whisper_far");
    public static final TagKey<RealmStage> WHISPER_GROUP = create("whisper_group");

    private static TagKey<RealmStage> create(String path) {
        return TagKey.create(MxtResourceKeys.REALM_STAGE, Identifier.fromNamespaceAndPath(CultivationOfFire.MOD_ID, path));
    }
}
