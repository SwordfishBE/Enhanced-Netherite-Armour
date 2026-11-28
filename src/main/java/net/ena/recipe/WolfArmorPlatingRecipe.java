package net.ena.recipe;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.SimpleSmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class WolfArmorPlatingRecipe extends SimpleSmithingRecipe {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("enhancednetheritearmour", "netherite_plated_wolf_armor");
    private static final String PLATED = "enhancednetheritearmour:netherite_plated";
    private static final Component PLATING_LORE = Component.literal("Netherite Plated")
            .withStyle(style -> style.withColor(ChatFormatting.RED).withItalic(false));
    private static final CompoundTag PLATING_MARKER = new CompoundTag();
    private static final int MAX_LORE_LINES = 256;
    static {
        PLATING_MARKER.putBoolean(PLATED, true);
    }
    private static final RecipeSerializer<WolfArmorPlatingRecipe> SERIALIZER = new RecipeSerializer<>(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
                    ItemStackTemplate.CODEC.fieldOf("result").forGetter(recipe -> recipe.result)
            ).apply(instance, WolfArmorPlatingRecipe::new)),
            StreamCodec.composite(CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
                    ItemStackTemplate.STREAM_CODEC, recipe -> recipe.result, WolfArmorPlatingRecipe::new));

    private final ItemStackTemplate result;
    private final SmithingTransformRecipe transform;

    private WolfArmorPlatingRecipe(CommonInfo info, ItemStackTemplate result) {
        super(info);
        this.transform = new SmithingTransformRecipe(info, Optional.empty(), Ingredient.of(Items.WOLF_ARMOR),
                Optional.of(Ingredient.of(Items.NETHERITE_INGOT)), result);
        this.result = result;
    }

    public static void register() {
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, ID, SERIALIZER);
    }

    public static boolean isPlated(ItemStack stack) {
        return stack.is(Items.WOLF_ARMOR)
                && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).matchedBy(PLATING_MARKER);
    }

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        return input.template().isEmpty() && input.base().is(Items.WOLF_ARMOR)
                && input.addition().is(Items.NETHERITE_INGOT) && !isPlated(input.base())
                && lore(input.base().get(DataComponents.LORE)).size()
                   + lore(result.get(DataComponents.LORE)).size() <= MAX_LORE_LINES;
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input) {
        ItemStack output = transform.assemble(input);
        var lines = new ArrayList<>(lore(input.base().get(DataComponents.LORE)));
        lines.addAll(lore(result.get(DataComponents.LORE)));
        output.set(DataComponents.LORE, new ItemLore(lines));
        output.set(DataComponents.CUSTOM_DATA, input.base().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .update(tag -> tag.putBoolean(PLATED, true)));
        return output;
    }

    public static void preservePlatingOnRepair(ItemStack output, List<ItemStack> inputs) {
        if (!output.is(Items.WOLF_ARMOR)) {
            return;
        }
        for (ItemStack input : inputs) {
            var resistance = input.get(DataComponents.DAMAGE_RESISTANT);
            if (resistance != null && isPlated(input)) {
                output.set(DataComponents.DAMAGE_RESISTANT, resistance);
                if (!isPlated(output)) {
                    addPlating(output);
                }
                return;
            }
        }
    }

    private static void addPlating(ItemStack stack) {
        var lines = new ArrayList<>(lore(stack.get(DataComponents.LORE)));
        if (lines.size() < MAX_LORE_LINES && !lines.contains(PLATING_LORE)) {
            lines.add(PLATING_LORE);
            stack.set(DataComponents.LORE, new ItemLore(lines));
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(PLATED, true));
    }

    private static List<Component> lore(ItemLore lore) {
        return lore == null ? List.of() : lore.lines();
    }

    @Override
    public Optional<Ingredient> templateIngredient() {
        return transform.templateIngredient();
    }

    @Override
    public Ingredient baseIngredient() {
        return transform.baseIngredient();
    }

    @Override
    public Optional<Ingredient> additionIngredient() {
        return transform.additionIngredient();
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return transform.placementInfo();
    }

    @Override
    public List<RecipeDisplay> display() {
        return transform.display();
    }

    @Override
    public RecipeSerializer<WolfArmorPlatingRecipe> getSerializer() {
        return SERIALIZER;
    }
}
