package com.github.darksoulq.ner.gui;

import com.github.darksoulq.abyssallib.common.util.TextUtil;
import com.github.darksoulq.abyssallib.server.resource.util.TextOffset;
import com.github.darksoulq.abyssallib.world.gui.Gui;
import com.github.darksoulq.abyssallib.world.gui.GuiFlag;
import com.github.darksoulq.abyssallib.world.gui.GuiManager;
import com.github.darksoulq.abyssallib.world.gui.GuiView;
import com.github.darksoulq.abyssallib.world.gui.GuiView.Segment;
import com.github.darksoulq.abyssallib.world.gui.SlotPosition;
import com.github.darksoulq.abyssallib.world.gui.element.GuiButton;
import com.github.darksoulq.abyssallib.world.gui.element.GuiItem;
import com.github.darksoulq.ner.gui.element.GuiAnimatedButton;
import com.github.darksoulq.ner.gui.layer.DynamicPagedLayer;
import com.github.darksoulq.ner.model.ControlAction;
import com.github.darksoulq.ner.model.PagedSection;
import com.github.darksoulq.ner.model.ParsedRecipeView;
import com.github.darksoulq.ner.model.RecipeStage;
import com.github.darksoulq.ner.registry.IngredientManager;
import com.github.darksoulq.ner.registry.RecipeManager;
import com.github.darksoulq.ner.resources.UiItems;
import com.github.darksoulq.ner.user.PlayerSettings;
import com.github.darksoulq.ner.user.UserManager;
import com.github.darksoulq.ner.util.ProbabilityParser;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MenuType;

import java.util.*;

@SuppressWarnings("UnstableApiUsage")
public class RecipeViewer {
    public enum Type { RECIPE, USE, CATALYST }

    private static final int[] PROVIDER_SLOTS = {
        9, 10, 11, 12, 13, 14, 15, 16, 17,
        18, 19, 20, 21, 22, 23, 24, 25, 26,
        27, 28, 29, 30, 31, 32, 33, 34, 35
    };

    private static final int[] STAGE_SLOTS = { 1, 2, 3, 5, 6, 7 };

    private static void updateProviderArrows(GuiView view, DynamicPagedLayer<?> providersLayer) {
        Inventory bottom = view.getBottom();
        bottom.setItem(0, providersLayer.getPage() > 0 ? UiItems.PREV.getStack() : null);
        bottom.setItem(8, providersLayer.getPage() < providersLayer.getPageCount() - 1 ? UiItems.NEXT.getStack() : null);
    }

    public static Gui create(Player player, ItemStack target, Type type) {
        return create(player, target, type, 0, 0, 0, 0, 0, 0);
    }

    public static Gui create(Player player, ItemStack target, Type type, int categoryOffset, int recipePage) {
        return create(player, target, type, categoryOffset, recipePage, 0, 0, 0, 0);
    }

    public static Gui create(Player player, ItemStack target, Type type, int categoryOffset, int recipePage, int subPage) {
        return create(player, target, type, categoryOffset, recipePage, subPage, 0, 0, 0);
    }

    public static Gui create(Player player, ItemStack target, Type type, int categoryOffset, int recipePage, int subPage, int stageIndex, int stagePage) {
        return create(player, target, type, categoryOffset, recipePage, subPage, stageIndex, stagePage, 0);
    }

