package net.ena.gametest;

import net.ena.config.EnaConfig;
import net.ena.effect.ManagedFireResistance;
import net.ena.recipe.WolfArmorPlatingRecipe;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class WolfLavaTests {
    @GameTest
    public void vanillaDyeAndScuteRepairKeepPlating(GameTestHelper helper) {
        var level = helper.getLevel();
        var armor = new ItemStack(Items.WOLF_ARMOR);
        armor.setDamageValue(20);
        var dyedBeforePlating = craft(helper, armor, new ItemStack(Items.DYE.blue()));
        var plated = plate(helper, dyedBeforePlating);
        helper.assertValueEqual(plated.get(DataComponents.DYED_COLOR),
                dyedBeforePlating.get(DataComponents.DYED_COLOR), "Color before plating");

        var dyedAfterPlating = craft(helper, plated, new ItemStack(Items.DYE.red()));
        helper.assertTrue(WolfArmorPlatingRecipe.isPlated(dyedAfterPlating), "Dyeing must retain the plating marker");
        helper.assertTrue(!plated.get(DataComponents.DYED_COLOR).equals(dyedAfterPlating.get(DataComponents.DYED_COLOR)),
                "The dye recipe must change the color");
        helper.assertValueEqual(dyedAfterPlating.get(DataComponents.LORE), plated.get(DataComponents.LORE), "Plating lore");
        helper.assertValueEqual(dyedAfterPlating.get(DataComponents.DAMAGE_RESISTANT),
                plated.get(DataComponents.DAMAGE_RESISTANT), "Drop fire protection");
        helper.assertValueEqual(dyedAfterPlating.getDamageValue(), 20, "Durability after dyeing");
        var colorBeforeRepair = dyedAfterPlating.get(DataComponents.DYED_COLOR);
        var player = helper.makeMockServerPlayerInLevel();
        var wolf = helper.spawn(EntityTypes.WOLF, new Vec3(0.5, 1, 0.5));
        wolf.tame(player);
        wolf.setInSittingPose(true);
        wolf.setItemSlot(EquipmentSlot.BODY, dyedAfterPlating);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ARMADILLO_SCUTE));
        wolf.mobInteract(player, InteractionHand.MAIN_HAND);
        var repaired = wolf.getItemBySlot(EquipmentSlot.BODY);
        helper.assertTrue(repaired.getDamageValue() < 20, "Armadillo scute must repair the armor");
        helper.assertTrue(WolfArmorPlatingRecipe.isPlated(repaired), "Scute repair must retain plating");
        helper.assertValueEqual(repaired.get(DataComponents.DYED_COLOR),
                colorBeforeRepair, "Dye after scute repair");
        helper.assertValueEqual(repaired.get(DataComponents.DAMAGE_RESISTANT),
                plated.get(DataComponents.DAMAGE_RESISTANT), "Drop fire protection after repair");
        helper.succeed();
    }

    @GameTest
    public void craftingGridRepairTransfersOnlyPlating(GameTestHelper helper) {
        var armor = new ItemStack(Items.WOLF_ARMOR);
        armor.setDamageValue(20);
        var plated = plate(helper, craft(helper, armor, new ItemStack(Items.DYE.blue())));
        plated.set(DataComponents.CUSTOM_NAME, Component.literal("Scout"));
        var plain = craft(helper, armor, armor.copy());
        helper.assertFalse(WolfArmorPlatingRecipe.isPlated(plain), "Two plain pieces must not gain plating");
        helper.assertTrue(plain.get(DataComponents.DAMAGE_RESISTANT) == null, "Plain repair must not gain fire protection");
        for (var combined : List.of(craft(helper, plated, armor), craft(helper, armor, plated),
                craft(helper, plated, plated.copy()))) {
            helper.assertTrue(combined.is(Items.WOLF_ARMOR), "Expected repaired wolf armor");
            helper.assertTrue(WolfArmorPlatingRecipe.isPlated(combined), "Either input can supply the plating");
            helper.assertValueEqual(combined.get(DataComponents.LORE), plated.get(DataComponents.LORE), "Exactly one plating tooltip");
            helper.assertValueEqual(combined.get(DataComponents.DAMAGE_RESISTANT),
                    plated.get(DataComponents.DAMAGE_RESISTANT), "Drop fire protection");
            helper.assertValueEqual(combined.getDamageValue(), plain.getDamageValue(), "Vanilla repair durability");
            helper.assertTrue(combined.get(DataComponents.DYED_COLOR) == null, "Repair still removes dye");
            helper.assertTrue(combined.get(DataComponents.CUSTOM_NAME) == null, "Repair still removes custom names");
        }
        helper.assertFalse(WolfArmorPlatingRecipe.isPlated(armor), "Repair must not modify the plain input");
        helper.succeed();
    }

    private static ItemStack craft(GameTestHelper helper, ItemStack first, ItemStack second) {
        var level = helper.getLevel();
        var input = CraftingInput.of(2, 1, List.of(first, second));
        var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow(() -> helper.assertionException("Vanilla crafting recipe did not match"));
        return recipe.value().assemble(input);
    }

    @GameTest
    public void smithingPreservesArmorAndMakesDropsFireproof(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = new ItemStack(Items.WOLF_ARMOR);
        base.setDamageValue(7);
        base.set(DataComponents.CUSTOM_NAME, Component.literal("Scout"));
        base.set(DataComponents.DYED_COLOR, new DyedItemColor(0xAA4400));
        base.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Existing lore"))));
        CustomData.update(DataComponents.CUSTOM_DATA, base, tag -> tag.putBoolean("othermod:flag", true));
        var player = helper.makeMockServerPlayerInLevel();
        var menu = new SmithingMenu(1, player.getInventory());
        menu.getSlot(1).set(base.copy());
        menu.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT, 2));
        ItemStack output = menu.getSlot(3).getItem().copy();
        helper.assertTrue(WolfArmorPlatingRecipe.isPlated(output), "Smithing table must offer plating without a template");
        menu.getSlot(3).onTake(player, output);
        helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "Smithing must consume one base armor");
        helper.assertValueEqual(menu.getSlot(2).getItem().getCount(), 1, "Remaining ingots");
        helper.assertTrue(output.is(Items.WOLF_ARMOR) && output.getCount() == 1, "Expected one wearable wolf armor");
        helper.assertTrue(output.getDamageValue() == 7, "Smithing must preserve damage");
        helper.assertValueEqual(output.get(DataComponents.CUSTOM_NAME), base.get(DataComponents.CUSTOM_NAME), "Custom name");
        helper.assertValueEqual(output.get(DataComponents.DYED_COLOR), base.get(DataComponents.DYED_COLOR), "Dye");
        helper.assertTrue(output.get(DataComponents.CUSTOM_DATA).copyTag().getBooleanOr("othermod:flag", false), "Keep foreign custom data");
        var lore = output.get(DataComponents.LORE).lines();
        helper.assertValueEqual(lore.getFirst().getString(), "Existing lore", "Original lore");
        helper.assertValueEqual(lore.getLast().getString(), "Netherite Plated", "Plating lore");
        helper.assertValueEqual(lore.getLast().getStyle().getColor(), net.minecraft.network.chat.TextColor.fromLegacyFormat(ChatFormatting.RED), "Plating color");
        helper.assertTrue(!WolfArmorPlatingRecipe.isPlated(base), "Input must remain unchanged");
        var platedInput = new SmithingRecipeInput(ItemStack.EMPTY, output, new ItemStack(Items.NETHERITE_INGOT));
        helper.assertTrue(level.recipeAccess().getRecipeFor(RecipeType.SMITHING, platedInput, level).isEmpty(), "Reject duplicate plating");
        var wrongInput = new SmithingRecipeInput(ItemStack.EMPTY, base, new ItemStack(Items.IRON_INGOT));
        helper.assertTrue(level.recipeAccess().getRecipeFor(RecipeType.SMITHING, wrongInput, level).isEmpty(), "Reject iron");
        var position = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        var drop = new ItemEntity(level, position.x, position.y, position.z, output);
        helper.assertFalse(drop.hurtServer(level, drop.damageSources().inFire(), 10), "Dropped plated armor must resist fire");
        helper.assertFalse(drop.hurtServer(level, drop.damageSources().lava(), 10), "Dropped plated armor must resist lava");
        helper.assertTrue(drop.isAlive(), "Dropped plated armor must survive");
        helper.succeed();
    }

    private static ItemStack plate(GameTestHelper helper, ItemStack base) {
        var level = helper.getLevel();
        var input = new SmithingRecipeInput(ItemStack.EMPTY, base, new ItemStack(Items.NETHERITE_INGOT));
        var recipe = level.recipeAccess().getRecipeFor(RecipeType.SMITHING, input, level)
                .orElseThrow(() -> helper.assertionException("Wolf armor smithing recipe did not match"));
        return recipe.value().assemble(input);
    }

    @GameTest(structure = "ena_lava_tests:pool", maxTicks = 160)
    public void onlyTamedArmoredWolvesAreProtected(GameTestHelper helper) {
        HorseLavaTests.pool(helper, true);
        var dog = helper.spawn(EntityTypes.WOLF, new Vec3(8, 9, 8));
        var wild = helper.spawn(EntityTypes.WOLF, new Vec3(4, 9, 4));
        var unarmored = helper.spawn(EntityTypes.WOLF, new Vec3(12, 9, 12));
        var armor = plate(helper, new ItemStack(Items.WOLF_ARMOR));
        // Keep the default-off control dry until protection is enabled.
        for (int x = 7; x <= 9; x++) {
            for (int z = 7; z <= 9; z++) {
                helper.setBlock(x, 8, z, net.minecraft.world.level.block.Blocks.STONE);
            }
        }
        dog.setTame(true, true);
        unarmored.setTame(true, true);
        dog.setItemSlot(EquipmentSlot.BODY, armor);
        wild.setItemSlot(EquipmentSlot.BODY, armor.copy());
        unarmored.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.WOLF_ARMOR));
        dog.getGoalSelector().removeAllGoals(goal -> !(goal instanceof FloatGoal));
        float originalMalus = dog.getPathfindingMalus(PathType.LAVA);
        var level = helper.getLevel();
        helper.runAtTickTime(5, () -> {
            helper.assertFalse(EnaConfig.get().wolfFireProtection, "Wolf protection must default off");
            helper.assertFalse(dog.hasEffect(MobEffects.FIRE_RESISTANCE), "Default must not grant protection");
            EnaConfig.get().wolfFireProtection = true;
            dog.setOrderedToSit(true);
            helper.assertFalse(dog.hurtServer(level, dog.damageSources().inFire(), 4), "Fire protection must apply immediately");
            helper.assertTrue(dog.isOrderedToSit(), "Fire must not cancel a protected dog's sit order");
            dog.setOrderedToSit(false);
        });
        helper.runAtTickTime(8, () -> {
            helper.assertTrue(ManagedFireResistance.isOwned(dog.getEffect(MobEffects.FIRE_RESISTANCE)), "Tamed armored wolf needs protection");
            helper.assertFalse(wild.hasEffect(MobEffects.FIRE_RESISTANCE), "Wild wolf must remain unprotected");
            helper.assertFalse(unarmored.hasEffect(MobEffects.FIRE_RESISTANCE), "Plain wolf armor must not grant protection");
            helper.assertFalse(dog.hurtServer(level, dog.damageSources().inFire(), 4), "Fire must not damage protected dog");
            Vec3 submerged = helper.absoluteVec(new Vec3(11, 3, 8));
            dog.snapTo(submerged.x, submerged.y, submerged.z, 0, 0);
        });
        helper.runAtTickTime(115, () -> {
            helper.assertTrue(dog.getY() > helper.absoluteVec(new Vec3(8, 8, 8)).y, "Dog must rise from deep lava");
            helper.assertTrue(dog.getHealth() == dog.getMaxHealth(), "Lava must not hurt protected dog");
            helper.assertTrue(armor.getDamageValue() == 0, "Lava and fire must not damage wolf armor");
            var target = dog.blockPosition().east(3);
            var route = new Path(List.of(new Node(target.getX(), target.getY(), target.getZ())), target, true);
            helper.assertTrue(dog.getNavigation().moveTo(route, 1), "Test must install an active route before armor removal");
            dog.setItemSlot(EquipmentSlot.BODY, ItemStack.EMPTY);
        });
        helper.runAtTickTime(117, () -> {
            helper.assertFalse(dog.hasEffect(MobEffects.FIRE_RESISTANCE), "Armor removal must clear ENA protection");
            helper.assertTrue(dog.getPathfindingMalus(PathType.LAVA) == originalMalus, "Armor removal must restore path cost");
            helper.assertTrue(dog.getNavigation().getPath() == null, "Armor removal must discard the cached route");
            dog.setItemSlot(EquipmentSlot.BODY, armor);
        });
        helper.runAtTickTime(119, () -> {
            EnaConfig.get().wolfFireProtection = false;
            dog.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200));
        });
        helper.runAtTickTime(121, () -> {
            helper.assertTrue(dog.hasEffect(MobEffects.FIRE_RESISTANCE), "Disabling ENA must preserve potion protection");
            helper.assertTrue(dog.getPathfindingMalus(PathType.LAVA) == originalMalus, "Disabling ENA must restore path cost");
            dog.removeEffect(MobEffects.FIRE_RESISTANCE);
            EnaConfig.get().wolfFireProtection = true;
        });
        helper.runAtTickTime(124, () -> {
            helper.assertTrue(ManagedFireResistance.isOwned(dog.getEffect(MobEffects.FIRE_RESISTANCE)), "Test must restore protection before unloading");
            dog.discard();
            helper.assertFalse(dog.hasEffect(MobEffects.FIRE_RESISTANCE), "Entity unload must clear the owned effect");
            helper.assertTrue(dog.getPathfindingMalus(PathType.LAVA) == originalMalus, "Entity unload must restore path cost");
            EnaConfig.get().wolfFireProtection = false;
            helper.succeed();
        });
    }
}
