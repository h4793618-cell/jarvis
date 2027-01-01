package dev.util;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.text.Text;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.util.Hand;
import net.minecraft.item.Items;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.item.BlockItem;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class Jarvis implements ClientModInitializer {
    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of("jarvis", "main"));

    private boolean fly, bright, sprint, noFall, aura, step, jump, respawn, hunter, walking, spider;
    private KeyBinding menuKey;
    private boolean autoEat, autoTool, autoWalk, eating, autoMine, autoBuild, fastPlace;
    private boolean speedBoost, glide, airJump, jumpHeld;
    private static final Path PASSWORD_FILE =
            FabricLoader.getInstance().getConfigDir().resolve("jarvis-password.txt");

    private static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
    private boolean unlocked;
    private boolean trigger, autoMace, smashed;
    private int pearlTimer, oldSlot;
    private boolean pearlRequested;
    private int speed = 1;

    @Override
    public void onInitializeClient() {
        menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT);
        HudElementRegistry.addLast(Identifier.of("jarvis", "hud"), (context, counter) -> {
            var font = MinecraftClient.getInstance().textRenderer;
            String[] lines = {
                    fly ? "Fly x" + speed : null,
                    bright ? "Fullbright" : null,
                    sprint ? "AutoSprint" : null,
                    noFall ? "NoFall" : null,
                    aura ? "MobAura" : null,
                    step ? "Step" : null,
                    jump ? "HighJump" : null,
                    respawn ? "AutoRespawn" : null,
                    hunter ? "Hunter" : null,
                    spider ? "Spider" : null,
                    trigger ? "TriggerBot" : null,
                    autoMace ? "AutoMace" : null,
                    autoEat ? "AutoEat" : null,
                    autoTool ? "AutoTool" : null,
                    autoWalk ? "AutoWalk" : null,
                    autoMine ? "AutoMine" : null,
                    autoBuild ? "AutoBuild" : null,
                    fastPlace ? "FastPlace" : null,
                    speedBoost ? "Speed" : null,
                    glide ? "Glide" : null,
                    airJump ? "AirJump" : null
            };
            int y = 4;
            for (String line : lines) {
                if (line == null) continue;
                context.drawTextWithShadow(font, line, 4, y, 0xFF55FF55);
                y += 10;
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.jarvis." + name, InputUtil.Type.KEYSYM, code, CATEGORY));
    }

    private void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        while (menuKey.wasPressed()) client.setScreen(unlocked ? new Menu() : new Lock());

        var stepHeight = player.getAttributeInstance(EntityAttributes.STEP_HEIGHT);
        if (stepHeight != null && step) stepHeight.setBaseValue(1.0);
        if (jump) player.addStatusEffect(
                new StatusEffectInstance(StatusEffects.JUMP_BOOST, 20, 3, false, false));
        if (respawn && player.isDead()) player.requestRespawn();
        if (aura && client.currentScreen == null && player.getAttackCooldownProgress(0) >= 1) {
            for (Entity target : client.world.getEntities()) {
                if (target instanceof HostileEntity mob && mob.isAlive()
                        && player.squaredDistanceTo(mob) < 9) {
                    client.interactionManager.attackEntity(player, mob);
                    player.swingHand(Hand.MAIN_HAND);
                    break;
                }
            }
        }
        pearlCatch(client, player);
        helpers(client, player);
        hunt(client, player);
        crosshairAttack(client, player);
        if (fly) player.getAbilities().allowFlying = true;
        if (spider && player.horizontalCollision) {
            var v = player.getVelocity();
            player.setVelocity(v.x, 0.2, v.z);
        }
        player.getAbilities().setFlySpeed(fly ? 0.05f * speed : 0.05f);
        if (noFall && player.fallDistance > 2 && !player.isGliding()
                && !player.getMainHandStack().isOf(Items.MACE))
            player.networkHandler.sendPacket(
                    new PlayerMoveC2SPacket.OnGroundOnly(true, player.horizontalCollision));
        if (bright) player.addStatusEffect(
                new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false));
        if (sprint && client.options.forwardKey.isPressed() && !player.horizontalCollision)
            player.setSprinting(true);
    }

    private void crosshairAttack(MinecraftClient client, ClientPlayerEntity player) {
        if (player.isOnGround()) smashed = false;
        if (client.currentScreen != null
                || !(client.targetedEntity instanceof HostileEntity mob) || !mob.isAlive()) return;

        boolean falling = player.fallDistance > 1.5 && player.getVelocity().y < 0;
        if (autoMace && falling && !smashed) {
            for (int slot = 0; slot < 9; slot++) {
                if (player.getInventory().getStack(slot).isOf(Items.MACE)) {
                    player.getInventory().setSelectedSlot(slot);
                    client.interactionManager.attackEntity(player, mob);
                    player.swingHand(Hand.MAIN_HAND);
                    smashed = true;
                    return;
                }
            }
        }
        if (trigger && player.getAttackCooldownProgress(0) >= 1) {
            client.interactionManager.attackEntity(player, mob);
            player.swingHand(Hand.MAIN_HAND);
        }
    }

    private void helpers(MinecraftClient client, ClientPlayerEntity player) {
        if (autoWalk && client.currentScreen == null) client.options.forwardKey.setPressed(true);

        if (autoMine && client.currentScreen == null) client.options.attackKey.setPressed(true);

        if (autoBuild && client.currentScreen == null
                && player.getMainHandStack().getItem() instanceof BlockItem) {
            var below = player.getBlockPos().down();
            if (client.world.getBlockState(below).isReplaceable()) {
                for (Direction direction : Direction.values()) {
                    var neighbor = below.offset(direction);
                    if (client.world.getBlockState(neighbor).isReplaceable()) continue;
                    var side = direction.getOpposite();
                    var point = Vec3d.ofCenter(neighbor).add(
                            side.getOffsetX() * 0.5, side.getOffsetY() * 0.5, side.getOffsetZ() * 0.5);
                    client.interactionManager.interactBlock(player, Hand.MAIN_HAND,
                            new BlockHitResult(point, side, neighbor, false));
                    player.swingHand(Hand.MAIN_HAND);
                    break;
                }
            }
        }

        // vanilla waits 4 ticks between placements; this places every tick while use is held
        if (fastPlace && client.currentScreen == null && client.options.useKey.isPressed()
                && player.getMainHandStack().getItem() instanceof BlockItem
                && client.crosshairTarget instanceof BlockHitResult target
                && target.getType() == HitResult.Type.BLOCK) {
            client.interactionManager.interactBlock(player, Hand.MAIN_HAND, target);
            player.swingHand(Hand.MAIN_HAND);
        }

        var move = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speedBoost && move != null) move.setBaseValue(0.16);

        var velocity = player.getVelocity();
        if (glide && !fly && !player.isOnGround() && velocity.y < -0.1) {
            player.setVelocity(velocity.x, -0.1, velocity.z);
        }

        boolean jumping = client.currentScreen == null && client.options.jumpKey.isPressed();
        if (airJump && jumping && !jumpHeld && !player.isOnGround()) player.jump();
        jumpHeld = jumping;

        var inventory = player.getInventory();
        boolean eatingNow = false;
        if (autoEat && client.currentScreen == null && player.getHungerManager().getFoodLevel() <= 14) {
            for (int slot = 0; slot < 9; slot++) {
                var stack = inventory.getStack(slot);
                if (stack.contains(DataComponentTypes.FOOD) && !stack.isOf(Items.ROTTEN_FLESH)
                        && !stack.isOf(Items.SPIDER_EYE) && !stack.isOf(Items.PUFFERFISH)
                        && !stack.isOf(Items.CHORUS_FRUIT) && !stack.isOf(Items.POISONOUS_POTATO)) {
                    inventory.setSelectedSlot(slot);
                    eatingNow = true;
                    break;
                }
            }
        }
        if (eatingNow) client.options.useKey.setPressed(true);
        else if (eating) client.options.useKey.setPressed(false);
        eating = eatingNow;

        if (autoTool && !eating && client.options.attackKey.isPressed()
                && client.crosshairTarget instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK) {
            var state = client.world.getBlockState(hit.getBlockPos());
            int best = inventory.getSelectedSlot();
            for (int slot = 0; slot < 9; slot++) {
                if (inventory.getStack(slot).getMiningSpeedMultiplier(state)
                        > inventory.getStack(best).getMiningSpeedMultiplier(state)) best = slot;
            }
            inventory.setSelectedSlot(best);
        }
    }

    private void pearlCatch(MinecraftClient client, ClientPlayerEntity player) {
        if (pearlRequested) {
            pearlRequested = false;
            if (pearlTimer > 0) return;
            int pearl = -1, charge = -1;
            for (int slot = 0; slot < 9; slot++) {
                if (player.getInventory().getStack(slot).isOf(Items.ENDER_PEARL)) pearl = slot;
                if (player.getInventory().getStack(slot).isOf(Items.WIND_CHARGE)) charge = slot;
            }
            if (pearl < 0 || charge < 0) {
                player.sendMessage(Text.literal("Need pearls and wind charges in hotbar"), true);
                return;
            }
            oldSlot = player.getInventory().getSelectedSlot();
            player.getInventory().setSelectedSlot(pearl);
            client.interactionManager.interactItem(player, Hand.MAIN_HAND);
            pearlTimer = 4;
        }
        if (pearlTimer > 0 && --pearlTimer == 0) {
            for (int slot = 0; slot < 9; slot++) {
                if (player.getInventory().getStack(slot).isOf(Items.WIND_CHARGE)) {
                    player.getInventory().setSelectedSlot(slot);
                    client.interactionManager.interactItem(player, Hand.MAIN_HAND);
                    break;
                }
            }
            player.getInventory().setSelectedSlot(oldSlot);
        }
    }

    private void hunt(MinecraftClient client, ClientPlayerEntity player) {
        HostileEntity best = null;
        double bestDist = 24 * 24;
        if (hunter && client.currentScreen == null && player.isAlive()) {
            for (Entity e : client.world.getEntities()) {
                if (e instanceof HostileEntity mob && mob.isAlive()
                        && player.squaredDistanceTo(mob) < bestDist && player.canSee(mob)) {
                    best = mob;
                    bestDist = player.squaredDistanceTo(mob);
                }
            }
        }

        boolean walk = best != null && bestDist > 6;
        if (walk) client.options.forwardKey.setPressed(true);
        else if (walking) client.options.forwardKey.setPressed(false);
        walking = walk;
        if (best == null) return;

        double dx = best.getX() - player.getX();
        double dz = best.getZ() - player.getZ();
        double dy = best.getEyeY() - player.getEyeY();
        player.setYaw((float) Math.toDegrees(Math.atan2(dz, dx)) - 90);
        player.setPitch((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));

        if (walk && player.horizontalCollision && player.isOnGround()) player.jump();
        if (bestDist < 9 && player.getAttackCooldownProgress(0) >= 1) {
            client.interactionManager.attackEntity(player, best);
            player.swingHand(Hand.MAIN_HAND);
        }
    }

    private static final String[] NAMES = {"Fly", "Fullbright", "AutoSprint", "NoFall",
            "MobAura", "Step", "HighJump", "AutoRespawn", "Hunter", "Spider", "TriggerBot", "AutoMace",
            "AutoEat", "AutoTool", "AutoWalk",
            "AutoMine", "AutoBuild", "FastPlace",
            "Speed", "Glide", "AirJump"};

    private boolean isOn(int i) {
        return new boolean[] {fly, bright, sprint, noFall, aura, step, jump, respawn, hunter, spider, trigger, autoMace, autoEat, autoTool, autoWalk, autoMine, autoBuild, fastPlace, speedBoost, glide, airJump}[i];
    }

    private void toggle(ClientPlayerEntity player, int i) {
        switch (i) {
            case 0 -> {
                fly = !fly;
                if (!fly && !player.isCreative() && !player.isSpectator()) {
                    player.getAbilities().allowFlying = false;
                    player.getAbilities().flying = false;
                }
            }
            case 1 -> {
                bright = !bright;
                if (!bright) player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            }
            case 2 -> sprint = !sprint;
            case 3 -> noFall = !noFall;
            case 4 -> aura = !aura;
            case 5 -> {
                step = !step;
                var height = player.getAttributeInstance(EntityAttributes.STEP_HEIGHT);
                if (!step && height != null) height.setBaseValue(0.6);
            }
            case 6 -> {
                jump = !jump;
                if (!jump) player.removeStatusEffect(StatusEffects.JUMP_BOOST);
            }
            case 7 -> respawn = !respawn;
            case 8 -> hunter = !hunter;
            case 9 -> spider = !spider;
            case 10 -> trigger = !trigger;
            case 11 -> autoMace = !autoMace;
            case 12 -> autoEat = !autoEat;
            case 15 -> {
                autoMine = !autoMine;
                if (!autoMine) MinecraftClient.getInstance().options.attackKey.setPressed(false);
            }
            case 16 -> autoBuild = !autoBuild;
            case 17 -> fastPlace = !fastPlace;
            case 18 -> {
                speedBoost = !speedBoost;
                var move = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
                if (!speedBoost && move != null) move.setBaseValue(0.1);
            }
            case 19 -> glide = !glide;
            case 20 -> airJump = !airJump;
            case 13 -> autoTool = !autoTool;
            case 14 -> {
                autoWalk = !autoWalk;
                if (!autoWalk) MinecraftClient.getInstance().options.forwardKey.setPressed(false);
            }
        }
        notify(player, NAMES[i], isOn(i));
    }

    private class Lock extends Screen {
        Lock() {
            super(Text.literal("Jarvis"));
        }

        @Override
        protected void init() {
            var field = new TextFieldWidget(textRenderer, width / 2 - 100, height / 2 - 24, 200, 20,
                    Text.literal("Password"));
            boolean firstTime = !Files.exists(PASSWORD_FILE);
            addDrawableChild(field);
            setInitialFocus(field);
            String title = firstTime ? "Create password" : "Unlock Jarvis";
            addDrawableChild(ButtonWidget.builder(Text.literal(title), button -> {
                try {
                    String typed = field.getText();
                    if (firstTime) {
                        if (typed.isBlank()) return;
                        Files.writeString(PASSWORD_FILE, hash(typed));
                    } else if (!Files.readString(PASSWORD_FILE).equals(hash(typed))) {
                        button.setMessage(Text.literal("Wrong password, try again"));
                        return;
                    }
                    unlocked = true;
                    client.setScreen(new Menu());
                } catch (IOException e) {
                    button.setMessage(Text.literal("Could not access password file"));
                }
            }).dimensions(width / 2 - 100, height / 2 + 4, 200, 20).build());
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }

    private class Menu extends Screen {
        Menu() {
            super(Text.literal("Jarvis"));
        }

        private static final String[] CATEGORIES = {"Combat", "Movement", "Player", "Render", "More"};
        private static final int[][] MODS = {{4, 8, 10, 11}, {0, 2, 3, 5, 6, 9, 14}, {7, 12, 13, 15, 16, 17}, {1}, {18, 19, 20}};

        private int columnWidth() {
            return Math.min(100, (width - 10) / 5);
        }

        @Override
        protected void init() {
            addExtras();
            int w = columnWidth();
            for (int c = 0; c < MODS.length; c++) {
                for (int row = 0; row < MODS[c].length; row++) {
                    int index = MODS[c][row];
                    addDrawableChild(ButtonWidget.builder(label(index), button -> {
                        toggle(client.player, index);
                        button.setMessage(label(index));
                    }).dimensions(5 + c * w, 46 + row * 20, w - 4, 18).build());
                }
            }
        }

        private void addExtras() {
            addDrawableChild(ButtonWidget.builder(Text.literal("Fly speed: " + speed), button -> {
                speed = speed % 10 + 1;
                button.setMessage(Text.literal("Fly speed: " + speed));
            }).dimensions(width / 2 - 105, height - 28, 100, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Pearl catch"), button -> {
                pearlRequested = true;
                client.setScreen(null);
            }).dimensions(width / 2 + 5, height - 28, 100, 20).build());
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            super.render(context, mouseX, mouseY, delta);
            int w = columnWidth();
            for (int c = 0; c < CATEGORIES.length; c++) {
                context.fill(5 + c * w, 28, 1 + (c + 1) * w, 43, 0xFF7B3FE4);
                context.drawCenteredTextWithShadow(textRenderer, CATEGORIES[c],
                        3 + c * w + w / 2, 32, 0xFFFFFFFF);
            }
        }

        private Text label(int i) {
            return Text.literal((isOn(i) ? "§a" : "§7") + NAMES[i]);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }

    private void notify(ClientPlayerEntity player, String name, boolean on) {
        player.sendMessage(Text.literal(name + (on ? ": ON" : ": OFF")), true);
    }
}
