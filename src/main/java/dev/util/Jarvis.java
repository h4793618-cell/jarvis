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
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.world.LightType;
import net.minecraft.client.gui.Click;
import net.minecraft.item.Item;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.Registries;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.math.BlockPos;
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
    private boolean autoFarm;
    private final java.util.List<BlockPos> waypoints = new java.util.ArrayList<>();
    private final java.util.Deque<BlockPos> shelter = new java.util.ArrayDeque<>();
    private static final Path BINDS_FILE =
            FabricLoader.getInstance().getConfigDir().resolve("jarvis-binds.txt");
    private final int[] binds = savedBinds();
    private final boolean[] bindHeld = new boolean[64];
    private int listening = -1;
    private static final String[] COLOR_NAMES = {"Blue", "Purple", "Red", "Pink", "Green", "Orange"};
    private static final int[] COLORS = {0xFF3FC8E4, 0xFF9B5DE5, 0xFFE5484D, 0xFFFF5FA2, 0xFF46C46E, 0xFFF59E42};
    private static final Path COLOR_FILE =
            FabricLoader.getInstance().getConfigDir().resolve("jarvis-color.txt");
    private int color = savedColor();

    private static int savedColor() {
        try {
            if (Files.exists(COLOR_FILE)) {
                return Math.clamp(Integer.parseInt(Files.readString(COLOR_FILE).trim()), 0, COLORS.length - 1);
            }
        } catch (IOException | NumberFormatException e) {
            System.err.println("Jarvis could not load the color: " + e.getMessage());
        }
        return 0;
    }

    private int accent() {
        return COLORS[color];
    }
    private int slotNumber = 1;
    private boolean autoWeapon, autoShield, autoCrit, bowAim, shielding;
    private boolean autoTotem, autoXp, refill;
    private Item lastHeld = Items.AIR;
    private int lastSlot = -1;
    private boolean autoFish, autoTorch, autoArmor, autoJump, info, alerts, loaded, recast;
    private int fishWait;
    private static final Path SETTINGS_FILE =
            FabricLoader.getInstance().getConfigDir().resolve("jarvis-settings.txt");
    public static boolean safeWalk, zoom;
    private boolean coords;
    private String deathSpot = "none yet";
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
                    airJump ? "AirJump" : null,
                    Cam.freecam ? "Freecam" : null,
                    Cam.freelook ? "Freelook" : null,
                    safeWalk ? "SafeWalk" : null,
                    zoom ? "Zoom" : null,
                    coords && MinecraftClient.getInstance().player != null
                            ? "XYZ " + spot(MinecraftClient.getInstance().player) : null,
                    coords ? "Last death: " + deathSpot : null,
                    info ? "FPS " + MinecraftClient.getInstance().getCurrentFps() + "  "
                            + java.time.LocalTime.now().withNano(0) : null,
                    alerts ? warning(MinecraftClient.getInstance().player) : null,
                    spotLine(0), spotLine(1), spotLine(2), spotLine(3), spotLine(4)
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
        if (player == null) {
            Cam.freecam = Cam.freelook = false;
            return;
        }

        while (menuKey.wasPressed()) client.setScreen(unlocked ? new Menu() : new Lock());

        var stepHeight = player.getAttributeInstance(EntityAttributes.STEP_HEIGHT);
        if (stepHeight != null && step) stepHeight.setBaseValue(1.0);
        if (jump) player.addStatusEffect(
                new StatusEffectInstance(StatusEffects.JUMP_BOOST, 20, 3, false, false));
        if (player.isDead()) deathSpot = spot(player);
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
        if (unlocked && !loaded) load(player);
        extras(client, player);
        inventoryHelpers(client, player);
        mobCombat(client, player);
        extraTools(client, player);
        moveCamera(client);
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
        if (trigger && player.getAttackCooldownProgress(0) >= 1
                && (!autoCrit || (!player.isOnGround() && player.getVelocity().y < 0))) {
            if (autoCrit) player.setSprinting(false);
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

    private static String spot(ClientPlayerEntity player) {
        var pos = player.getBlockPos();
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("jarvis-config-" + slotNumber + ".txt");
    }

    private void save() {
        saveTo(SETTINGS_FILE);
    }

    private boolean saveTo(Path file) {
        StringBuilder data = new StringBuilder().append(speed);
        for (int i = 0; i < NAMES.length; i++) {
            if (isOn(i) && i != 21 && i != 22) data.append(',').append(i);
        }
        try {
            Files.writeString(file, data);
            return true;
        } catch (IOException e) {
            System.err.println("Jarvis could not save settings: " + e.getMessage());
            return false;
        }
    }

    private void load(ClientPlayerEntity player) {
        loaded = true;
        loadFrom(player, SETTINGS_FILE);
    }

    private boolean loadFrom(ClientPlayerEntity player, Path file) {
        if (!Files.exists(file)) return false;
        try {
            String[] parts = Files.readString(file).trim().split(",");
            var wanted = new java.util.HashSet<Integer>();
            for (int n = 1; n < parts.length; n++) wanted.add(Integer.parseInt(parts[n]));
            speed = Math.clamp(Integer.parseInt(parts[0]), 1, 10);
            for (int i = 0; i < NAMES.length; i++) {
                if (i != 21 && i != 22 && isOn(i) != wanted.contains(i)) toggle(player, i);
            }
            save();
            return true;
        } catch (IOException | NumberFormatException e) {
            System.err.println("Jarvis could not load settings: " + e.getMessage());
            return false;
        }
    }

    private String warning(ClientPlayerEntity player) {
        if (player == null) return null;
        if (player.getHealth() <= 6) return "LOW HEALTH";
        var held = player.getMainHandStack();
        if (held.isDamageable() && held.getMaxDamage() - held.getDamage() <= 10) return "TOOL ALMOST BROKEN";
        return null;
    }

    private void extras(MinecraftClient client, ClientPlayerEntity player) {
        if (client.currentScreen != null) return;
        var inventory = player.getInventory();

        if (fishWait > 0) fishWait--;
        if (autoFish && fishWait == 0 && player.getMainHandStack().isOf(Items.FISHING_ROD)) {
            var hook = player.fishHook;
            if (recast) {
                client.interactionManager.interactItem(player, Hand.MAIN_HAND);
                recast = false;
                fishWait = 40;
            } else if (hook != null && hook.isTouchingWater() && hook.getVelocity().y < -0.15) {
                client.interactionManager.interactItem(player, Hand.MAIN_HAND);
                recast = true;
                fishWait = 15;
            }
        }
        if (!autoFish) recast = false;

        var feet = player.getBlockPos();
        if (autoTorch && player.isOnGround() && player.age % 10 == 0
                && client.world.getBlockState(feet).isAir()
                && client.world.getLightLevel(LightType.BLOCK, feet) < 1) {
            for (int slot = 0; slot < 9; slot++) {
                if (!inventory.getStack(slot).isOf(Items.TORCH)) continue;
                int old = inventory.getSelectedSlot();
                inventory.setSelectedSlot(slot);
                var floor = feet.down();
                client.interactionManager.interactBlock(player, Hand.MAIN_HAND, new BlockHitResult(
                        Vec3d.ofCenter(floor).add(0, 0.5, 0), Direction.UP, floor, false));
                inventory.setSelectedSlot(old);
                break;
            }
        }

        if (autoArmor && player.age % 10 == 5) {
            for (int slot = 0; slot < 9; slot++) {
                var equippable = inventory.getStack(slot).get(DataComponentTypes.EQUIPPABLE);
                if (equippable == null || equippable.slot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR
                        || !player.getEquippedStack(equippable.slot()).isEmpty()) continue;
                int old = inventory.getSelectedSlot();
                inventory.setSelectedSlot(slot);
                client.interactionManager.interactItem(player, Hand.MAIN_HAND);
                inventory.setSelectedSlot(old);
                break;
            }
        }
    }

    private void inventoryHelpers(MinecraftClient client, ClientPlayerEntity player) {
        if (client.currentScreen != null) {
            lastSlot = -1;
            return;
        }
        var inventory = player.getInventory();
        int sync = player.playerScreenHandler.syncId;

        if (autoTotem && player.age % 5 == 0 && player.getOffHandStack().isEmpty()) {
            for (int i = 0; i < 36; i++) {
                if (!inventory.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) continue;
                // button 40 swaps with the off hand
                client.interactionManager.clickSlot(sync, i < 9 ? 36 + i : i, 40, SlotActionType.SWAP, player);
                break;
            }
        }

        if (autoXp && player.age % 2 == 0 && player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE)) {
            client.interactionManager.interactItem(player, Hand.MAIN_HAND);
        }

        int selected = inventory.getSelectedSlot();
        if (refill && selected == lastSlot && lastHeld != Items.AIR && inventory.getStack(selected).isEmpty()) {
            for (int i = 9; i < 36; i++) {
                if (!inventory.getStack(i).isOf(lastHeld)) continue;
                client.interactionManager.clickSlot(sync, i, selected, SlotActionType.SWAP, player);
                break;
            }
        }
        lastSlot = selected;
        lastHeld = inventory.getStack(selected).getItem();
    }

    private void mobCombat(MinecraftClient client, ClientPlayerEntity player) {
        if (client.currentScreen != null) return;
        var inventory = player.getInventory();
        boolean aimingAtMob = client.targetedEntity instanceof HostileEntity;
        boolean attacking = aimingAtMob && (trigger || client.options.attackKey.isPressed());

        if (autoWeapon && attacking && !player.getMainHandStack().isOf(Items.MACE)) {
            int best = -1;
            for (int slot = 0; slot < 9; slot++) {
                var stack = inventory.getStack(slot);
                if (stack.isIn(ItemTags.SWORDS)) {
                    best = slot;
                    break;
                }
                if (best < 0 && stack.isIn(ItemTags.AXES)) best = slot;
            }
            if (best >= 0) inventory.setSelectedSlot(best);
        }

        if (autoCrit && attacking && player.isOnGround()) player.jump();

        HostileEntity nearest = null;
        double distance = 40 * 40;
        for (Entity e : client.world.getEntities()) {
            if (e instanceof HostileEntity mob && mob.isAlive() && player.canSee(mob)
                    && player.squaredDistanceTo(mob) < distance) {
                nearest = mob;
                distance = player.squaredDistanceTo(mob);
            }
        }

        boolean block = autoShield && !eating && nearest != null && distance < 16
                && player.getOffHandStack().isOf(Items.SHIELD);
        if (block) client.options.useKey.setPressed(true);
        else if (shielding) client.options.useKey.setPressed(false);
        shielding = block;

        if (bowAim && nearest != null && player.isUsingItem() && player.getActiveItem().isOf(Items.BOW)) {
            double charge = player.getItemUseTime() / 20.0;
            double speedOfArrow = Math.min((charge * charge + charge * 2) / 3, 1) * 3;
            double dx = nearest.getX() - player.getX();
            double dz = nearest.getZ() - player.getZ();
            double flat = Math.sqrt(dx * dx + dz * dz);
            double dy = nearest.getBodyY(0.5) - player.getEyeY();
            double v2 = speedOfArrow * speedOfArrow;
            double gravity = 0.05;
            double root = v2 * v2 - gravity * (gravity * flat * flat + 2 * dy * v2);
            if (root >= 0 && flat > 0.5) {
                player.setYaw((float) Math.toDegrees(Math.atan2(dz, dx)) - 90);
                player.setPitch((float) -Math.toDegrees(
                        Math.atan((v2 - Math.sqrt(root)) / (gravity * flat))));
            }
        }
    }

    private static int[] savedBinds() {
        int[] saved = new int[64];
        try {
            if (Files.exists(BINDS_FILE)) {
                String[] parts = Files.readString(BINDS_FILE).trim().split(",");
                for (int i = 0; i < Math.min(parts.length, 64); i++) saved[i] = Integer.parseInt(parts[i]);
            }
        } catch (IOException | NumberFormatException e) {
            System.err.println("Jarvis could not load keybinds: " + e.getMessage());
        }
        return saved;
    }

    private void saveBinds() {
        var data = new StringBuilder();
        for (int code : binds) data.append(code).append(',');
        try {
            Files.writeString(BINDS_FILE, data);
        } catch (IOException e) {
            System.err.println("Jarvis could not save keybinds: " + e.getMessage());
        }
    }

    private String spotLine(int n) {
        var player = MinecraftClient.getInstance().player;
        if (player == null || n >= waypoints.size()) return null;
        var target = waypoints.get(n);
        double dx = target.getX() + 0.5 - player.getX();
        double dz = target.getZ() + 0.5 - player.getZ();
        double turn = Math.toDegrees(Math.atan2(dz, dx)) - 90 - player.getYaw();
        turn = ((turn % 360) + 540) % 360 - 180;
        String way = Math.abs(turn) < 45 ? "ahead" : Math.abs(turn) > 135 ? "behind"
                : turn > 0 ? "right" : "left";
        return "Spot " + (n + 1) + ": " + (int) Math.sqrt(dx * dx + dz * dz) + "m " + way
                + " (y " + target.getY() + ")";
    }

    private void extraTools(MinecraftClient client, ClientPlayerEntity player) {
        if (client.currentScreen != null) return;

        for (int i = 0; unlocked && i < NAMES.length; i++) {
            boolean down = binds[i] > 0 && InputUtil.isKeyPressed(client.getWindow(), binds[i]);
            if (down && !bindHeld[i]) toggle(player, i);
            bindHeld[i] = down;
        }

        if (!shelter.isEmpty() && player.age % 3 == 0) {
            if (player.getMainHandStack().getItem() instanceof BlockItem) {
                placeAt(client, player, shelter.poll());
            } else {
                shelter.clear();
                player.sendMessage(Text.literal("Shelter stopped: hold blocks"), true);
            }
        }

        if (!autoFarm || player.age % 4 != 0) return;
        var seed = player.getMainHandStack();
        boolean hasSeed = seed.isOf(Items.WHEAT_SEEDS) || seed.isOf(Items.CARROT)
                || seed.isOf(Items.POTATO) || seed.isOf(Items.BEETROOT_SEEDS);
        var feet = player.getBlockPos();
        for (BlockPos pos : BlockPos.iterate(feet.add(-3, -1, -3), feet.add(3, 1, 3))) {
            var state = client.world.getBlockState(pos);
            if (state.getBlock() instanceof CropBlock crop && crop.isMature(state)) {
                client.interactionManager.attackBlock(pos.toImmutable(), Direction.UP);
                player.swingHand(Hand.MAIN_HAND);
                return;
            }
            if (hasSeed && state.isOf(Blocks.FARMLAND) && client.world.getBlockState(pos.up()).isAir()) {
                var ground = pos.toImmutable();
                client.interactionManager.interactBlock(player, Hand.MAIN_HAND, new BlockHitResult(
                        Vec3d.ofCenter(ground).add(0, 0.5, 0), Direction.UP, ground, false));
                return;
            }
        }
    }

    private void placeAt(MinecraftClient client, ClientPlayerEntity player, BlockPos pos) {
        if (!client.world.getBlockState(pos).isReplaceable()) return;
        for (Direction direction : Direction.values()) {
            var neighbor = pos.offset(direction);
            if (client.world.getBlockState(neighbor).isReplaceable()) continue;
            var side = direction.getOpposite();
            var point = Vec3d.ofCenter(neighbor).add(
                    side.getOffsetX() * 0.5, side.getOffsetY() * 0.5, side.getOffsetZ() * 0.5);
            client.interactionManager.interactBlock(player, Hand.MAIN_HAND,
                    new BlockHitResult(point, side, neighbor, false));
            player.swingHand(Hand.MAIN_HAND);
            return;
        }
    }

    private void planShelter(ClientPlayerEntity player) {
        var feet = player.getBlockPos();
        shelter.clear();
        for (int y = 0; y < 2; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean wall = Math.max(Math.abs(x), Math.abs(z)) == 2;
                    boolean door = x == 0 && z == 2;
                    if (wall && !door) shelter.add(feet.add(x, y, z));
                }
            }
        }
        // roof from the outside in, so each block has a neighbour to attach to
        for (int ring = 2; ring >= 0; ring--) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == ring) shelter.add(feet.add(x, 2, z));
                }
            }
        }
    }

    // sorts the 27 main inventory slots by item name, empty slots last
    private void sortInventory(ClientPlayerEntity player) {
        var inventory = player.getInventory();
        int sync = player.playerScreenHandler.syncId;
        var clicks = MinecraftClient.getInstance().interactionManager;
        java.util.function.IntFunction<String> key = slot -> inventory.getStack(slot).isEmpty()
                ? "~" : Registries.ITEM.getId(inventory.getStack(slot).getItem()).toString();
        for (int a = 9; a < 35; a++) {
            int best = a;
            for (int b = a + 1; b < 36; b++) {
                if (key.apply(b).compareTo(key.apply(best)) < 0) best = b;
            }
            if (best == a) continue;
            // three swaps through hotbar slot 1 exchange two inventory slots
            for (int slot : new int[] {a, best, a}) {
                clicks.clickSlot(sync, slot, 0, SlotActionType.SWAP, player);
            }
        }
    }

    private void moveCamera(MinecraftClient client) {
        Cam.lastPos = Cam.pos;
        if (!Cam.freecam || client.currentScreen != null) return;
        var options = client.options;
        double forward = axis(options.forwardKey, options.backKey);
        double side = axis(options.leftKey, options.rightKey);
        double up = axis(options.jumpKey, options.sneakKey);
        double yaw = Math.toRadians(Cam.yaw);
        Cam.pos = Cam.pos.add(
                (-Math.sin(yaw) * forward + Math.cos(yaw) * side) * 0.6,
                up * 0.6,
                (Math.cos(yaw) * forward + Math.sin(yaw) * side) * 0.6);
    }

    private double axis(KeyBinding positive, KeyBinding negative) {
        return (positive.isPressed() ? 1 : 0) - (negative.isPressed() ? 1 : 0);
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
            "Speed", "Glide", "AirJump", "Freecam", "Freelook",
            "SafeWalk", "Zoom", "Coords",
            "AutoFish", "AutoTorch", "AutoArmor", "AutoJump", "Info", "Alerts",
            "AutoTotem", "AutoXP", "Refill",
            "AutoWeapon", "AutoShield", "AutoCrit", "BowAim", "AutoFarm"};

    private boolean isOn(int i) {
        return new boolean[] {fly, bright, sprint, noFall, aura, step, jump, respawn, hunter, spider, trigger, autoMace, autoEat, autoTool, autoWalk, autoMine, autoBuild, fastPlace, speedBoost, glide, airJump, Cam.freecam, Cam.freelook, safeWalk, zoom, coords, autoFish, autoTorch, autoArmor, autoJump, info, alerts, autoTotem, autoXp, refill, autoWeapon, autoShield, autoCrit, bowAim, autoFarm}[i];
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
            case 23 -> safeWalk = !safeWalk;
            case 24 -> zoom = !zoom;
            case 25 -> coords = !coords;
            case 26 -> autoFish = !autoFish;
            case 27 -> autoTorch = !autoTorch;
            case 28 -> autoArmor = !autoArmor;
            case 29 -> {
                autoJump = !autoJump;
                MinecraftClient.getInstance().options.getAutoJump().setValue(autoJump);
            }
            case 30 -> info = !info;
            case 31 -> alerts = !alerts;
            case 32 -> autoTotem = !autoTotem;
            case 33 -> autoXp = !autoXp;
            case 34 -> refill = !refill;
            case 35 -> autoWeapon = !autoWeapon;
            case 36 -> {
                autoShield = !autoShield;
                if (!autoShield && shielding) {
                    MinecraftClient.getInstance().options.useKey.setPressed(false);
                    shielding = false;
                }
            }
            case 37 -> autoCrit = !autoCrit;
            case 38 -> bowAim = !bowAim;
            case 39 -> autoFarm = !autoFarm;
            case 21, 22 -> {
                boolean on = !(i == 21 ? Cam.freecam : Cam.freelook);
                Cam.freecam = on && i == 21;
                Cam.freelook = on && i == 22;
                Cam.yaw = player.getYaw();
                Cam.pitch = player.getPitch();
                Cam.pos = Cam.lastPos = player.getEyePos();
            }
            case 13 -> autoTool = !autoTool;
            case 14 -> {
                autoWalk = !autoWalk;
                if (!autoWalk) MinecraftClient.getInstance().options.forwardKey.setPressed(false);
            }
        }
        notify(player, NAMES[i], isOn(i));
        save();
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

    private static final String[] TABS = {"Combat", "Movement", "Automation", "Visuals"};
    private static final int[][] GROUPS = {
            {4, 8, 10, 11, 32, 35, 36, 37, 38},
            {0, 2, 3, 5, 6, 9, 14, 18, 19, 20, 23, 29},
            {7, 12, 13, 15, 16, 17, 26, 27, 28, 33, 34, 39},
            {1, 21, 22, 24, 25, 30, 31}};
    private static final String[] HELP = {
            "Creative-style flying", "See in the dark", "Sprints while walking forward",
            "Blocks fall damage", "Attacks close hostile mobs", "Walk up full blocks", "Jump higher",
            "Respawns when you die", "Chases hostile mobs", "Climb walls",
            "Hits hostile mobs under your crosshair", "Mace smash on mobs while falling",
            "Eats when hungry", "Picks your fastest tool", "Keeps walking", "Holds the mine button",
            "Places blocks under you", "Places blocks every tick", "Move faster", "Fall slowly",
            "Jump in mid-air", "Fly the camera around", "Look around while walking",
            "Stops you at edges", "Zooms the view", "Shows position and last death",
            "Casts and reels for you", "Places torches in the dark", "Fills empty armor slots",
            "Jumps up blocks automatically", "Shows FPS and time", "Low health and tool warnings",
            "Moves a totem to your off hand", "Throws held XP bottles", "Refills an emptied hotbar slot",
            "Draws your sword or axe on mobs", "Raises your shield near mobs",
            "Jumps for critical hits on mobs", "Aims your bow at mobs",
            "Harvests and replants crops"};

    private int tab, scroll;
    private String query = "";

    private class Menu extends Screen {
        private int x, y, w, h;

        Menu() {
            super(Text.literal("Jarvis"));
        }

        @Override
        protected void init() {
            w = Math.min(420, width - 10);
            h = Math.min(230, height - 10);
            x = (width - w) / 2;
            y = (height - h) / 2;

            var search = new TextFieldWidget(textRenderer, x + w - 126, y + 6, 120, 16,
                    Text.literal("Search"));
            search.setText(query);
            search.setPlaceholder(Text.literal("Search..."));
            search.setChangedListener(text -> {
                query = text;
                scroll = 0;
            });
            addDrawableChild(search);
            addConfigButtons();
            addToolButtons();
            addDrawableChild(ButtonWidget.builder(Text.literal(COLOR_NAMES[color]), button -> {
                color = (color + 1) % COLORS.length;
                button.setMessage(Text.literal(COLOR_NAMES[color]));
                try {
                    Files.writeString(COLOR_FILE, String.valueOf(color));
                } catch (IOException e) {
                    System.err.println("Jarvis could not save the color: " + e.getMessage());
                }
            }).dimensions(x + 6, y + h - 22, 68, 18).build());

            addDrawableChild(ButtonWidget.builder(Text.literal("Fly speed: " + speed), button -> {
                speed = speed % 10 + 1;
                save();
                button.setMessage(Text.literal("Fly speed: " + speed));
            }).dimensions(x + 86, y + h - 22, 100, 18).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Pearl catch"), button -> {
                pearlRequested = true;
                client.setScreen(null);
            }).dimensions(x + 190, y + h - 22, 100, 18).build());
        }

        private void addConfigButtons() {
            addDrawableChild(ButtonWidget.builder(Text.literal("Config " + slotNumber), button -> {
                slotNumber = slotNumber % 3 + 1;
                button.setMessage(Text.literal("Config " + slotNumber));
            }).dimensions(x + 294, y + h - 22, 52, 18).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Save"), button -> {
                boolean ok = saveTo(configFile());
                button.setMessage(Text.literal(ok ? "Saved" : "Failed"));
            }).dimensions(x + 348, y + h - 22, 34, 18).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Load"), button -> {
                if (loadFrom(client.player, configFile())) client.setScreen(new Menu());
                else button.setMessage(Text.literal("Empty"));
            }).dimensions(x + 384, y + h - 22, 34, 18).build());
        }

        private void addTool(String label, int row, Runnable action) {
            addDrawableChild(ButtonWidget.builder(Text.literal(label), button -> action.run())
                    .dimensions(x + 6, y + 116 + row * 18, 68, 16).build());
        }

        private void addToolButtons() {
            addTool("Mark spot", 0, () -> {
                if (waypoints.size() == 5) waypoints.remove(0);
                waypoints.add(client.player.getBlockPos());
            });
            addTool("Clear spots", 1, waypoints::clear);
            addTool("Sort items", 2, () -> sortInventory(client.player));
            addTool("Shelter", 3, () -> {
                planShelter(client.player);
                client.setScreen(null);
            });
        }

        @Override
        public boolean keyPressed(KeyInput input) {
            if (listening < 0) return super.keyPressed(input);
            int code = input.key();
            boolean clear = code == GLFW.GLFW_KEY_ESCAPE || code == GLFW.GLFW_KEY_RIGHT_SHIFT;
            binds[listening] = clear ? 0 : code;
            bindHeld[listening] = !clear;
            listening = -1;
            saveBinds();
            return true;
        }

        // the search box looks through every category
        private java.util.List<Integer> shown() {
            var list = new java.util.ArrayList<Integer>();
            if (query.isBlank()) {
                for (int i : GROUPS[tab]) list.add(i);
            } else {
                for (int i = 0; i < NAMES.length; i++) {
                    if (NAMES[i].toLowerCase().contains(query.toLowerCase())) list.add(i);
                }
            }
            return list;
        }

        private int rows() {
            return (h - 56) / 24;
        }

        private int cardWidth() {
            return (w - 92) / 2;
        }

        private int[] card(int n) {
            return new int[] {x + 86 + (n % 2) * (cardWidth() + 4), y + 30 + (n / 2) * 24};
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            context.fill(x, y, x + w, y + h, 0xF0101018);
            context.fill(x, y, x + 80, y + h, 0xFF171724);
            context.fill(x, y, x + w, y + 2, accent());
            context.drawTextWithShadow(textRenderer, "JARVIS", x + 10, y + 11, accent());
            context.drawTextWithShadow(textRenderer,
                    "Hello, " + client.player.getName().getString(), x + 86, y + 11, 0xFFFFFFFF);

            for (int t = 0; t < TABS.length; t++) {
                int top = y + 32 + t * 20;
                if (t == tab) context.fill(x, top, x + 80, top + 18, 0xFF24394A);
                context.drawTextWithShadow(textRenderer, TABS[t], x + 10, top + 5,
                        t == tab ? accent() : 0xFF9999AA);
            }

            var list = shown();
            String tip = null;
            for (int n = 0; n < rows() * 2 && scroll * 2 + n < list.size(); n++) {
                int i = list.get(scroll * 2 + n);
                int[] c = card(n);
                int right = c[0] + cardWidth();
                boolean hover = mouseX >= c[0] && mouseX < right && mouseY >= c[1] && mouseY < c[1] + 22;
                context.fill(c[0], c[1], right, c[1] + 22, hover ? 0xFF2A2A3C : 0xFF1E1E2C);
                String label = listening == i ? "Press a key..." : NAMES[i];
                if (listening != i && binds[i] > 0) {
                    label += " [" + InputUtil.Type.KEYSYM.createFromCode(binds[i])
                            .getLocalizedText().getString() + "]";
                }
                context.drawTextWithShadow(textRenderer, label, c[0] + 6, c[1] + 7, 0xFFFFFFFF);
                context.fill(right - 26, c[1] + 6, right - 6, c[1] + 16,
                        isOn(i) ? accent() : 0xFF444455);
                int knob = isOn(i) ? right - 15 : right - 25;
                context.fill(knob, c[1] + 7, knob + 8, c[1] + 15, 0xFFFFFFFF);
                if (hover) tip = HELP[i];
            }

            super.render(context, mouseX, mouseY, delta);
            if (tip != null) context.drawTooltip(textRenderer, Text.literal(tip), mouseX, mouseY);
        }

        @Override
        public boolean mouseClicked(Click click, boolean doubled) {
            double mx = click.x(), my = click.y();
            for (int t = 0; t < TABS.length; t++) {
                int top = y + 32 + t * 20;
                if (mx >= x && mx < x + 80 && my >= top && my < top + 18) {
                    tab = t;
                    scroll = 0;
                    return true;
                }
            }
            var list = shown();
            for (int n = 0; n < rows() * 2 && scroll * 2 + n < list.size(); n++) {
                int[] c = card(n);
                if (mx >= c[0] && mx < c[0] + cardWidth() && my >= c[1] && my < c[1] + 22) {
                    if (click.button() == 1) listening = list.get(scroll * 2 + n);
                    else toggle(client.player, list.get(scroll * 2 + n));
                    return true;
                }
            }
            return super.mouseClicked(click, doubled);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
            int max = Math.max(0, (shown().size() + 1) / 2 - rows());
            scroll = Math.clamp(scroll - (int) Math.signum(vertical), 0, max);
            return true;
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
