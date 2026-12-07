package com.github.darksoulq.ner.user;

import com.github.darksoulq.abyssallib.common.config.Config;
import com.github.darksoulq.abyssallib.common.serialization.Codec;
import com.github.darksoulq.abyssallib.common.serialization.Codecs;
import com.github.darksoulq.ner.model.ControlAction;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class PlayerSettings {
    private static final Codec<ControlAction> ACTION = Codec.enumCodec(ControlAction.class);
    private static final Codec<ClickType> CLICK = Codec.enumCodec(ClickType.class);
    private static final Codec<Map<ControlAction, ClickType>> BINDS_CODEC = Codec.map(ACTION, CLICK);
    private static final Codec<Map<String, String>> TREE_BOOKMARKS_CODEC = Codec.map(Codecs.STRING, Codecs.STRING);

    public final Config config;
    public final Config.Value<Map<ControlAction, ClickType>> bindings;
    public final Config.Value<List<ItemStack>> favourites;
    public final Config.Value<Map<String, String>> bookmarkedTrees;
    public final Config.Value<List<ItemStack>> recents;
    public final Config.Value<Boolean> returnToMenuOnSearchClose;
    public final Config.Value<Boolean> returnToMenuOnConfigClose;
    public final Config.Value<Boolean> showTooltips;

    public PlayerSettings(UUID uuid) {
        this.config = new Config("ner", uuid.toString(), "users").schema(1).apply();

        Map<ControlAction, ClickType> defaultBinds = new EnumMap<>(ControlAction.class);
        for (ControlAction action : ControlAction.values()) {
            defaultBinds.put(action, action.defaultBind);
        }

        this.bindings = config.value("bindings", defaultBinds, BINDS_CODEC);
        this.favourites = config.value("favourites", new ArrayList<>());
        this.bookmarkedTrees = config.value("bookmarked_trees", new LinkedHashMap<>(), TREE_BOOKMARKS_CODEC);
        this.recents = config.value("recents", new ArrayList<>());
        this.returnToMenuOnSearchClose = config.value("return_to_menu_on_search_close", true);
        this.returnToMenuOnConfigClose = config.value("return_to_menu_on_config_close", false);
        this.showTooltips = config.value("show_tooltips", true);

        config.save();
    }

    public ClickType getBind(ControlAction action) {
        ClickType bind = bindings.get().getOrDefault(action, action.defaultBind);
        return bind == ClickType.MIDDLE ? action.defaultBind : bind;
    }

    public void setBind(ControlAction action, ClickType type) {
        if (type == ClickType.MIDDLE) return;

        Map<ControlAction, ClickType> current = new EnumMap<>(ControlAction.class);
        for (ControlAction a : ControlAction.values()) {
            current.put(a, getBind(a));
        }

        ClickType oldType = current.get(action);
        current.put(action, type);

        for (ControlAction other : ControlAction.values()) {
            if (other != action && other.context.conflictsWith(action.context) && current.get(other) == type) {
                current.put(other, oldType != null ? oldType : other.defaultBind);
            }
        }

        bindings.set(current);
        config.save();
    }

    public ControlAction resolveAction(ClickType type, ControlAction.Context context) {
        if (type == ClickType.MIDDLE) return null;
        for (ControlAction action : ControlAction.values()) {
            if (action.context == context && getBind(action) == type) {
                return action;
            }
        }
        for (ControlAction action : ControlAction.values()) {
            if (action.context == ControlAction.Context.GLOBAL && getBind(action) == type) {
                return action;
            }
        }
        return null;
    }
}