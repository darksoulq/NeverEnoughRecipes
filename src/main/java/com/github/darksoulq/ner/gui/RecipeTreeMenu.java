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
import com.github.darksoulq.abyssallib.world.item.Item;
import com.github.darksoulq.ner.gui.element.GuiAnimatedButton;
import com.github.darksoulq.ner.gui.layer.DynamicPagedLayer;
import com.github.darksoulq.ner.layout.RecipeCategory;
import com.github.darksoulq.ner.model.ControlAction;
import com.github.darksoulq.ner.model.PagedSection;
import com.github.darksoulq.ner.model.ParsedRecipeView;
import com.github.darksoulq.ner.model.RecipeStage;
import com.github.darksoulq.ner.model.VillagerTradeRecipe;
import com.github.darksoulq.ner.registry.IngredientManager;
import com.github.darksoulq.ner.registry.RecipeManager;
import com.github.darksoulq.ner.resources.Pack;
import com.github.darksoulq.ner.resources.UiItems;
import com.github.darksoulq.ner.user.PlayerSettings;
import com.github.darksoulq.ner.user.UserManager;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MenuType;

import java.util.*;

@SuppressWarnings("UnstableApiUsage")
public class RecipeTreeMenu {
    private static final int WIDTH = 9;
    private static final int HEIGHT = 5;
    private static final int CENTER_X = 4;
    private static final int CENTER_Y = 2;
    private static final int FAST_STEP = 3;
    private static final int MAX_DEPTH = 8;
    private static final int INF = 100_000;
    private static final int TRADE_COST = 1_000;
    private static final int NON_CRAFT_COST = 500;
    private static final int UNPACK_COST = 200;

    private static final int[] BOTTOM_SLOTS = {
        9, 10, 11, 12, 13, 14, 15, 16, 17,
        18, 19, 20, 21, 22, 23, 24, 25, 26,
        27, 28, 29, 30, 31, 32, 33, 34, 35
    };

