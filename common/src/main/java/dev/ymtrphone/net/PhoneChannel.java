package dev.ymtrphone.net;

import net.minecraft.resources.ResourceLocation;

public final class PhoneChannel {
    public static final ResourceLocation ID = new ResourceLocation("ymtrphone", "main");
    public static final int PROTOCOL = 1;
    public static final int OK = 0;
    public static final int UNAVAILABLE = 1;
    public static final int INVALID_PACKAGE = 2;
    public static final int INSUFFICIENT_EMERALDS = 3;
    public static final int BALANCE_LIMIT = 4;
    public static final int RATE_LIMITED = 5;
    public static final int BAD_REQUEST = 6;

    private PhoneChannel() {}
}
