package com.hakan.duvar;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.ThreadLocalRandom;

public class DuvarHighlightMod implements ClientModInitializer {
    private boolean tirmanisAcik = false;
    private boolean vurguAcik = true;

    private boolean zipladi = false;
    private boolean bitti = false;
    private int baslangicYBlock = Integer.MIN_VALUE;
    private int ardisikKoymaSayaci = 0;
    private int boslukAdimi = 2;

    private Float oncekiYaw = null;
    private Float oncekiPitch = null;
    private int donusTick = 0;
    private int beklemeTick = 0;

    // Ekranda parlak cizilecek hedef blok ve konulacak yer
    private BlockPos vurgulananDuvar = null;
    private BlockPos hedefBosluk = null;

    @Override
    public void onInitializeClient() {
        KeyMapping tirmanisTusu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Duvar Tirmanis Ac/Kapat",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                KeyMapping.Category.MISC
        ));

        KeyMapping vurguTusu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Blok Kenar Vurgu Ac/Kapat",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_B,
                KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (tirmanisTusu.consumeClick()) {
                tirmanisAcik = !tirmanisAcik;
                if (mc.player != null) {
                    mc.player.displayClientMessage(
                            Component.literal("§6[Duvar] §fTirmanis: " + (tirmanisAcik ? "§aACIK" : "§cKAPALI")),
                            true
                    );
                }
            }

            while (vurguTusu.consumeClick()) {
                vurguAcik = !vurguAcik;
                if (mc.player != null) {
                    mc.player.displayClientMessage(
                            Component.literal("§6[Duvar] §fKenar Vurgu: " + (vurguAcik ? "§aACIK" : "§cKAPALI")),
                            true
                    );
                }
            }

            tick(mc);
        });

        // Baktigin blogu ve parkur icin konulacak yan duvar hedefini parlak ciz
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            if (!vurguAcik) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) return;

            PoseStack poseStack = context.matrixStack();
            if (poseStack == null) return;
            Vec3 camPos = context.camera().getPosition();
            VertexConsumer lines = context.consumers().getBuffer(RenderType.lines());

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

            // 1) Normal baktigin blogun kenari (Parlak Camgobegi / Cyan)
            if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = hit.getBlockPos();
                BlockState state = mc.level.getBlockState(pos);
                VoxelShape shape = state.getShape(mc.level, pos);
                if (!shape.isEmpty()) {
                    AABB box = shape.bounds().move(pos).inflate(0.002);
                    LevelRenderer.renderLineBox(poseStack, lines, box, 0.0f, 1.0f, 0.9f, 0.95f);
                }
            }

            // 2) Ziplarken kullanilacak yan duvar blogu (Parlak Sari)
            if (vurgulananDuvar != null) {
                AABB wallBox = new AABB(vurgulananDuvar).inflate(0.004);
                LevelRenderer.renderLineBox(poseStack, lines, wallBox, 1.0f, 0.85f, 0.0f, 1.0f);
            }

            // 3) Parkur blogunun konulacagi bosluk (Parlak Yesil)
            if (hedefBosluk != null) {
                AABB targetBox = new AABB(hedefBosluk).inflate(0.002);
                LevelRenderer.renderLineBox(poseStack, lines, targetBox, 0.2f, 1.0f, 0.2f, 0.9f);
            }

            poseStack.popPose();
        });
    }

    private void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            vurgulananDuvar = null;
            hedefBosluk = null;
            return;
        }

        // Eski bakis acisina yumusak donus
        if (donusTick > 0 && oncekiYaw != null && oncekiPitch != null) {
            float donusHizi = 0.30f;
            float dyaw = Mth.wrapDegrees(oncekiYaw - p.getYRot()) * donusHizi;
            float dpitch = (oncekiPitch - p.getXRot()) * donusHizi;
            p.setYRot(p.getYRot() + dyaw);
            p.setXRot(Mth.clamp(p.getXRot() + dpitch, -90f, 90f));
            donusTick--;
            if (donusTick == 0) {
                oncekiYaw = null;
                oncekiPitch = null;
            }
        }

        if (beklemeTick > 0) beklemeTick--;

        // Hedef bosluk ve yan duvar tespitini her tick guncelle (vurgu icin de kullanilir)
        BlockPos hedef = BlockPos.containing(p.getX(), Math.floor(p.getY() - 0.15), p.getZ());
        if (!mc.level.getBlockState(hedef).canBeReplaced()) {
            hedef = BlockPos.containing(p.getX(), Math.floor(p.getY() - 0.95), p.getZ());
        }

        BlockPos secilenDuvar = null;
        float enIyiYaw = 0, enIyiPitch = 0, enAz = Float.MAX_VALUE;
        if (mc.level.getBlockState(hedef).canBeReplaced()) {
            Vec3 goz = p.getEyePosition();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos duvar = hedef.relative(d);
                BlockState s = mc.level.getBlockState(duvar);
                if (s.hasBlockEntity() || !s.isFaceSturdy(mc.level, duvar, d.getOpposite())) continue;

                double dx = hedef.getX() + 0.5 + d.getStepX() * 0.51 - goz.x;
                double dy = hedef.getY() + 0.5 - goz.y;
                double dz = hedef.getZ() + 0.5 + d.getStepZ() * 0.51 - goz.z;
                float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
                float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
                float fark = Math.abs(Mth.wrapDegrees(yaw - p.getYRot()));
                if (fark < enAz) {
                    enAz = fark;
                    enIyiYaw = yaw;
                    enIyiPitch = pitch;
                    secilenDuvar = duvar;
                }
            }
        }

        vurgulananDuvar = secilenDuvar;
        hedefBosluk = (secilenDuvar != null) ? hedef : null;

        // Shift basiliysa tirmanisa mudale etme
        if (p.isShiftKeyDown() || p.isCrouching()) return;

        if (p.onGround()) {
            int guncelY = (int) Math.floor(p.getY());
            if (baslangicYBlock == Integer.MIN_VALUE || guncelY > baslangicYBlock) {
                baslangicYBlock = guncelY;
            } else if (guncelY < baslangicYBlock - 1) {
                baslangicYBlock = guncelY;
                ardisikKoymaSayaci = 0;
            }
            zipladi = false;
            bitti = false;
            return;
        }

        if (p.getDeltaMovement().y > 0.18) zipladi = true;
        if (!tirmanisAcik || !zipladi || bitti || beklemeTick > 0 || mc.screen != null) return;
        if (p.getAbilities().flying || p.isFallFlying() || p.isInWater() || p.onClimbable()) return;
        if (!(p.getMainHandItem().getItem() instanceof BlockItem)) return;
        if (secilenDuvar == null) return;

        // 2-3 blokluk parkur araligi
        int mevcutYBlock = (int) Math.floor(p.getY());
        if (baslangicYBlock == Integer.MIN_VALUE) baslangicYBlock = mevcutYBlock;
        int cikilanKatman = mevcutYBlock - baslangicYBlock;
        if (cikilanKatman > 0 && cikilanKatman % boslukAdimi == 0
                && ardisikKoymaSayaci > 0 && ardisikKoymaSayaci % boslukAdimi == 0) {
            boslukAdimi = (boslukAdimi == 2) ? 3 : 2;
            ardisikKoymaSayaci = 0;
            return;
        }

        // Dogal, yumusak kamera gecisi
        if (oncekiYaw == null && oncekiPitch == null) {
            oncekiYaw = p.getYRot();
            oncekiPitch = p.getXRot();
        }
        float oran = p.isSprinting() ? 0.48f : 0.40f;
        float mikroSapmaYaw = (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.65f;
        float mikroSapmaPitch = (ThreadLocalRandom.current().nextFloat() - 0.5f) * 0.55f;

        float adimYaw = Mth.clamp(Mth.wrapDegrees(enIyiYaw - p.getYRot()) * oran + mikroSapmaYaw, -26f, 26f);
        float adimPitch = Mth.clamp((enIyiPitch - p.getXRot()) * oran + mikroSapmaPitch, -24f, 24f);

        p.setYRot(p.getYRot() + adimYaw);
        p.setXRot(Mth.clamp(p.getXRot() + adimPitch, -90f, 90f));

        if (p.getDeltaMovement().y > 0.16) return;

        if (p.pick(p.blockInteractionRange(), 1.0f, false) instanceof BlockHitResult h
                && h.getType() == HitResult.Type.BLOCK
                && h.getBlockPos().relative(h.getDirection()).equals(hedef)
                && mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, h).consumesAction()) {
            p.swing(InteractionHand.MAIN_HAND);
            bitti = true;
            ardisikKoymaSayaci++;
            beklemeTick = p.isSprinting() ? 1 : 2;
            donusTick = 4;
        }
    }
}