    private static final Component LORE_RECENTER = Component.text("Click to recenter view", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false);
    private static final Component LORE_RESET = Component.text("Shift + Click to reset tree state", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false);
    private static final Component LORE_BOOKMARK_ON = Component.text("Status: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
        .append(Component.text("Bookmarked", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false));
    private static final Component LORE_BOOKMARK_OFF = Component.text("Status: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
        .append(Component.text("Not Bookmarked", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
    private static final Component LORE_TOGGLE_BOOKMARK = Component.text("Click to toggle bookmark", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false);
    private static final Component LORE_SWITCH_BOTTOM = Component.text("Click to switch bottom view", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false);
    private static final Component NAME_STATIONS = Component.text("Showing: ", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false)
        .append(Component.text("Stations", NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
    private static final Component NAME_RAW = Component.text("Showing: ", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false)
        .append(Component.text("Raw Materials", NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
    private static final Component LORE_AUTO_COLLAPSED = Component.text("Auto-Collapsed (Depth Cap)", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false);
    private static final Component LORE_COLLAPSED = Component.text("Collapsed (Treated as Raw)", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false);
    private static final Component LORE_FOCUS = Component.text("Click to focus in tree", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false);
    private static final Component LORE_FOCUS_NEXT = Component.text("Click to focus next in tree", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false);
    private static final Component LORE_STEP = Component.text("Click to focus step", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false);
    private static final Component LORE_STEP_NEXT = Component.text("Click to focus next step", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false);
    private static final Component VIA_PREFIX = Component.text("Via: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
    private static final TooltipDisplay HIDE_TOOLTIP = TooltipDisplay.tooltipDisplay().hideTooltip(true).build();

    private static final Map<Item, GuiItem> ARROWS = new HashMap<>();

    private record RecipeInfo(
        ParsedRecipeView view,
        Map<List<ItemStack>, Integer> inputs,
        Map<ItemStack, Integer> outputs,
        int maxInputDepth,
        int totalInputs,
        int uniqueInputs,
        int baseCost,
        String hash
    ) {
        int score(ItemStack target) {
            if (inputs.isEmpty()) return INF * 10;
            int outAmt = outputs.getOrDefault(target, 1);
            int cost = baseCost + (uniqueInputs == 1 && totalInputs == 1 && outAmt >= 9 ? UNPACK_COST : 0);
            int depth = Math.min(INF, maxInputDepth + 1 + cost);
            return depth * 1000 + Math.min(999, uniqueInputs * 10 + totalInputs);
        }
    }

    private record Cache(
        Map<ItemStack, Integer> depths,
        Map<ItemStack, Integer> uniqueInputs,
        Map<ParsedRecipeView, RecipeInfo> recipes
    ) {}

    private static volatile Cache cache = null;

    public static void clearCache() {
        cache = null;
    }

    public static void buildCache() {
        getCache();
    }

    private static class Node {
        final ItemStack item;
        final List<ItemStack> alts;
        final int count;
        final boolean root;
        final List<Node> children = new ArrayList<>();
        ParsedRecipeView view;
        int recipeIdx;
        int recipeCount;
        boolean pruned;
        boolean autoCollapsed;
        boolean custom;
        int x;
        int y;

        Node(List<ItemStack> alts, int count, boolean root) {
            this.alts = alts;
            this.item = alts.getFirst();
            this.count = count;
            this.root = root;
        }
    }

    private record Pos(int x, int y) {}

    private record SavedState(Map<ItemStack, String> hashes, Set<ItemStack> pruned, Set<ItemStack> expanded) {}

    private static class TreeState {
        final ItemStack rootItem;
        final Map<ItemStack, String> hashes;
        final Set<ItemStack> pruned;
        final Set<ItemStack> expanded;
        final Node root;
        final Map<Pos, Node> nodes;
        final Map<Pos, Item> arrows;
        final int minX;
        final int maxX;
        final int minY;
        final int maxY;
        final int startX;
        final int startY;
        final Map<ItemStack, Integer> invCounts;
        final Map<List<ItemStack>, Integer> rawItems;
        final Map<List<ItemStack>, List<Pos>> rawPos;
        final Map<ItemStack, List<Pos>> stationPos;
        final Map<Node, List<ItemStack>> nodeFrames = new IdentityHashMap<>();
        final Map<List<ItemStack>, List<ItemStack>> rawFrames = new HashMap<>();
        final Map<ItemStack, ItemStack> stationItems = new HashMap<>();

        TreeState(
            ItemStack rootItem,
            Map<ItemStack, String> hashes,
            Set<ItemStack> pruned,
            Set<ItemStack> expanded,
            Node root,
            Map<Pos, Node> nodes,
            Map<Pos, Item> arrows,
            int minX,
            int maxX,
            int minY,
            int maxY,
            int startX,
            int startY,
            Map<ItemStack, Integer> invCounts,
            Map<List<ItemStack>, Integer> rawItems,
            Map<List<ItemStack>, List<Pos>> rawPos,
            Map<ItemStack, List<Pos>> stationPos
        ) {
            this.rootItem = rootItem;
            this.hashes = hashes;
            this.pruned = pruned;
            this.expanded = expanded;
            this.root = root;
            this.nodes = nodes;
            this.arrows = arrows;
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
            this.startX = startX;
            this.startY = startY;
            this.invCounts = invCounts;
            this.rawItems = rawItems;
            this.rawPos = rawPos;
            this.stationPos = stationPos;
        }
    }

    private static ItemStack norm(ItemStack item) {
        return IngredientManager.deduplicate(item.getAmount() == 1 ? item : item.asOne());
    }

    public static String encodeItem(ItemStack item) {
        return Base64.getEncoder().encodeToString(norm(item).serializeAsBytes());
    }

    public static ItemStack decodeItem(String encoded) {
        if (encoded == null || encoded.isBlank()) return null;
        try {
            return norm(ItemStack.deserializeBytes(Base64.getDecoder().decode(encoded)));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String recipeHash(ParsedRecipeView view, RecipeCategory<?> cat) {
        StringBuilder sb = new StringBuilder();
        if (view.provider() != null && !view.provider().isEmpty()) {
            sb.append(view.provider().getType().name()).append("|");
        }
        if (cat != null) {
            sb.append(cat.getRecipeClass().getSimpleName()).append("|");
        }
        Set<Integer> results = cat != null ? cat.getResultSlots() : Collections.emptySet();
        Set<Integer> ignored = cat != null ? cat.getIgnoredSlots() : Collections.emptySet();

        List<String> inParts = new ArrayList<>();
        List<String> outParts = new ArrayList<>();

        for (RecipeStage stage : view.stages()) {
            for (Map.Entry<Integer, List<ItemStack>> entry : stage.slots().entrySet()) {
                int slot = entry.getKey();
                if (ignored.contains(slot)) continue;
                List<ItemStack> items = entry.getValue();
                if (items == null || items.isEmpty()) continue;
                ItemStack first = items.getFirst();
                if (first == null || first.isEmpty()) continue;
                String part = first.getType().name() + ":" + first.getAmount();
                if (results.contains(slot)) outParts.add(part);
                else inParts.add(part);
            }
            for (PagedSection section : stage.pagedSections()) {
                if (section.slots() == null || section.slots().length == 0 || section.items() == null) continue;
                int slot = section.slots()[0];
                if (ignored.contains(slot)) continue;
                for (ItemStack st : section.items()) {
                    if (st == null || st.isEmpty()) continue;
                    String part = st.getType().name() + ":" + st.getAmount();
                    if (results.contains(slot)) outParts.add(part);
                    else inParts.add(part);
                }
            }
        }

        Collections.sort(inParts);
        Collections.sort(outParts);
        sb.append(String.join(",", inParts)).append("->").append(String.join(",", outParts));
        return Integer.toHexString(sb.toString().hashCode());
    }

    private static String saveState(Map<ItemStack, String> hashes, Set<ItemStack> pruned, Set<ItemStack> expanded) {
        StringBuilder sb = new StringBuilder();
        List<String> choiceEntries = new ArrayList<>();
        for (Map.Entry<ItemStack, String> e : hashes.entrySet()) {
            choiceEntries.add(encodeItem(e.getKey()) + "=" + e.getValue());
        }
        sb.append(String.join(",", choiceEntries)).append(";");

        List<String> prunedEntries = new ArrayList<>();
        for (ItemStack item : pruned) {
            prunedEntries.add(encodeItem(item));
        }
        sb.append(String.join(",", prunedEntries)).append(";");

        List<String> expandedEntries = new ArrayList<>();
        for (ItemStack item : expanded) {
            expandedEntries.add(encodeItem(item));
        }
        sb.append(String.join(",", expandedEntries));
        return sb.toString();
    }

    private static SavedState loadState(String data) {
        Map<ItemStack, String> hashes = new HashMap<>();
        Set<ItemStack> pruned = new HashSet<>();
        Set<ItemStack> expanded = new HashSet<>();

        if (data == null || data.isBlank()) {
            return new SavedState(hashes, pruned, expanded);
        }

        String[] parts = data.split(";", -1);
        if (parts.length > 0 && !parts[0].isBlank()) {
            for (String entry : parts[0].split(",")) {
                int eq = entry.indexOf('=');
                if (eq > 0 && eq < entry.length() - 1) {
                    ItemStack item = decodeItem(entry.substring(0, eq));
                    if (item != null && !item.isEmpty()) {
                        hashes.put(item, entry.substring(eq + 1));
                    }
                }
            }
        }
        if (parts.length > 1 && !parts[1].isBlank()) {
            for (String token : parts[1].split(",")) {
                ItemStack item = decodeItem(token);
                if (item != null && !item.isEmpty()) pruned.add(item);
            }
        }
        if (parts.length > 2 && !parts[2].isBlank()) {
            for (String token : parts[2].split(",")) {
                ItemStack item = decodeItem(token);
                if (item != null && !item.isEmpty()) expanded.add(item);
            }
        }
        return new SavedState(hashes, pruned, expanded);
    }

    private static void updateBookmark(Player player, ItemStack rootItem, Map<ItemStack, String> hashes, Set<ItemStack> pruned, Set<ItemStack> expanded) {
        PlayerSettings settings = UserManager.get(player.getUniqueId());
        String key = encodeItem(rootItem);
        Map<String, String> current = settings.bookmarkedTrees.get();
        if (current != null && current.containsKey(key)) {
            Map<String, String> updated = new LinkedHashMap<>(current);
            updated.put(key, saveState(hashes, pruned, expanded));
            settings.bookmarkedTrees.set(updated);
            settings.config.save();
        }
    }

    public static Gui openBookmarked(Player player, String key) {
        ItemStack target = decodeItem(key);
        if (target == null || target.isEmpty()) return MainMenu.create(player);
        PlayerSettings settings = UserManager.get(player.getUniqueId());
        SavedState saved = loadState(settings.bookmarkedTrees.get().get(key));
        TreeState state = buildState(player, target, saved.hashes(), saved.pruned(), saved.expanded());
        if (state == null) return MainMenu.create(player);
        return openView(player, state, false, state.startX, state.startY, 0, null, 0);
    }

    private static Cache getCache() {
        Cache local = cache;
        if (local != null) return local;

        List<ParsedRecipeView> allRecipes = RecipeManager.getAllRecipes();
        Map<ItemStack, Integer> depths = new HashMap<>();
        Map<ItemStack, Integer> uniqueInputs = new HashMap<>();

        record SlotData(List<ItemStack> choices, int amount) {}
        record RawRecipe(
            ParsedRecipeView view,
            RecipeCategory<?> category,
            Map<ItemStack, Integer> outputs,
            List<SlotData> inputSlots,
            int uniqueCount,
            int baseCost,
            int totalCost
        ) {}

        List<RawRecipe> rawList = new ArrayList<>(allRecipes.size());
        Set<ItemStack> allItems = new HashSet<>();
        Set<ItemStack> normalOutputs = new HashSet<>();

        for (ParsedRecipeView view : allRecipes) {
            RecipeCategory<?> category = RecipeManager.getCategory(view);
            Set<Integer> results = category != null ? category.getResultSlots() : Collections.emptySet();
            Set<Integer> ignored = category != null ? category.getIgnoredSlots() : Collections.emptySet();

            Map<ItemStack, Integer> outputs = new HashMap<>();
            List<SlotData> inputSlots = new ArrayList<>();
            Set<Set<ItemStack>> uniqueGroups = new HashSet<>();
            int maxOut = 1;
            int totalIn = 0;

            for (RecipeStage stage : view.stages()) {
                for (Map.Entry<Integer, List<ItemStack>> entry : stage.slots().entrySet()) {
                    int slot = entry.getKey();
                    if (ignored.contains(slot)) continue;
                    List<ItemStack> items = entry.getValue();
                    if (items == null || items.isEmpty()) continue;

                    if (results.contains(slot)) {
                        for (ItemStack st : items) {
                            if (st != null && !st.isEmpty()) {
                                ItemStack n = norm(st);
                                int amt = Math.max(1, st.getAmount());
                                outputs.merge(n, amt, Math::max);
                                allItems.add(n);
                                if (amt > maxOut) maxOut = amt;
                            }
                        }
                    } else {
                        List<ItemStack> choices = new ArrayList<>(items.size());
                        Set<ItemStack> choiceSet = new HashSet<>();
                        int slotAmt = 1;
                        for (ItemStack st : items) {
                            if (st != null && !st.isEmpty()) {
                                ItemStack n = norm(st);
                                if (choiceSet.add(n)) {
                                    choices.add(n);
                                    allItems.add(n);
                                }
                                slotAmt = Math.max(1, st.getAmount());
                            }
                        }
                        if (!choices.isEmpty()) {
                            inputSlots.add(new SlotData(choices, slotAmt));
                            uniqueGroups.add(choiceSet);
                            totalIn += slotAmt;
                        }
                    }
                }

                for (PagedSection section : stage.pagedSections()) {
                    if (section.slots() == null || section.slots().length == 0 || section.items() == null) continue;
                    int slot = section.slots()[0];
                    if (ignored.contains(slot)) continue;

                    if (results.contains(slot)) {
                        for (ItemStack st : section.items()) {
                            if (st != null && !st.isEmpty()) {
                                ItemStack n = norm(st);
                                int amt = Math.max(1, st.getAmount());
                                outputs.merge(n, amt, Math::max);
                                allItems.add(n);
                                if (amt > maxOut) maxOut = amt;
                            }
                        }
                    } else {
                        for (ItemStack st : section.items()) {
                            if (st != null && !st.isEmpty()) {
                                ItemStack n = norm(st);
                                int amt = Math.max(1, st.getAmount());
                                inputSlots.add(new SlotData(List.of(n), amt));
                                uniqueGroups.add(Set.of(n));
                                allItems.add(n);
                                totalIn += amt;
                            }
                        }
                    }
                }
            }

            if (!outputs.isEmpty() && !inputSlots.isEmpty()) {
                int baseCost = getBaseCost(view, category);
                int totalCost = baseCost + (uniqueGroups.size() == 1 && totalIn == 1 && maxOut >= 9 ? UNPACK_COST : 0);
                if (totalCost == 0) {
                    normalOutputs.addAll(outputs.keySet());
                }
                rawList.add(new RawRecipe(view, category, outputs, inputSlots, uniqueGroups.size(), baseCost, totalCost));
            }
        }

        for (ItemStack item : allItems) {
            depths.put(item, normalOutputs.contains(item) ? INF : 0);
            uniqueInputs.put(item, 0);
        }

        for (int iter = 0; iter < 64; iter++) {
            boolean changed = false;
            for (RawRecipe entry : rawList) {
                int maxSlotDepth = 0;
                for (SlotData slot : entry.inputSlots) {
                    int bestDepth = INF;
                    for (ItemStack choice : slot.choices) {
                        int d = depths.getOrDefault(choice, 0);
                        if (d < bestDepth) bestDepth = d;
                    }
                    if (bestDepth > maxSlotDepth) maxSlotDepth = bestDepth;
                }

                if (maxSlotDepth >= INF) continue;
                int nextDepth = maxSlotDepth + 1 + entry.totalCost;

                for (ItemStack out : entry.outputs.keySet()) {
                    if (nextDepth < depths.getOrDefault(out, INF)) {
                        depths.put(out, nextDepth);
                        uniqueInputs.put(out, entry.uniqueCount);
                        changed = true;
                    }
                }
            }
            if (!changed) break;
        }

        Map<ParsedRecipeView, RecipeInfo> recipes = new IdentityHashMap<>(rawList.size());
        for (RawRecipe entry : rawList) {
            Map<List<ItemStack>, Integer> inputs = new LinkedHashMap<>();
            int maxInDepth = 0;
            int totalIn = 0;

            for (SlotData slot : entry.inputSlots) {
                List<ItemStack> best = filterChoices(slot.choices, depths, uniqueInputs);
                if (best.isEmpty()) continue;
                int d = depths.getOrDefault(best.getFirst(), 0);
                if (d > maxInDepth) maxInDepth = d;
                totalIn += slot.amount;
                inputs.merge(best, slot.amount, Integer::sum);
            }

            String hash = recipeHash(entry.view, entry.category);
            recipes.put(entry.view, new RecipeInfo(
                entry.view,
                Collections.unmodifiableMap(inputs),
                Collections.unmodifiableMap(entry.outputs),
                maxInDepth,
                totalIn,
                inputs.size(),
                entry.baseCost,
                hash
            ));
        }

        Cache built = new Cache(
            Collections.unmodifiableMap(depths),
            Collections.unmodifiableMap(uniqueInputs),
            recipes
        );
        cache = built;
        return built;
    }

    private static int getBaseCost(ParsedRecipeView view, RecipeCategory<?> category) {
        int cost = 0;
        if (RecipeManager.getRawRecipe(view) instanceof VillagerTradeRecipe) {
            cost += TRADE_COST;
        }
        if (category != null && !category.isCraftableCategory()) {
            cost += NON_CRAFT_COST;
        }
        return cost;
    }

    private static List<ItemStack> filterChoices(List<ItemStack> choices, Map<ItemStack, Integer> depths, Map<ItemStack, Integer> uniqueInputs) {
        if (choices.size() == 1) return choices;

        int minDepth = Integer.MAX_VALUE;
        for (ItemStack n : choices) {
            int d = depths.getOrDefault(n, 0);
            if (d < minDepth) minDepth = d;
        }
        if (minDepth == Integer.MAX_VALUE) return Collections.emptyList();

        int minUnique = Integer.MAX_VALUE;
        for (ItemStack n : choices) {
            if (depths.getOrDefault(n, 0) != minDepth) continue;
            int u = uniqueInputs.getOrDefault(n, 0);
            if (u < minUnique) minUnique = u;
        }

        List<ItemStack> result = new ArrayList<>();
        for (ItemStack n : choices) {
            if (depths.getOrDefault(n, 0) != minDepth) continue;
            if (uniqueInputs.getOrDefault(n, 0) != minUnique) continue;
            result.add(n);
        }
        return result;
    }

    private static Map<ItemStack, Integer> countInventory(Player player) {
        Map<ItemStack, Integer> counts = new HashMap<>();
        ItemStack[] backup = InventoryBackupManager.getBackup(player.getUniqueId());
        ItemStack[] contents = backup != null ? backup : player.getInventory().getContents();

        for (ItemStack st : contents) {
            if (st == null || st.isEmpty()) continue;
            counts.merge(norm(st), st.getAmount(), Integer::sum);
        }
        return counts;
    }

    private static int countOwned(List<ItemStack> alts, Map<ItemStack, Integer> invCounts) {
        int total = 0;
        for (ItemStack alt : alts) {
            total += invCounts.getOrDefault(alt, 0);
        }
        return total;
    }

    private static String formatAmount(int count, int maxStack) {
        if (maxStack <= 1 || count <= maxStack) {
            return String.valueOf(count);
        }
        int stacks = count / maxStack;
        int rem = count % maxStack;
        if (rem == 0) {
            return count + " (" + stacks + "x" + maxStack + ")";
        }
        return count + " (" + stacks + "x" + maxStack + " + " + rem + ")";
    }

    private static void updateArrows(GuiView view, DynamicPagedLayer<?> layer) {
        Inventory bottom = view.getBottom();
        bottom.setItem(0, layer.getPage() > 0 ? UiItems.PREV.getStack() : null);
        bottom.setItem(8, layer.getPage() < layer.getPageCount() - 1 ? UiItems.NEXT.getStack() : null);
    }

    public static Gui create(Player player, ItemStack target) {
        ItemStack rootItem = norm(target);
        PlayerSettings settings = UserManager.get(player.getUniqueId());
        String key = encodeItem(rootItem);
        Map<String, String> bookmarks = settings.bookmarkedTrees.get();
        TreeState state;
        if (bookmarks != null && bookmarks.containsKey(key)) {
            SavedState saved = loadState(bookmarks.get(key));
            state = buildState(player, rootItem, saved.hashes(), saved.pruned(), saved.expanded());
        } else {
            state = buildState(player, rootItem, new HashMap<>(), new HashSet<>(), new HashSet<>());
        }
        if (state == null) return MainMenu.create(player);
        return openView(player, state, false, state.startX, state.startY, 0, null, 0);
    }

    private static TreeState buildState(Player player, ItemStack rootItem, Map<ItemStack, String> hashes, Set<ItemStack> pruned, Set<ItemStack> expanded) {
        Cache c = getCache();
        List<RecipeInfo> rootRecipes = getValidRecipes(rootItem, Collections.emptySet(), c);
        if (rootRecipes.isEmpty()) return null;

        int rootIdx = findRecipeIdx(rootItem, rootRecipes, hashes);
        int rootOut = rootRecipes.get(rootIdx).outputs.getOrDefault(rootItem, 1);

        Map<ItemStack, Integer> invCounts = countInventory(player);
        Node root = buildTree(List.of(rootItem), rootOut, true, 0, hashes, pruned, expanded, new HashSet<>(), c);
        layout(root, 0);

        Map<Pos, Node> nodes = new HashMap<>();
        Map<Pos, Item> arrows = new HashMap<>();
        fillGrids(root, nodes, arrows);

        int minX = root.x;
        int maxX = root.x;
        int minY = root.y;
        int maxY = root.y;

        for (Pos p : nodes.keySet()) {
            if (p.x < minX) minX = p.x;
            if (p.x > maxX) maxX = p.x;
            if (p.y < minY) minY = p.y;
            if (p.y > maxY) maxY = p.y;
        }
        for (Pos p : arrows.keySet()) {
            if (p.x < minX) minX = p.x;
            if (p.x > maxX) maxX = p.x;
            if (p.y < minY) minY = p.y;
            if (p.y > maxY) maxY = p.y;
        }

        int treeW = maxX - minX + 1;
        int treeH = maxY - minY + 1;

        int minCamX = treeW <= WIDTH ? (minX + maxX) / 2 : minX + CENTER_X;
        int maxCamX = treeW <= WIDTH ? (minX + maxX) / 2 : maxX - (WIDTH - 1 - CENTER_X);
        int minCamY = treeH <= HEIGHT ? (minY + maxY) / 2 : minY + CENTER_Y;
        int maxCamY = treeH <= HEIGHT ? (minY + maxY) / 2 : maxY - (HEIGHT - 1 - CENTER_Y);

        int startX = treeW <= WIDTH ? (minX + maxX) / 2 : clamp(root.x, minCamX, maxCamX);
        int startY = treeH <= HEIGHT ? (minY + maxY) / 2 : clamp(root.y - 2, minCamY, maxCamY);

        Map<List<ItemStack>, Integer> rawItems = new LinkedHashMap<>();
        Map<List<ItemStack>, List<Pos>> rawPos = new HashMap<>();
        collectRaw(root, rawItems, rawPos);

        Map<ItemStack, List<Pos>> stationPos = new LinkedHashMap<>();
        collectStations(root, stationPos);

        return new TreeState(
            rootItem, hashes, pruned, expanded, root, nodes, arrows,
            minCamX, maxCamX, minCamY, maxCamY, startX, startY,
            invCounts, rawItems, rawPos, stationPos
        );
    }

    private static Gui openView(Player player, TreeState state, boolean showStations, int camX, int camY, int page, Object focusKey, int focusIdx) {
        final int cx = clamp(camX, state.minX, state.maxX);
        final int cy = clamp(camY, state.minY, state.maxY);

        PlayerSettings settings = UserManager.get(player.getUniqueId());
        String bookmarkKey = encodeItem(state.rootItem);
        boolean bookmarked = settings.bookmarkedTrees.get() != null && settings.bookmarkedTrees.get().containsKey(bookmarkKey);

        ItemStack recenterStack = UiItems.RECENTER.getStack().clone();
        recenterStack.setData(DataComponentTypes.LORE, ItemLore.lore().lines(List.of(LORE_RECENTER, LORE_RESET)).build());

        ItemStack bookmarkStack = UiItems.BOOKMARK.getStack().clone();
        bookmarkStack.setData(DataComponentTypes.LORE, ItemLore.lore().lines(List.of(
            bookmarked ? LORE_BOOKMARK_ON : LORE_BOOKMARK_OFF,
            LORE_TOGGLE_BOOKMARK
        )).build());
        if (bookmarked) {
            bookmarkStack.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        }

        ItemStack stationStack = new ItemStack(Material.CRAFTING_TABLE);
        stationStack.setData(DataComponentTypes.ITEM_NAME, showStations ? NAME_STATIONS : NAME_RAW);
        stationStack.setData(DataComponentTypes.LORE, ItemLore.lore().lines(List.of(LORE_SWITCH_BOTTOM)).build());
        if (showStations) {
            stationStack.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        }

        Gui.Builder builder = Gui.builder(MenuType.GENERIC_9X6, TextUtil.parse("<white><offset><texture></white><width>Recipe Tree",
                Placeholder.parsed("offset", TextOffset.getOffsetMinimessage(-8)),
                Placeholder.parsed("texture", Pack.NO_SLOT.toMiniMessageString()),
                Placeholder.parsed("width", TextOffset.getOffsetMinimessage(-170))))
            .addFlags(GuiFlag.DISABLE_ADVANCEMENTS, GuiFlag.DISABLE_ITEM_PICKUP)
            .set(SlotPosition.top(49), new GuiButton(recenterStack, ctx -> {
                InventoryBackupManager.transition(ctx.view());
                if (ctx.clickType().isShiftClick()) {
                    Map<ItemStack, String> emptyHashes = new HashMap<>();
                    Set<ItemStack> emptyPruned = new HashSet<>();
                    Set<ItemStack> emptyExpanded = new HashSet<>();
                    updateBookmark(player, state.rootItem, emptyHashes, emptyPruned, emptyExpanded);
                    TreeState reset = buildState(player, state.rootItem, emptyHashes, emptyPruned, emptyExpanded);
                    if (reset != null) {
                        GuiManager.open(player, openView(player, reset, showStations, reset.startX, reset.startY, 0, null, 0));
                    } else {
                        GuiManager.open(player, MainMenu.create(player));
                    }
                } else {
                    GuiManager.open(player, openView(player, state, showStations, state.startX, state.startY, page, focusKey, focusIdx));
                }
            }))
            .set(SlotPosition.top(50), new GuiButton(bookmarkStack, ctx -> {
                Map<String, String> next = new LinkedHashMap<>(settings.bookmarkedTrees.get());
                if (next.containsKey(bookmarkKey)) {
                    next.remove(bookmarkKey);
                } else {
                    next.put(bookmarkKey, saveState(state.hashes, state.pruned, state.expanded));
                }
                settings.bookmarkedTrees.set(next);
                settings.config.save();
                InventoryBackupManager.transition(ctx.view());
                GuiManager.open(player, openView(player, state, showStations, cx, cy, page, focusKey, focusIdx));
            }))
            .set(SlotPosition.top(51), new GuiButton(stationStack, ctx -> {
                InventoryBackupManager.transition(ctx.view());
                GuiManager.open(player, openView(player, state, !showStations, cx, cy, 0, null, 0));
            }))
            .set(SlotPosition.top(53), new GuiButton(UiItems.CLOSE.getStack(), ctx -> GuiHistory.back(player, ctx.view())));

        if (cx > state.minX) {
            builder.set(SlotPosition.top(45), new GuiButton(UiItems.PAN_LEFT.getStack(), ctx -> {
                int step = ctx.clickType().isShiftClick() ? FAST_STEP : 1;
                InventoryBackupManager.transition(ctx.view());
                GuiManager.open(player, openView(player, state, showStations, clamp(cx - step, state.minX, state.maxX), cy, page, focusKey, focusIdx));
            }));
        }
        if (cy > state.minY) {
            builder.set(SlotPosition.top(46), new GuiButton(UiItems.PAN_UP.getStack(), ctx -> {
                int step = ctx.clickType().isShiftClick() ? FAST_STEP : 1;
                InventoryBackupManager.transition(ctx.view());
                GuiManager.open(player, openView(player, state, showStations, cx, clamp(cy - step, state.minY, state.maxY), page, focusKey, focusIdx));
            }));
        }
        if (cy < state.maxY) {
            builder.set(SlotPosition.top(47), new GuiButton(UiItems.PAN_DOWN.getStack(), ctx -> {
                int step = ctx.clickType().isShiftClick() ? FAST_STEP : 1;
                InventoryBackupManager.transition(ctx.view());
                GuiManager.open(player, openView(player, state, showStations, cx, clamp(cy + step, state.minY, state.maxY), page, focusKey, focusIdx));
            }));
        }
        if (cx < state.maxX) {
            builder.set(SlotPosition.top(48), new GuiButton(UiItems.PAN_RIGHT.getStack(), ctx -> {
                int step = ctx.clickType().isShiftClick() ? FAST_STEP : 1;
                InventoryBackupManager.transition(ctx.view());
                GuiManager.open(player, openView(player, state, showStations, clamp(cx + step, state.minX, state.maxX), cy, page, focusKey, focusIdx));
            }));
        }

        for (int row = 0; row < HEIGHT; row++) {
            for (int col = 0; col < WIDTH; col++) {
                int slot = row * WIDTH + col;
                Pos pos = new Pos(cx + (col - CENTER_X), cy + (row - CENTER_Y));

                Node node = state.nodes.get(pos);
                if (node != null) {
                    List<ItemStack> frames = getNodeFrames(player, state, node);
                    if (frames.size() == 1) {
                        builder.set(SlotPosition.top(slot), new GuiButton(frames.getFirst(), ctx ->
                            onNodeClick(player, ctx.view(), node.item, node, ctx.clickType(), state, showStations, cx, cy, page, focusKey, focusIdx)
                        ));
                    } else {
                        builder.set(SlotPosition.top(slot), new GuiAnimatedButton(frames, 20, ctx -> {
                            int idx = frames.indexOf(ctx.currentItem());
                            ItemStack clicked = idx != -1 ? node.alts.get(idx) : node.item;
                            onNodeClick(player, ctx.view(), clicked, node, ctx.clickType(), state, showStations, cx, cy, page, focusKey, focusIdx);
                        }));
                    }
                } else {
                    Item arrow = state.arrows.get(pos);
                    if (arrow != null) {
                        builder.set(SlotPosition.top(slot), arrowItem(arrow));
                    }
                }
            }
        }

        DynamicPagedLayer<?> bottomLayer;

        if (showStations) {
            List<Map.Entry<ItemStack, List<Pos>>> entries = new ArrayList<>(state.stationPos.entrySet());
            bottomLayer = new DynamicPagedLayer<>(entries, BOTTOM_SLOTS, Segment.BOTTOM,
                (entry, idx) -> {
                    ItemStack station = entry.getKey();
                    List<Pos> points = entry.getValue();
                    ItemStack display = state.stationItems.computeIfAbsent(station, s -> stationStack(player, s, points.size()));
                    return new GuiButton(display, ctx -> {
                        int nextIdx = station.equals(focusKey) ? (focusIdx + 1) % points.size() : 0;
                        Pos p = points.get(nextIdx);
                        InventoryBackupManager.transition(ctx.view());
                        GuiManager.open(player, openView(player, state, showStations, clamp(p.x, state.minX, state.maxX), clamp(p.y, state.minY, state.maxY), page, station, nextIdx));
                    });
                }
            );
        } else {
            List<Map.Entry<List<ItemStack>, Integer>> entries = new ArrayList<>(state.rawItems.entrySet());
            bottomLayer = new DynamicPagedLayer<>(entries, BOTTOM_SLOTS, Segment.BOTTOM,
                (entry, idx) -> {
                    List<ItemStack> alts = entry.getKey();
                    int count = entry.getValue();
                    List<Pos> points = state.rawPos.getOrDefault(alts, Collections.emptyList());
                    List<ItemStack> frames = getRawFrames(player, state, alts, count, points.size());

                    if (frames.size() == 1) {
                        return new GuiButton(frames.getFirst(), ctx -> {
                            if (points.isEmpty()) return;
                            int nextIdx = alts.equals(focusKey) ? (focusIdx + 1) % points.size() : 0;
                            Pos p = points.get(nextIdx);
                            InventoryBackupManager.transition(ctx.view());
                            GuiManager.open(player, openView(player, state, showStations, clamp(p.x, state.minX, state.maxX), clamp(p.y, state.minY, state.maxY), page, alts, nextIdx));
                        });
                    } else {
                        return new GuiAnimatedButton(frames, 20, ctx -> {
                            if (points.isEmpty()) return;
                            int nextIdx = alts.equals(focusKey) ? (focusIdx + 1) % points.size() : 0;
                            Pos p = points.get(nextIdx);
                            InventoryBackupManager.transition(ctx.view());
                            GuiManager.open(player, openView(player, state, showStations, clamp(p.x, state.minX, state.maxX), clamp(p.y, state.minY, state.maxY), page, alts, nextIdx));
                        });
                    }
                }
            );
        }

        builder.addLayer(bottomLayer);

        builder.set(SlotPosition.bottom(0), new GuiButton(UiItems.PREV.getStack(), ctx -> {
            if (bottomLayer.getPage() > 0) {
                bottomLayer.previous(ctx.view());
                updateArrows(ctx.view(), bottomLayer);
            }
        }) {
            @Override
            public ItemStack render(GuiView view, int slot) {
                return bottomLayer.getPage() > 0 ? super.render(view, slot) : null;
            }
        });
        builder.set(SlotPosition.bottom(8), new GuiButton(UiItems.NEXT.getStack(), ctx -> {
            if (bottomLayer.getPage() < bottomLayer.getPageCount() - 1) {
                bottomLayer.next(ctx.view());
                updateArrows(ctx.view(), bottomLayer);
            }
        }) {
            @Override
            public ItemStack render(GuiView view, int slot) {
                return bottomLayer.getPage() < bottomLayer.getPageCount() - 1 ? super.render(view, slot) : null;
            }
        });

        return builder.onOpen(view -> {
            InventoryBackupManager.setup(view);
            int maxPage = Math.max(0, bottomLayer.getPageCount() - 1);
            int safePage = Math.max(0, Math.min(page, maxPage));
            while (bottomLayer.getPage() < safePage) bottomLayer.next(view);
            bottomLayer.renderTo(view);
            updateArrows(view, bottomLayer);
        }).onClose(InventoryBackupManager::restore).build();
    }

    private static List<ItemStack> getNodeFrames(Player player, TreeState state, Node node) {
        return state.nodeFrames.computeIfAbsent(node, n -> {
            int owned = countOwned(n.alts, state.invCounts);
            if (n.alts.size() == 1) {
                return List.of(nodeStack(player, n.item, n, owned));
            }
            List<ItemStack> frames = new ArrayList<>(n.alts.size());
            for (ItemStack alt : n.alts) {
                frames.add(nodeStack(player, alt, n, owned));
            }
            return frames;
        });
    }

    private static List<ItemStack> getRawFrames(Player player, TreeState state, List<ItemStack> alts, int count, int occurrences) {
        return state.rawFrames.computeIfAbsent(alts, a -> {
            int owned = countOwned(a, state.invCounts);
            if (a.size() == 1) {
                return List.of(rawStack(player, a.getFirst(), count, owned, occurrences));
            }
            List<ItemStack> frames = new ArrayList<>(a.size());
            for (ItemStack alt : a) {
                frames.add(rawStack(player, alt, count, owned, occurrences));
            }
            return frames;
        });
    }

    private static int findRecipeIdx(ItemStack item, List<RecipeInfo> valid, Map<ItemStack, String> hashes) {
        String saved = hashes.get(item);
        if (saved == null) return 0;
        for (int i = 0; i < valid.size(); i++) {
            if (valid.get(i).hash.equals(saved)) {
                return i;
            }
        }
        hashes.remove(item);
        return 0;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static List<RecipeInfo> getValidRecipes(ItemStack item, Set<ItemStack> ancestors, Cache c) {
        List<ParsedRecipeView> all = RecipeManager.getRecipes(item);
        if (all.isEmpty()) return Collections.emptyList();

        record Entry(RecipeInfo info, int score) {}
        List<Entry> list = new ArrayList<>(all.size());

        for (ParsedRecipeView view : all) {
            RecipeInfo info = c.recipes.get(view);
            if (info == null || info.inputs.isEmpty()) continue;

            boolean cyclic = false;
            for (List<ItemStack> inputAlts : info.inputs.keySet()) {
                ItemStack first = inputAlts.getFirst();
                if (first.equals(item) || ancestors.contains(first)) {
                    cyclic = true;
                    break;
                }
            }
            if (!cyclic) {
                list.add(new Entry(info, info.score(item)));
            }
        }

        list.sort(Comparator.comparingInt(Entry::score));
        List<RecipeInfo> result = new ArrayList<>(list.size());
        for (Entry e : list) {
            result.add(e.info);
        }
        return result;
    }

    private static Node buildTree(List<ItemStack> alts, int count, boolean root, int depth, Map<ItemStack, String> hashes, Set<ItemStack> pruned, Set<ItemStack> expanded, Set<ItemStack> ancestors, Cache c) {
        Node node = new Node(alts, count, root);
        ItemStack item = node.item;

        if (ancestors.contains(item)) return node;

        if (!root && pruned.contains(item)) {
            node.pruned = true;
            return node;
        }

        if (!root && depth >= MAX_DEPTH && !expanded.contains(item)) {
            if (!getValidRecipes(item, ancestors, c).isEmpty()) {
                node.pruned = true;
                node.autoCollapsed = true;
            }
            return node;
        }

        List<RecipeInfo> valid = getValidRecipes(item, ancestors, c);
        if (valid.isEmpty()) return node;

        boolean hadSaved = hashes.containsKey(item);
        int idx = findRecipeIdx(item, valid, hashes);
        boolean custom = hadSaved && hashes.containsKey(item);
        RecipeInfo chosen = valid.get(idx);

        if (!custom && !root && chosen.score(item) >= UNPACK_COST * 1000) {
            return node;
        }

        node.view = chosen.view;
        node.recipeIdx = idx;
        node.recipeCount = valid.size();
        node.custom = custom;

        int outCount = chosen.outputs.getOrDefault(item, 1);
        int crafts = (int) Math.ceil((double) count / Math.max(1, outCount));

        Map<List<ItemStack>, Integer> inputs = chosen.inputs;
        if (inputs.isEmpty()) return node;

        List<Map.Entry<List<ItemStack>, Integer>> primary = new ArrayList<>(inputs.entrySet());
        List<LinkedHashSet<ItemStack>> mergedAlts = new ArrayList<>(primary.size());
        for (Map.Entry<List<ItemStack>, Integer> entry : primary) {
            mergedAlts.add(new LinkedHashSet<>(entry.getKey()));
        }

        if (!custom && alts.size() > 1) {
            for (int i = 1; i < alts.size(); i++) {
                List<RecipeInfo> altRecipes = getValidRecipes(alts.get(i), ancestors, c);
                if (altRecipes.isEmpty()) continue;
                Map<List<ItemStack>, Integer> altInputs = altRecipes.getFirst().inputs;
                if (altInputs.size() != primary.size()) continue;
                int j = 0;
                for (List<ItemStack> altKey : altInputs.keySet()) {
                    mergedAlts.get(j++).addAll(altKey);
                }
            }
        }

        Set<ItemStack> nextAncestors = new HashSet<>(ancestors);
        nextAncestors.addAll(alts);

        for (int i = 0; i < primary.size(); i++) {
            int childCount = primary.get(i).getValue() * crafts;
            node.children.add(buildTree(new ArrayList<>(mergedAlts.get(i)), childCount, false, depth + 1, hashes, pruned, expanded, nextAncestors, c));
        }

        return node;
    }

    private static void layout(Node node, int y) {
        node.y = y;
        if (node.children.isEmpty()) {
            node.x = 0;
            return;
        }

        for (Node child : node.children) {
            layout(child, y - 2);
        }

        Map<Integer, Integer> right = new HashMap<>();
        rightEdge(node.children.getFirst(), right);

        for (int i = 1; i < node.children.size(); i++) {
            Node child = node.children.get(i);
            Map<Integer, Integer> left = new HashMap<>();
            leftEdge(child, left);

            int dx = 0;
            for (Map.Entry<Integer, Integer> entry : left.entrySet()) {
                Integer prevRight = right.get(entry.getKey());
                if (prevRight != null) {
                    int needed = prevRight + 1 - entry.getValue();
                    if (needed > dx) dx = needed;
                }
            }

            if (dx != 0) {
                shift(child, dx);
            }
            rightEdge(child, right);
        }

        node.x = (node.children.getFirst().x + node.children.getLast().x) / 2;
    }

    private static void shift(Node node, int dx) {
        node.x += dx;
        for (Node child : node.children) {
            shift(child, dx);
        }
    }

    private static void leftEdge(Node node, Map<Integer, Integer> bounds) {
        bounds.merge(node.y, node.x, Math::min);
        if (!node.children.isEmpty()) {
            bounds.merge(node.y - 1, Math.min(node.x, node.children.getFirst().x), Math::min);
            for (Node child : node.children) {
                leftEdge(child, bounds);
            }
        }
    }

    private static void rightEdge(Node node, Map<Integer, Integer> bounds) {
        bounds.merge(node.y, node.x, Math::max);
        if (!node.children.isEmpty()) {
            bounds.merge(node.y - 1, Math.max(node.x, node.children.getLast().x), Math::max);
            for (Node child : node.children) {
                rightEdge(child, bounds);
            }
        }
    }

    private static void fillGrids(Node node, Map<Pos, Node> nodes, Map<Pos, Item> arrows) {
        nodes.put(new Pos(node.x, node.y), node);
        if (node.children.isEmpty()) return;

        int rowY = node.y - 1;
        int px = node.x;
        int minX = node.children.getFirst().x;
        int maxX = node.children.getLast().x;

        Set<Integer> childXs = new HashSet<>();
        for (Node child : node.children) {
            childXs.add(child.x);
            fillGrids(child, nodes, arrows);
        }

        int spanMin = Math.min(minX, px);
        int spanMax = Math.max(maxX, px);

        for (int x = spanMin; x <= spanMax; x++) {
            Item arrow = getArrow(childXs.contains(x), x == px, x < spanMax, x > spanMin);
            if (arrow != null) {
                arrows.put(new Pos(x, rowY), arrow);
            }
        }
    }

    private static Item getArrow(boolean n, boolean s, boolean e, boolean w) {
        if (s) {
            if (n && e && w) return UiItems.ARROW_N_E_W_S;
            if (e && w) return UiItems.ARROW_E_W_S;
            if (n && e) return UiItems.ARROW_N_E_S;
            if (n && w) return UiItems.ARROW_N_W_S;
            if (e) return UiItems.ARROW_E_S;
            if (w) return UiItems.ARROW_W_S;
            return UiItems.ARROW_S;
        } else {
            if (n && e && w) return UiItems.ARROW_N_E_W_C;
            if (n && e) return UiItems.ARROW_N_E_C;
            if (n && w) return UiItems.ARROW_N_W_C;
            if (e && w) return UiItems.ARROW_E_W_C;
            if (n) return UiItems.ARROW_N_S_C;
            return null;
        }
    }

    private static GuiItem arrowItem(Item arrow) {
        return ARROWS.computeIfAbsent(arrow, item -> {
            ItemStack stack = item.getStack().clone();
            stack.setData(DataComponentTypes.ITEM_NAME, Component.empty());
            stack.setData(DataComponentTypes.TOOLTIP_DISPLAY, HIDE_TOOLTIP);
            return new GuiItem(stack);
        });
    }

    private static Component providerName(ItemStack provider) {
        if (provider.hasData(DataComponentTypes.CUSTOM_NAME)) {
            return provider.getData(DataComponentTypes.CUSTOM_NAME);
        }
        if (provider.hasData(DataComponentTypes.ITEM_NAME)) {
            return provider.getData(DataComponentTypes.ITEM_NAME);
        }
        return Component.translatable(provider.getType().translationKey());
    }

    private static Component requiredLine(int count, int maxStack) {
        return Component.text("Required: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
            .append(Component.text(formatAmount(count, maxStack), NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
    }

    private static Component ownedLine(int owned, int required) {
        NamedTextColor color = owned >= required ? NamedTextColor.GREEN : (owned > 0 ? NamedTextColor.YELLOW : NamedTextColor.RED);
        return Component.text("Have: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
            .append(Component.text(owned, color).decoration(TextDecoration.ITALIC, false))
            .append(Component.text(" / ", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false))
            .append(Component.text(required, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
    }

    private static Component bindLine(ClickType bind, String suffix) {
        return Component.text(IngredientManager.formatBind(bind) + suffix, NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack nodeStack(Player player, ItemStack source, Node node, int owned) {
        ItemStack display = IngredientManager.applyModifiersOnly(player, source.clone());
        int maxStack = display.getMaxStackSize();
        display.setAmount(Math.max(1, Math.min(node.count, maxStack)));

        if (node.custom || node.pruned) {
            display.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        }

        PlayerSettings settings = UserManager.get(player.getUniqueId());
        boolean hasRecipes = !RecipeManager.getRecipes(source).isEmpty();
        boolean hasUses = !RecipeManager.getUses(source).isEmpty();

        List<Component> lines = new ArrayList<>();
        if (display.hasData(DataComponentTypes.LORE)) {
            lines.addAll(display.getData(DataComponentTypes.LORE).lines());
        }

        lines.add(requiredLine(node.count, maxStack));
        lines.add(ownedLine(owned, node.count));

        if (node.pruned) {
            lines.add(node.autoCollapsed ? LORE_AUTO_COLLAPSED : LORE_COLLAPSED);
        } else if (node.view != null && node.view.provider() != null && !node.view.provider().isEmpty()) {
            lines.add(VIA_PREFIX.append(providerName(node.view.provider()).colorIfAbsent(NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false)));
        }

        if (!node.pruned && node.recipeCount > 1) {
            lines.add(Component.text("Recipe: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
                .append(Component.text((node.recipeIdx + 1) + "/" + node.recipeCount, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false)));
        }

        if (settings.showTooltips.get()) {
            if (hasRecipes) {
                lines.add(bindLine(settings.getBind(ControlAction.VIEW_RECIPE), " for Selected Recipe"));
            }
            if (hasUses) {
                lines.add(bindLine(settings.getBind(ControlAction.VIEW_USES), " for Uses"));
            }
            if (hasRecipes) {
                lines.add(bindLine(settings.getBind(ControlAction.VIEW_TREE), " for Recipe Tree"));
            }
            if (!node.pruned && node.recipeCount > 1) {
                lines.add(bindLine(settings.getBind(ControlAction.CYCLE_TREE_RECIPE), " to cycle recipe"));
            }
            if (!node.root && hasRecipes) {
                lines.add(bindLine(settings.getBind(ControlAction.PRUNE_TREE_BRANCH), node.pruned ? " to expand branch" : " to collapse branch"));
            }
        }

        display.setData(DataComponentTypes.LORE, ItemLore.lore().lines(lines).build());
        return display;
    }

    private static ItemStack rawStack(Player player, ItemStack base, int count, int owned, int occurrences) {
        ItemStack display = IngredientManager.applyModifiersOnly(player, base.clone());
        int maxStack = display.getMaxStackSize();
        display.setAmount(Math.max(1, Math.min(count, maxStack)));

        PlayerSettings settings = UserManager.get(player.getUniqueId());
        List<Component> lines = new ArrayList<>();
        if (display.hasData(DataComponentTypes.LORE)) {
            lines.addAll(display.getData(DataComponentTypes.LORE).lines());
        }

        lines.add(requiredLine(count, maxStack));
        lines.add(ownedLine(owned, count));

        if (settings.showTooltips.get() && occurrences > 0) {
            lines.add(occurrences > 1 ? LORE_FOCUS_NEXT : LORE_FOCUS);
        }

        display.setData(DataComponentTypes.LORE, ItemLore.lore().lines(lines).build());
        return display;
    }

    private static ItemStack stationStack(Player player, ItemStack station, int uses) {
        ItemStack display = IngredientManager.applyModifiersOnly(player, station.clone());
        PlayerSettings settings = UserManager.get(player.getUniqueId());

        List<Component> lines = new ArrayList<>();
        if (display.hasData(DataComponentTypes.LORE)) {
            lines.addAll(display.getData(DataComponentTypes.LORE).lines());
        }

        lines.add(Component.text("Used in: ", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
            .append(Component.text(uses + (uses == 1 ? " step" : " steps"), NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false)));
        if (settings.showTooltips.get()) {
            lines.add(uses > 1 ? LORE_STEP_NEXT : LORE_STEP);
        }

        display.setData(DataComponentTypes.LORE, ItemLore.lore().lines(lines).build());
        return display;
    }

    private static void collectRaw(Node node, Map<List<ItemStack>, Integer> rawItems, Map<List<ItemStack>, List<Pos>> rawPos) {
        if (node.children.isEmpty()) {
            rawItems.merge(node.alts, node.count, Integer::sum);
            rawPos.computeIfAbsent(node.alts, k -> new ArrayList<>()).add(new Pos(node.x, node.y));
            return;
        }
        for (Node child : node.children) {
            collectRaw(child, rawItems, rawPos);
        }
    }

    private static void collectStations(Node node, Map<ItemStack, List<Pos>> stations) {
        if (!node.children.isEmpty() && node.view != null && node.view.provider() != null && !node.view.provider().isEmpty()) {
            ItemStack provider = node.view.provider().getAmount() == 1 ? node.view.provider() : node.view.provider().asOne();
            stations.computeIfAbsent(provider, k -> new ArrayList<>()).add(new Pos(node.x, node.y));
        }
        for (Node child : node.children) {
            collectStations(child, stations);
        }
    }

    private static void onNodeClick(Player player, GuiView view, ItemStack clicked, Node node, ClickType click, TreeState state, boolean showStations, int cx, int cy, int page, Object focusKey, int focusIdx) {
        if (clicked == null || clicked.isEmpty()) return;
        PlayerSettings settings = UserManager.get(player.getUniqueId());
        ControlAction action = settings.resolveAction(click, ControlAction.Context.TREE);
        if (action == null) return;

        ItemStack clickedNorm = norm(clicked);
        ItemStack keyNorm = norm(node.item);
        List<ParsedRecipeView> clickedRecipes = RecipeManager.getRecipes(clickedNorm);

        if (action == ControlAction.PRUNE_TREE_BRANCH && !node.root) {
            if (!RecipeManager.getRecipes(keyNorm).isEmpty()) {
                Set<ItemStack> nextPruned = new HashSet<>(state.pruned);
                Set<ItemStack> nextExpanded = new HashSet<>(state.expanded);
                if (node.pruned) {
                    nextPruned.remove(keyNorm);
                    nextExpanded.add(keyNorm);
                } else {
                    nextPruned.add(keyNorm);
                    nextExpanded.remove(keyNorm);
                }
                updateBookmark(player, state.rootItem, state.hashes, nextPruned, nextExpanded);
                TreeState next = buildState(player, state.rootItem, state.hashes, nextPruned, nextExpanded);
                InventoryBackupManager.transition(view);
                if (next != null) {
                    GuiManager.open(player, openView(player, next, showStations, cx, cy, page, focusKey, focusIdx));
                } else {
                    GuiManager.open(player, MainMenu.create(player));
                }
            }
        } else if (action == ControlAction.CYCLE_TREE_RECIPE && !node.pruned) {
            if (node.recipeCount > 1) {
                List<RecipeInfo> valid = getValidRecipes(keyNorm, Collections.emptySet(), getCache());
                if (valid.size() > 1) {
                    int nextIdx = (node.recipeIdx + 1) % valid.size();
                    Map<ItemStack, String> nextHashes = new HashMap<>(state.hashes);
                    nextHashes.put(keyNorm, valid.get(nextIdx).hash);
                    updateBookmark(player, state.rootItem, nextHashes, state.pruned, state.expanded);
                    TreeState next = buildState(player, state.rootItem, nextHashes, state.pruned, state.expanded);
                    InventoryBackupManager.transition(view);
                    if (next != null) {
                        GuiManager.open(player, openView(player, next, showStations, cx, cy, page, focusKey, focusIdx));
                    } else {
                        GuiManager.open(player, MainMenu.create(player));
                    }
                }
            }
        } else if (action == ControlAction.VIEW_RECIPE && !clickedRecipes.isEmpty()) {
            int catOffset = 0;
            int recPage = 0;

            if (node.view != null && clickedNorm.equals(keyNorm)) {
                Map<ItemStack, List<ParsedRecipeView>> grouped = new LinkedHashMap<>();
                for (ParsedRecipeView v : clickedRecipes) {
                    grouped.computeIfAbsent(v.provider(), k -> new ArrayList<>()).add(v);
                }

                List<ItemStack> categories = new ArrayList<>(grouped.keySet());
                catOffset = Math.max(0, categories.indexOf(node.view.provider()));
                List<ParsedRecipeView> catRecipes = grouped.get(node.view.provider());
                recPage = catRecipes != null ? Math.max(0, catRecipes.indexOf(node.view)) : 0;
            }

            GuiHistory.push(player, () -> GuiManager.open(player, openView(player, state, showStations, cx, cy, page, focusKey, focusIdx)));
            InventoryBackupManager.transition(view);
            GuiManager.open(player, RecipeViewer.create(player, clicked, RecipeViewer.Type.RECIPE, catOffset, recPage));
        } else if (action == ControlAction.VIEW_USES && !RecipeManager.getUses(clicked).isEmpty()) {
            GuiHistory.push(player, () -> GuiManager.open(player, openView(player, state, showStations, cx, cy, page, focusKey, focusIdx)));
            InventoryBackupManager.transition(view);
            GuiManager.open(player, RecipeViewer.create(player, clicked, RecipeViewer.Type.USE));
        } else if (action == ControlAction.VIEW_TREE && !clickedRecipes.isEmpty()) {
            GuiHistory.push(player, () -> GuiManager.open(player, openView(player, state, showStations, cx, cy, page, focusKey, focusIdx)));
            InventoryBackupManager.transition(view);
            GuiManager.open(player, create(player, clicked));
        }
    }
}