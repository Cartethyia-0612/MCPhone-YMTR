package dev.ymtrphone.client;

import com.november.mcphone.api.client.app.IPhoneApp;
import com.november.mcphone.api.client.app.RequiredMod;
import com.november.mcphone.api.client.ui.IPhonePage;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Client-only MCPhone App. The server never loads this class. */
public final class YmtrPhoneApp implements IPhoneApp {
    @Override
    public ResourceLocation getId() {
        return new ResourceLocation("ymtrphone", "transit");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("ymtrphone.app.name");
    }

    @Override
    public ResourceLocation getIconTexture() {
        return new ResourceLocation("ymtrphone", "textures/app/transit.png");
    }

    @Override
    public IPhonePage openPage() {
        return new TransitPage();
    }

    @Override
    public void onPress() {
        // openPage() is the supported path inside the phone.
    }

    @Override
    public boolean isAvailable() {
        return YmtrSupport.isAvailable();
    }

    @Override
    public List<RequiredMod> requiredMods() {
        return List.of(new RequiredMod("mtr", "Yomi's Minecraft Transit Railway"));
    }

    @Override
    public String getVersion() {
        return "1.0.3";
    }

    @Override
    public String getAuthor() {
        return "MCPhone YMTR add-on contributors";
    }

    @Override
    public String getDescription() {
        return Component.translatable("ymtrphone.app.description").getString();
    }
}
