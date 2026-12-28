package com.umbral.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.umbral.ClientConfig;
import com.umbral.Net;
import com.umbral.Scary;
import com.umbral.UmbralMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** Screen effects. Everything here stays inside the game. */
public final class ClientFx {
    private static final ResourceLocation[] FACES = {fx("face0"), fx("face1"), fx("face2")};
    private static final ResourceLocation EYES = fx("eyes"), HAND = fx("hand"), WHITE = fx("white");
    private static final int SCARE_TICKS = 26, BLINK_TICKS = 30, HAND_TICKS = 100;

    private static final RandomSource R = RandomSource.create();
    static int shake, text, scare, blink, eyes, hands, tear, pulse, stage;
    private static String message = "";
    private static long seed;

    private static ResourceLocation fx(String name) {
        return new ResourceLocation(UmbralMod.ID, "textures/fx/" + name + ".png");
    }

    public static void handle(Net.Packet p) {
        switch (p.fx()) {
            case SHAKE -> shake = p.ticks();
            case JUMPSCARE -> scare = SCARE_TICKS;
            case BLINK -> blink = BLINK_TICKS;
            case EYES -> { eyes = p.ticks(); seed = R.nextLong(); }
            case HANDS -> { hands = HAND_TICKS; seed = R.nextLong(); }
            case TEAR -> tear = p.ticks();
            case PULSE -> pulse = p.ticks();
            case STAGE -> stage = p.ticks();
            case TEXT -> {
                message = p.text();
                text = p.ticks();
            }
        }
    }

    static void tick() {
        if (shake > 0) shake--;
        if (text > 0) text--;
        if (scare > 0) scare--;
        if (blink > 0) blink--;
        if (eyes > 0) eyes--;
        if (hands > 0) hands--;
        if (tear > 0) tear--;
        if (pulse > 0) pulse--;
    }

    static void reset() {
        shake = text = scare = blink = eyes = hands = tear = pulse = stage = 0;
    }

    static float jitter(float size) {
        return (R.nextFloat() - 0.5f) * size;
    }

    static void render(GuiGraphics g, float partial, int w, int h) {
        boolean flashing = ClientConfig.FLASHING.get();
        if (hands > 0) {
            // Handprints appear one after another, then fade
            RandomSource r = RandomSource.create(seed);
            for (int i = 0; i < 3; i++) {
                if (HAND_TICKS - hands < i * 12) break;
                int size = h / 3;
                int x = r.nextBoolean() ? r.nextInt(w / 6 + 1) : w - size - r.nextInt(w / 6 + 1);
                image(g, HAND, x, r.nextInt(h - size), size, size, 128, 128, Math.min(0.85f, hands / 40f));
            }
        }
        if (eyes > 0) {
            RandomSource r = RandomSource.create(seed);
            int ew = w / 5;
            int x = r.nextBoolean() ? 4 : w - ew - 4;
            if (eyes % 23 > 2) { // they blink
                image(g, EYES, x, h / 5 + r.nextInt(h / 2), ew, ew / 2, 128, 64, Math.min(0.9f, eyes / 20f));
            }
        }
        if (tear > 0) {
            for (int i = 0; i < 9; i++) {
                int y = R.nextInt(h), height = 1 + R.nextInt(h / 18 + 1), shift = (int) jitter(w / 3f);
                g.fill(shift, y, w + shift, y + height, 0xF0000000);
                if (flashing && i < 3) invert(g, 0, y + height, w, 2 + R.nextInt(5));
            }
        }
        if (blink > 0) {
            // Eyelids shut, something is there in the dark, then they open
            float t = BLINK_TICKS - blink + partial;
            float closed = Math.max(0, Math.min(1, Math.min(t / 6f, (BLINK_TICKS - t) / 8f)));
            int lid = (int) (closed * h / 2) + (closed >= 1 ? 1 : 0);
            g.fill(0, 0, w, lid, 0xFF000000);
            g.fill(0, h - lid, w, h, 0xFF000000);
            if (t > 12 && t < 18) image(g, EYES, w / 2 - w / 4, h / 2 - w / 8, w / 2, w / 4, 128, 64, 1f);
        }
        if (scare > 0) jumpscare(g, partial, w, h, flashing);
        if (text > 0) {
            Component c = Component.literal(message).withStyle(Scary.STYLE);
            var font = Minecraft.getInstance().font;
            int width = Math.max(1, font.width(c));
            float scale = Math.min(3f, w * 0.8f / width);
            g.pose().pushPose();
            g.pose().translate(w / 2f + jitter(3), h / 3f + jitter(3), 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, c, -width / 2, -5, 0xFFB00000, true);
            g.pose().popPose();
        }
    }

    /** A beat of black, then the face lunges at the screen. */
    private static void jumpscare(GuiGraphics g, float partial, int w, int h, boolean flashing) {
        float t = SCARE_TICKS - scare + partial;
        g.fill(0, 0, w, h, 0xFF000000);
        if (t < 4) return;
        float lunge = Math.min(1f, (t - 4) / 4f);
        int size = (int) (h * (0.35f + lunge * lunge * 1.35f + Math.max(0, t - 8) * 0.025f));
        int x = w / 2 - size / 2 + (int) jitter(h / 10f);
        int y = h / 2 - size / 2 + (int) jitter(h / 10f);
        image(g, FACES[(int) (t / 2) % 3], x, y, size, size, 256, 256, 1f);
        if (flashing && ((int) t == 8 || (int) t == 15)) invert(g, 0, 0, w, h);
        if (scare < 5) g.fill(0, 0, w, h, ((5 - scare) * 50) << 24);
    }

    private static void image(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h,
                              int texW, int texH, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1f, 1f, 1f, alpha);
        g.blit(tex, x, y, w, h, 0f, 0f, texW, texH, texW, texH);
        g.setColor(1f, 1f, 1f, 1f);
    }

    /** Turns a strip of the screen into its negative. */
    private static void invert(GuiGraphics g, int x, int y, int w, int h) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR, GlStateManager.DestFactor.ZERO);
        g.blit(WHITE, x, y, w, h, 0f, 0f, 4, 4, 4, 4);
        RenderSystem.defaultBlendFunc();
    }
}
