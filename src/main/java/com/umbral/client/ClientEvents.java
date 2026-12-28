package com.umbral.client;

import com.umbral.ClientConfig;
import com.umbral.UmbralMod;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = UmbralMod.ID, value = Dist.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END && !Minecraft.getInstance().isPaused()) ClientFx.tick();
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles e) {
        if (ClientFx.shake <= 0) return;
        e.setPitch(e.getPitch() + ClientFx.jitter(3f));
        e.setYaw(e.getYaw() + ClientFx.jitter(3f));
        e.setRoll(e.getRoll() + ClientFx.jitter(5f));
    }

    /** The view squeezes in on each heartbeat, and tilts while something watches. */
    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (ClientFx.pulse > 0) e.setFOV(e.getFOV() - Math.sin(ClientFx.pulse * 0.6) * 7);
    }

    @SubscribeEvent
    public static void lean(ViewportEvent.ComputeCameraAngles e) {
        if (ClientFx.eyes > 0) e.setRoll(e.getRoll() + Math.min(ClientFx.eyes, 40) * 0.12f);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor e) {
        float keep = 1f - ClientFx.stage * 0.2f;
        e.setRed(e.getRed() * Math.max(keep, 0.2f) + ClientFx.stage * 0.02f);
        e.setGreen(e.getGreen() * keep);
        e.setBlue(e.getBlue() * keep);
    }

    @SubscribeEvent
    public static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientFx.reset();
    }

    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("umbralflash").executes(c -> {
            boolean on = !ClientConfig.FLASHING.get();
            ClientConfig.FLASHING.set(on);
            ClientConfig.FLASHING.save();
            c.getSource().sendSuccess(() -> Component.literal("Umbral flashing " + (on ? "on" : "off")), false);
            return 1;
        }));
    }
}
