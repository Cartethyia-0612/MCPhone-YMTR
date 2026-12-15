package dev.ymtrphone.client;

import net.minecraft.network.chat.Component;

final class Tr {
    private Tr() {}

    static String t(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }
}
