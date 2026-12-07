package com.github.darksoulq.ner.resources;

import com.github.darksoulq.abyssallib.server.registry.DeferredRegistry;
import com.github.darksoulq.abyssallib.server.registry.Registries;
import com.github.darksoulq.abyssallib.world.item.Item;
import org.bukkit.Material;

public class UiItems {
    public static final DeferredRegistry<Item> ITEMS = DeferredRegistry.create(Registries.ITEMS, "ner");

    public static final Item NEXT = register("forward");
    public static final Item PREV = register("backward");
    public static final Item SMALL_PREV = register("small_prev");
    public static final Item SMALL_NEXT = register("small_next");
    public static final Item STAGE = register("stage");
    public static final Item STAGE_SELECTED = register("stage_selected");
    public static final Item CLOSE = register("close");
    public static final Item SEARCH = register("search");
    public static final Item XP = register("xp");
    public static final Item FILTER = register("filter");
    public static final Item DEFAULT_BOOK = register("book");
    public static final Item RECENTER = register("recenter");
    public static final Item PAN_UP = register("pan_up");
    public static final Item PAN_DOWN = register("pan_down");
    public static final Item PAN_LEFT = register("pan_left");
    public static final Item PAN_RIGHT = register("pan_right");
    public static final Item BOOKMARK = register("bookmark");

    public static final Item ARROW_S = register("arrow_s");
    public static final Item ARROW_N_S_C = register("arrow_n_s_c");
    public static final Item ARROW_E_W_C = register("arrow_e_w_c");
    public static final Item ARROW_E_S = register("arrow_e_s");
    public static final Item ARROW_W_S = register("arrow_w_s");
    public static final Item ARROW_N_E_C = register("arrow_n_e_c");
    public static final Item ARROW_N_W_C = register("arrow_n_w_c");
    public static final Item ARROW_E_W_S = register("arrow_e_w_s");
    public static final Item ARROW_N_E_S = register("arrow_n_e_s");
    public static final Item ARROW_N_W_S = register("arrow_n_w_s");
    public static final Item ARROW_N_E_W_C = register("arrow_n_e_w_c");
    public static final Item ARROW_N_E_W_S = register("arrow_n_e_w_s");

    public static Item register(String name) {
        return ITEMS.register(name, id -> {
            Item item = new Item(id, Material.PAPER);
            item.setHidden(true);
            return item;
        });
    }
}