    public static Gui create(Player player, ItemStack target, Type type, int categoryOffset, int recipePage, int subPage, int stageIndex, int stagePage, int providerPage) {
        final List<ParsedRecipeView> allRecipes;
        if (type == Type.RECIPE) {
            allRecipes = RecipeManager.getRecipes(target);
        } else if (type == Type.USE) {
            allRecipes = RecipeManager.getUses(target);
        } else {
            allRecipes = new ArrayList<>();
            for (ParsedRecipeView v : RecipeManager.getAllRecipes()) {
                if (v.provider() != null && v.provider().isSimilar(target)) {
                    allRecipes.add(v);
                }
            }
        }

        if (allRecipes.isEmpty()) return MainMenu.create(player);

        final Map<ItemStack, List<ParsedRecipeView>> grouped = new LinkedHashMap<>();
        for (ParsedRecipeView v : allRecipes) {
            grouped.computeIfAbsent(v.provider(), k -> new ArrayList<>()).add(v);
        }

        final List<ItemStack> categories = new ArrayList<>(grouped.keySet());
        final int safeCategoryOffset = (categoryOffset % categories.size() + categories.size()) % categories.size();
        final ItemStack currentCategory = categories.get(safeCategoryOffset);
        final List<ParsedRecipeView> activeRecipes = grouped.get(currentCategory);

        final int safeRecipePage = (recipePage % activeRecipes.size() + activeRecipes.size()) % activeRecipes.size();
        final ParsedRecipeView currentView = activeRecipes.get(safeRecipePage);

        final List<RecipeStage> viewStages = currentView.stages();
        final int safeStageIndex = Math.max(0, Math.min(stageIndex, viewStages.size() - 1));
        final RecipeStage activeStage = viewStages.get(safeStageIndex);

        final Gui.Builder builder = Gui.builder(MenuType.GENERIC_9X6, TextUtil.parse("<white><offset><texture></white><width><title>",
                Placeholder.parsed("offset", TextOffset.getOffsetMinimessage(activeStage.offset())),
                Placeholder.parsed("texture", activeStage.texture().toMiniMessageString()),
                Placeholder.parsed("width", TextOffset.getOffsetMinimessage(-168)),
                Placeholder.parsed("title", type == Type.RECIPE ? "Recipes" : (type == Type.CATALYST ? "All Recipes" : "Uses"))))
            .addFlags(GuiFlag.DISABLE_ADVANCEMENTS, GuiFlag.DISABLE_ITEM_PICKUP)
            .set(SlotPosition.top(53), new GuiButton(UiItems.CLOSE.getStack(), ctx -> GuiHistory.back(player, ctx.view())));

        if (safeRecipePage > 0) {
            builder.set(SlotPosition.top(48), new GuiButton(UiItems.PREV.getStack(), ctx -> {
                InventoryBackupManager.transition(ctx.view());
                GuiManager.open(player, create(player, target, type, safeCategoryOffset, safeRecipePage - 1, 0, 0, 0, providerPage));
            }));
        }

        if (safeRecipePage < activeRecipes.size() - 1) {
            builder.set(SlotPosition.top(50), new GuiButton(UiItems.NEXT.getStack(), ctx -> {
                InventoryBackupManager.transition(ctx.view());
                GuiManager.open(player, create(player, target, type, safeCategoryOffset, safeRecipePage + 1, 0, 0, 0, providerPage));
            }));
        }

        if (viewStages.size() > 1) {
            final int stagePageCount = (int) Math.ceil((double) viewStages.size() / STAGE_SLOTS.length);
            final int safeStagePage = Math.max(0, Math.min(stagePage, stagePageCount - 1));
            final int stageStartIdx = safeStagePage * STAGE_SLOTS.length;

            for (int i = 0; i < STAGE_SLOTS.length && (stageStartIdx + i) < viewStages.size(); i++) {
                final int actualStageIdx = stageStartIdx + i;
                final int slot = STAGE_SLOTS[i];

                final ItemStack icon = actualStageIdx == safeStageIndex ? UiItems.STAGE_SELECTED.getStack().clone() : UiItems.STAGE.getStack().clone();
                icon.setData(DataComponentTypes.ITEM_NAME, TextUtil.parse("<aqua>Stage " + (actualStageIdx + 1) + "</aqua>"));

                builder.set(SlotPosition.top(slot), new GuiButton(icon, ctx -> {
                    if (actualStageIdx != safeStageIndex) {
                        InventoryBackupManager.transition(ctx.view());
                        GuiManager.open(player, create(player, target, type, safeCategoryOffset, safeRecipePage, 0, actualStageIdx, safeStagePage, providerPage));
                    }
                }));
            }

            if (stagePageCount > 1) {
                if (safeStagePage > 0) {
                    builder.set(SlotPosition.top(0), new GuiButton(UiItems.SMALL_PREV.getStack(), ctx -> {
                        InventoryBackupManager.transition(ctx.view());
                        GuiManager.open(player, create(player, target, type, safeCategoryOffset, safeRecipePage, subPage, safeStageIndex, safeStagePage - 1, providerPage));
                    }));
                }
                if (safeStagePage < stagePageCount - 1) {
                    builder.set(SlotPosition.top(8), new GuiButton(UiItems.SMALL_NEXT.getStack(), ctx -> {
                        InventoryBackupManager.transition(ctx.view());
                        GuiManager.open(player, create(player, target, type, safeCategoryOffset, safeRecipePage, subPage, safeStageIndex, safeStagePage + 1, providerPage));
                    }));
                }
            }
        }

        for (Map.Entry<Integer, List<ItemStack>> entry : activeStage.slots().entrySet()) {
            final int slot = entry.getKey();
            final List<ItemStack> cycled = entry.getValue();
            if (cycled.isEmpty()) continue;

            final List<ItemStack> displayCycled = new ArrayList<>(cycled.size());

            for (ItemStack st : cycled) {
                ItemStack display = IngredientManager.applyModifiers(player, st.clone());
                String probExpr = activeStage.probabilities().get(st);
                if (probExpr != null) applyProbabilityLore(display, probExpr);
                displayCycled.add(display);
            }

            if (cycled.size() == 1) {
                builder.set(SlotPosition.top(slot), new GuiButton(displayCycled.getFirst(), ctx ->
                    handleItemClick(player, ctx.view(), cycled.getFirst(), ctx.clickType(), target, type, safeCategoryOffset, safeRecipePage, subPage, safeStageIndex, stagePage, providerPage)
                ));
            } else {
                builder.set(SlotPosition.top(slot), new GuiAnimatedButton(displayCycled, 20, ctx -> {
                    ItemStack clickedDisplay = ctx.currentItem();
                    int idx = displayCycled.indexOf(clickedDisplay);
                    ItemStack original = idx != -1 ? cycled.get(idx) : cycled.getFirst();
                    handleItemClick(player, ctx.view(), original, ctx.clickType(), target, type, safeCategoryOffset, safeRecipePage, subPage, safeStageIndex, stagePage, providerPage);
                }));
            }
        }

        int maxSectionPages = 1;

        for (PagedSection section : activeStage.pagedSections()) {
            final int[] targetSlots = section.slots();
            final List<ItemStack> items = section.items();
            if (targetSlots == null || targetSlots.length == 0 || items == null || items.isEmpty()) continue;

            final int slotsPerPage = targetSlots.length;
            final int pages = (int) Math.ceil((double) items.size() / slotsPerPage);
            if (pages > maxSectionPages) maxSectionPages = pages;

            final int currentSectionPage = Math.max(0, Math.min(subPage, pages - 1));
            final int start = currentSectionPage * slotsPerPage;

            for (int i = 0; i < slotsPerPage && (start + i) < items.size(); i++) {
                final ItemStack originalItem = items.get(start + i);
                if (originalItem != null && !originalItem.isEmpty()) {
                    final int slot = targetSlots[i];
                    final ItemStack displayItem = IngredientManager.applyModifiers(player, originalItem.clone());
                    String probExpr = activeStage.probabilities().get(originalItem);
                    if (probExpr != null) applyProbabilityLore(displayItem, probExpr);

                    builder.set(SlotPosition.top(slot), new GuiButton(displayItem, ctx ->
                        handleItemClick(player, ctx.view(), originalItem, ctx.clickType(), target, type, safeCategoryOffset, safeRecipePage, subPage, safeStageIndex, stagePage, providerPage)
                    ));
                }
            }

            if (pages > 1) {
                if (section.prevButton() != null && section.prevButton().slot() != -1 && currentSectionPage > 0) {
                    ItemStack icon = section.prevButton().item() != null ? section.prevButton().item() : UiItems.PREV.getStack();
                    builder.set(SlotPosition.top(section.prevButton().slot()), new GuiButton(icon, ctx -> {
                        InventoryBackupManager.transition(ctx.view());
                        GuiManager.open(player, create(player, target, type, safeCategoryOffset, safeRecipePage, currentSectionPage - 1, safeStageIndex, stagePage, providerPage));
                    }));
                }
                if (section.nextButton() != null && section.nextButton().slot() != -1 && currentSectionPage < pages - 1) {
                    ItemStack icon = section.nextButton().item() != null ? section.nextButton().item() : UiItems.NEXT.getStack();
                    builder.set(SlotPosition.top(section.nextButton().slot()), new GuiButton(icon, ctx -> {
                        InventoryBackupManager.transition(ctx.view());
                        GuiManager.open(player, create(player, target, type, safeCategoryOffset, safeRecipePage, currentSectionPage + 1, safeStageIndex, stagePage, providerPage));
                    }));
                }
            }
        }

        final ItemStack pageIndicator = new ItemStack(Material.BOOK);
        pageIndicator.setData(DataComponentTypes.ITEM_NAME, TextUtil.parse("<green>Page</green>"));
        final List<Component> loreLines = new ArrayList<>();
        loreLines.add(TextUtil.parse("<green>" + (safeRecipePage + 1) + " <gray>of</gray> " + activeRecipes.size() + "</green>"));

        if (viewStages.size() > 1) {
            loreLines.add(TextUtil.parse("<aqua>Stage " + (safeStageIndex + 1) + " <gray>of</gray> " + viewStages.size() + "</aqua>"));
        }

        if (maxSectionPages > 1) {
            int displaySubPage = (subPage % maxSectionPages + maxSectionPages) % maxSectionPages;
            loreLines.add(TextUtil.parse("<yellow>Section " + (displaySubPage + 1) + " <gray>of</gray> " + maxSectionPages + "</yellow>"));
        }

        pageIndicator.setData(DataComponentTypes.LORE, ItemLore.lore().lines(loreLines).build());
        builder.set(SlotPosition.top(49), new GuiItem(pageIndicator));

        final DynamicPagedLayer<ItemStack> providersLayer = new DynamicPagedLayer<>(categories, PROVIDER_SLOTS, Segment.BOTTOM,
            (cat, index) -> {
                ItemStack display = cat.clone();
                if (index == safeCategoryOffset) {
                    display.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
                }

                PlayerSettings settings = UserManager.get(player.getUniqueId());
                if (settings.showTooltips.get()) {
                    List<Component> extraLore = new ArrayList<>();
                    extraLore.add(TextUtil.parse("<!italic><dark_gray>Left Click to switch category"));
                    extraLore.add(TextUtil.parse("<!italic><dark_gray>Right Click to view all recipes"));
                    List<Component> lines = new ArrayList<>();
                    if (display.hasData(DataComponentTypes.LORE)) {
                        lines.addAll(display.getData(DataComponentTypes.LORE).lines());
                    }
                    lines.addAll(extraLore);
                    display.setData(DataComponentTypes.LORE, ItemLore.lore().lines(lines).build());
                }

                return new GuiButton(display, ctx -> {
                    if (ctx.clickType() == ClickType.RIGHT) {
                        GuiHistory.push(player, () -> GuiManager.open(player, create(player, target, type, safeCategoryOffset, safeRecipePage, subPage, safeStageIndex, stagePage, providerPage)));
                        InventoryBackupManager.transition(ctx.view());
                        GuiManager.open(player, create(player, cat, Type.CATALYST, 0, 0, 0, 0, 0, 0));
                    } else {
                        InventoryBackupManager.transition(ctx.view());
                        GuiManager.open(player, create(player, target, type, index, 0, 0, 0, 0, providerPage));
                    }
                });
            }
        );
        builder.addLayer(providersLayer);

        builder.set(SlotPosition.bottom(0), new GuiButton(UiItems.PREV.getStack(), ctx -> {
            if (providersLayer.getPage() > 0) {
                providersLayer.previous(ctx.view());
                updateProviderArrows(ctx.view(), providersLayer);
            }
        }) {
            @Override
            public ItemStack render(GuiView view, int slot) {
                return providersLayer.getPage() > 0 ? super.render(view, slot) : null;
            }
        });
        builder.set(SlotPosition.bottom(8), new GuiButton(UiItems.NEXT.getStack(), ctx -> {
            if (providersLayer.getPage() < providersLayer.getPageCount() - 1) {
                providersLayer.next(ctx.view());
                updateProviderArrows(ctx.view(), providersLayer);
            }
        }) {
            @Override
            public ItemStack render(GuiView view, int slot) {
                return providersLayer.getPage() < providersLayer.getPageCount() - 1 ? super.render(view, slot) : null;
            }
        });

        return builder.onOpen(view -> {
            InventoryBackupManager.setup(view);
            int maxProviderPage = Math.max(0, providersLayer.getPageCount() - 1);
            int validProviderPage = Math.max(0, Math.min(providerPage, maxProviderPage));
            while (providersLayer.getPage() < validProviderPage) providersLayer.next(view);
            providersLayer.renderTo(view);
            updateProviderArrows(view, providersLayer);
        }).onClose(InventoryBackupManager::restore).build();
    }

    private static void applyProbabilityLore(ItemStack item, String expression) {
        if (item == null || item.isEmpty() || expression == null) return;
        Component probComp = ProbabilityParser.parseProbability(expression);
        if (probComp == null) return;

        List<Component> lines = new ArrayList<>();
        if (item.hasData(DataComponentTypes.LORE)) {
            lines.addAll(item.getData(DataComponentTypes.LORE).lines());
        }
        lines.add(Component.empty());
        lines.add(probComp);
        item.setData(DataComponentTypes.LORE, ItemLore.lore().lines(lines).build());
    }

    private static void handleItemClick(Player player, GuiView view, ItemStack item, ClickType click, ItemStack oldTarget, Type oldType, int oldCat, int oldRec, int oldSub, int oldStage, int oldStagePage, int oldProvPage) {
        if (item == null || item.isEmpty()) return;
        PlayerSettings settings = UserManager.get(player.getUniqueId());
        ControlAction action = settings.resolveAction(click, ControlAction.Context.GLOBAL);
        if (action == null) return;

        if (action == ControlAction.VIEW_RECIPE && !RecipeManager.getRecipes(item).isEmpty()) {
            GuiHistory.push(player, () -> GuiManager.open(player, create(player, oldTarget, oldType, oldCat, oldRec, oldSub, oldStage, oldStagePage, oldProvPage)));
            InventoryBackupManager.transition(view);
            GuiManager.open(player, create(player, item, Type.RECIPE, 0, 0, 0, 0, 0, 0));
        } else if (action == ControlAction.VIEW_USES && !RecipeManager.getUses(item).isEmpty()) {
            GuiHistory.push(player, () -> GuiManager.open(player, create(player, oldTarget, oldType, oldCat, oldRec, oldSub, oldStage, oldStagePage, oldProvPage)));
            InventoryBackupManager.transition(view);
            GuiManager.open(player, create(player, item, Type.USE, 0, 0, 0, 0, 0, 0));
        } else if (action == ControlAction.VIEW_TREE && !RecipeManager.getRecipes(item).isEmpty()) {
            GuiHistory.push(player, () -> GuiManager.open(player, create(player, oldTarget, oldType, oldCat, oldRec, oldSub, oldStage, oldStagePage, oldProvPage)));
            InventoryBackupManager.transition(view);
            GuiManager.open(player, RecipeTreeMenu.create(player, item));
        }
    }
}